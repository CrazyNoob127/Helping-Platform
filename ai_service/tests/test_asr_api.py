"""ASR 接口测试：校验规则 + 错误码 + 成功路径（mock 模型池，不加载权重）。"""

from __future__ import annotations

import io
import unittest
import wave
from unittest.mock import patch

import numpy as np
from fastapi.testclient import TestClient

from asr_service import service as asr_service
from asr_service.pool import FunASRResult, FunASRUnavailable
from main import app


def _wav_bytes(seconds: float = 0.5, rate: int = 16000, channels: int = 1, amp: float = 0.3) -> bytes:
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


class AsrApiValidationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_empty_file(self):
        resp = self.client.post("/api/asr", files={"file": ("empty.wav", b"", "audio/wav")})
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "ASR_EMPTY_FILE")

    def test_bad_format(self):
        resp = self.client.post("/api/asr", files={"file": ("note.txt", b"hello world", "text/plain")})
        self.assertEqual(resp.status_code, 415)
        self.assertEqual(resp.json()["code"], "ASR_BAD_FORMAT")

    def test_too_large(self):
        big = b"0" * (10 * 1024 * 1024 + 1)
        resp = self.client.post("/api/asr", files={"file": ("big.wav", big, "audio/wav")})
        self.assertEqual(resp.status_code, 413)
        self.assertEqual(resp.json()["code"], "ASR_TOO_LARGE")

    def test_too_long(self):
        resp = self.client.post("/api/asr", files={"file": ("long.wav", _wav_bytes(seconds=31), "audio/wav")})
        self.assertEqual(resp.status_code, 422)
        self.assertEqual(resp.json()["code"], "ASR_TOO_LONG")

    def test_silent_audio_unusable(self):
        resp = self.client.post("/api/asr", files={"file": ("silent.wav", _wav_bytes(seconds=0.5, amp=0.0), "audio/wav")})
        self.assertEqual(resp.status_code, 422)
        self.assertEqual(resp.json()["code"], "ASR_UNUSABLE")

    def test_unsupported_language_param(self):
        resp = self.client.post(
            "/api/asr",
            files={"file": ("ok.wav", _wav_bytes(), "audio/wav")},
            data={"language": "xx"},
        )
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "BAD_REQUEST")


class AsrApiServiceTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_model_missing_returns_503_no_fallback(self):
        with patch.object(asr_service, "_pool") as pool:
            pool.return_value.transcribe.side_effect = FunASRUnavailable("FunASR 模型文件缺失：model.pt")
            resp = self.client.post("/api/asr", files={"file": ("ok.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 503)
        body = resp.json()
        self.assertEqual(body["code"], "ASR_MODEL_MISSING")
        self.assertIn("文本输入", body["message"])

    def test_inference_failed_returns_503(self):
        with patch.object(asr_service, "_pool") as pool:
            pool.return_value.transcribe.side_effect = RuntimeError("boom")
            resp = self.client.post("/api/asr", files={"file": ("ok.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 503)
        self.assertEqual(resp.json()["code"], "ASR_INFERENCE_FAILED")

    def test_success_returns_text_duration_language(self):
        fake = FunASRResult(
            text="How do I reset my password?",
            model_name="Fun-ASR-MLT-Nano-2512",
            load_ms=10.0,
            infer_ms=20.0,
            device="cpu",
            audio_seconds=0.5,
        )
        with patch.object(asr_service, "_pool") as pool:
            pool.return_value.transcribe.return_value = fake
            resp = self.client.post("/api/asr", files={"file": ("ok.wav", _wav_bytes(), "audio/wav")})
        self.assertEqual(resp.status_code, 200)
        body = resp.json()
        self.assertEqual(body["text"], "How do I reset my password?")
        self.assertAlmostEqual(body["duration"], 0.5, places=2)
        self.assertEqual(body["engine"], "funasr")
        self.assertEqual(body["language"]["languageCode"], "en")
        self.assertEqual(body["language"]["languageName"], "English")
        self.assertNotIn("whisper", str(body).lower())

    def test_language_prompt_passed_for_explicit_language(self):
        fake = FunASRResult(text="明天能来修水管吗", model_name="m", load_ms=0, infer_ms=1, device="cpu", audio_seconds=0.5)
        with patch.object(asr_service, "_pool") as pool:
            pool.return_value.transcribe.return_value = fake
            self.client.post(
                "/api/asr",
                files={"file": ("ok.wav", _wav_bytes(), "audio/wav")},
                data={"language": "zh"},
            )
            _, kwargs = pool.return_value.transcribe.call_args
            self.assertEqual(kwargs.get("prompt"), "中文")


if __name__ == "__main__":
    unittest.main()