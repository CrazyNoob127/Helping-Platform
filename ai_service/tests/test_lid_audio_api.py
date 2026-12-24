"""音频 LID 接口测试：上传校验、阈值判定、错误映射、声学后处理（mock 权重，不加载模型）。"""

from __future__ import annotations

import io
import unittest
import wave
from unittest.mock import patch

import numpy as np
from fastapi.testclient import TestClient

from lid_service import service as lid_service
from lid_service.acoustic import AcousticLidError, AcousticLidResult, conv_out_len, make_windows
from main import app


def _wav_bytes(seconds: float = 1.0, rate: int = 16000, channels: int = 1, amp: float = 0.3) -> bytes:
    frames = int(seconds * rate)
    t = np.arange(frames) / rate
    signal = (amp * np.sin(2 * np.pi * 440 * t) * 32767).astype("<i2")
    if channels == 2:
        signal = np.repeat(signal, 2)
    buf = io.BytesIO()
    with wave.open(buf, "wb") as w:
        w.setnchannels(channels)
        w.setsampwidth(2)
        w.setframerate(rate)
        w.writeframes(signal.tobytes())
    return buf.getvalue()


def _result(label: str = "eng", confidence: float = 0.96, margin: float = 0.9, agreement: float = 1.0) -> AcousticLidResult:
    return AcousticLidResult(
        top1_label=label,
        confidence=confidence,
        margin=margin,
        topk=((label, confidence), ("cmn", round(max(0.0, 1 - confidence - margin), 4))),
        num_windows=1,
        window_agreement=agreement,
        duration_sec=1.0,
    )


class LidAudioValidationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_empty_file(self):
        resp = self.client.post("/api/lid/audio", files={"file": ("empty.wav", b"", "audio/wav")})
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "LID_EMPTY_FILE")

    def test_bad_format(self):
        resp = self.client.post("/api/lid/audio", files={"file": ("note.txt", b"hello world", "text/plain")})
        self.assertEqual(resp.status_code, 415)
        self.assertEqual(resp.json()["code"], "LID_BAD_FORMAT")

    def test_too_large(self):
        big = b"0" * (10 * 1024 * 1024 + 1)
        resp = self.client.post("/api/lid/audio", files={"file": ("big.wav", big, "audio/wav")})
        self.assertEqual(resp.status_code, 413)
        self.assertEqual(resp.json()["code"], "LID_TOO_LARGE")

    def test_too_long(self):
        resp = self.client.post("/api/lid/audio", files={"file": ("long.wav", _wav_bytes(seconds=31), "audio/wav")})
        self.assertEqual(resp.status_code, 422)
        body = resp.json()
        self.assertEqual(body["code"], "LID_TOO_LONG")
        self.assertIn("30", body["message"])

    def test_silent_audio_unusable(self):
        resp = self.client.post("/api/lid/audio", files={"file": ("silent.wav", _wav_bytes(seconds=1.0, amp=0.0), "audio/wav")})
        self.assertEqual(resp.status_code, 422)
        self.assertEqual(resp.json()["code"], "LID_AUDIO_UNUSABLE")

    def test_too_short(self):
        resp = self.client.post("/api/lid/audio", files={"file": ("short.wav", _wav_bytes(seconds=0.2), "audio/wav")})
        self.assertEqual(resp.status_code, 422)
        body = resp.json()
        self.assertEqual(body["code"], "LID_AUDIO_TOO_SHORT")
        self.assertIn("0.5", body["message"])


class LidAudioServiceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_success_maps_label_to_code_and_name(self):
        with patch.object(lid_service, "_recognizer") as rec:
            rec.return_value.recognize.return_value = _result("eng", 0.97, 0.95)
            resp = self.client.post("/api/lid/audio", files={"file": ("en.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 200)
        body = resp.json()
        self.assertEqual(body["languageCode"], "en")
        self.assertEqual(body["languageName"], "English")
        self.assertAlmostEqual(body["confidence"], 0.97, places=3)
        raw = body["raw"]
        self.assertEqual(raw["engine"], "wav2vec2-lid15")
        self.assertEqual(raw["method"], "acoustic")
        self.assertFalse(raw["lowConfidence"])
        self.assertEqual(raw["topk"][0][0], "en")
        self.assertEqual(raw["numWindows"], 1)

    def test_low_confidence_returns_empty_code(self):
        with patch.object(lid_service, "_recognizer") as rec:
            rec.return_value.recognize.return_value = _result("cmn", 0.40, 0.10, agreement=0.3)
            resp = self.client.post("/api/lid/audio", files={"file": ("a.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 200)
        body = resp.json()
        self.assertEqual(body["languageCode"], "")
        self.assertEqual(body["languageName"], "")
        self.assertTrue(body["raw"]["lowConfidence"])

    def test_small_margin_returns_empty_code(self):
        with patch.object(lid_service, "_recognizer") as rec:
            rec.return_value.recognize.return_value = _result("cmn", 0.80, margin=0.05)
            resp = self.client.post("/api/lid/audio", files={"file": ("a.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 200)
        self.assertEqual(resp.json()["languageCode"], "")

    def test_model_missing_returns_503(self):
        with patch.object(lid_service, "_recognizer") as rec:
            rec.return_value.recognize.side_effect = AcousticLidError("缺少模型", kind="missing")
            resp = self.client.post("/api/lid/audio", files={"file": ("a.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 503)
        self.assertEqual(resp.json()["code"], "LID_MODEL_MISSING")

    def test_inference_failed_returns_503(self):
        with patch.object(lid_service, "_recognizer") as rec:
            rec.return_value.recognize.side_effect = AcousticLidError("boom", kind="inference")
            resp = self.client.post("/api/lid/audio", files={"file": ("a.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 503)
        self.assertEqual(resp.json()["code"], "LID_INFERENCE_FAILED")


class AcousticUtilsTests(unittest.TestCase):
    def test_conv_out_len_matches_wav2vec2_frames(self):
        # wav2vec2-base：80000 采样点（5s@16k）→ 249 帧
        self.assertEqual(conv_out_len(80000), 249)
        self.assertGreater(conv_out_len(16000), 0)

    def test_make_windows_short_audio_single_window(self):
        audio = np.zeros(16000, dtype="float32")
        windows = make_windows(audio, 16000, 5.0, 1.0)
        self.assertEqual(len(windows), 1)

    def test_make_windows_long_audio_sliding_and_tail(self):
        audio = np.arange(16000 * 7, dtype="float32")
        windows = make_windows(audio, 16000, 5.0, 1.0)
        # 7s：起点 0,1,2 各 5s 窗，正好覆盖到尾，共 3 个
        self.assertEqual(len(windows), 3)
        self.assertEqual(windows[0].size, 80000)
        # 6.5s：起点 0,1 两窗只覆盖到 6s，再补一个贴尾窗 → 共 3 个
        tail = make_windows(np.arange(int(16000 * 6.5), dtype="float32"), 16000, 5.0, 1.0)
        self.assertEqual(len(tail), 3)
        self.assertEqual(tail[-1].size, 80000)


if __name__ == "__main__":
    unittest.main()