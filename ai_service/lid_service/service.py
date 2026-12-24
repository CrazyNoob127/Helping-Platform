"""LID 服务：文本语种识别（规则引擎）+ 音频语种识别（wav2vec2 声学模型）。"""

from __future__ import annotations

import io
import logging
import re
from functools import lru_cache

from common.config import Settings, get_settings
from common.errors import AppError, ErrorCode

from .acoustic import AcousticLidConfig, AcousticLidError, AcousticLidRecognizer
from .config import LidSettings
from .profiles import LANGUAGE_NAMES, LID_CODE_BY_LABEL
from .schemas import LidResponse
from .text_lid import detect

logger = logging.getLogger(__name__)

_CONTROL_RE = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]")

# 与 ASR 保持一致的上传限制
ALLOWED_FORMATS = frozenset({"WAV", "WAVEX", "MP3", "MPEG", "FLAC", "OGG"})
ALLOWED_CHANNELS = frozenset({1, 2})
ALLOWED_RATES = frozenset({8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000})


def recognize_text(text: str, settings: Settings | None = None) -> LidResponse:
    """识别文本语种。输入非法抛 AppError；识别不出返回空 code（HTTP 仍为 200）。"""
    cfg = LidSettings.load(settings)
    cleaned = _CONTROL_RE.sub("", text or "").strip()
    if not cleaned:
        raise AppError(ErrorCode.LID_EMPTY_TEXT)
    if len(cleaned) > cfg.max_chars:
        raise AppError(ErrorCode.LID_TEXT_TOO_LONG, max=cfg.max_chars)

    try:
        result = detect(cleaned, threshold=cfg.confidence_threshold)
    except Exception as exc:  # 规则引擎不应抛错；兜底转成明确错误码
        logger.exception("文本语种识别异常")
        raise AppError(ErrorCode.LID_UNAVAILABLE, detail=type(exc).__name__) from exc

    raw = result.raw()
    raw["chars"] = len(cleaned)
    return LidResponse(
        languageCode=result.language_code,
        languageName=result.language_name,
        confidence=result.confidence,
        raw=raw,
    )


# ---------------------------------------------------------------------------
# 音频 / 声学 LID
# ---------------------------------------------------------------------------

@lru_cache(maxsize=1)
def _recognizer() -> AcousticLidRecognizer:
    s = get_settings()
    cfg = AcousticLidConfig(
        checkpoint=s.lid_checkpoint,
        device=s.lid_device,
        sample_rate=s.asr_sample_rate,
        window_seconds=s.lid_window_seconds,
        hop_seconds=s.lid_hop_seconds,
        min_seconds=s.lid_min_seconds,
        max_seconds=float(s.asr_max_seconds),
    )
    return AcousticLidRecognizer.get(cfg)


def reset_recognizer() -> None:
    """清空声学模型缓存（测试或切换模型后调用）。"""
    _recognizer.cache_clear()
    AcousticLidRecognizer.clear_instances()


def _decode_audio(data: bytes, max_seconds: int):
    """校验格式/声道/采样率/时长并解出单声道采样点，返回 (samples, rate, duration)。"""
    import numpy as np
    import soundfile as sf

    try:
        with sf.SoundFile(io.BytesIO(data)) as audio:
            fmt = audio.format
            rate = audio.samplerate
            channels = audio.channels
            frames = audio.frames
            if fmt not in ALLOWED_FORMATS:
                raise AppError(ErrorCode.LID_BAD_FORMAT, detail=f"format={fmt}")
            if channels not in ALLOWED_CHANNELS or rate not in ALLOWED_RATES:
                raise AppError(ErrorCode.LID_BAD_FORMAT, detail=f"channels={channels}, rate={rate}")
            if frames > rate * max_seconds:
                raise AppError(ErrorCode.LID_TOO_LONG, max=max_seconds)
            samples = audio.read(frames=-1, dtype="float32", always_2d=True)
    except AppError:
        raise
    except Exception as exc:
        raise AppError(ErrorCode.LID_BAD_FORMAT, detail=type(exc).__name__) from exc

    if samples.size == 0:
        raise AppError(ErrorCode.LID_AUDIO_UNUSABLE)
    if not np.isfinite(samples).all() or not np.any(samples):
        raise AppError(ErrorCode.LID_AUDIO_UNUSABLE, detail="silent audio")
    mono = samples.mean(axis=1).astype("float32")
    duration = round(len(mono) / rate, 3)
    if duration > max_seconds + 0.05:
        raise AppError(ErrorCode.LID_TOO_LONG, max=max_seconds)
    return mono, rate, duration


def recognize_audio(data: bytes, filename: str = "", settings: Settings | None = None) -> LidResponse:
    """对上传音频做声学 LID（wav2vec2，w2v_base_lid15_v2，15 语种闭集）。"""
    from asr_service.audio_utils import AudioDecodeError, prepare

    s = settings or get_settings()
    if not data:
        raise AppError(ErrorCode.LID_EMPTY_FILE)
    if len(data) > s.asr_max_bytes:
        raise AppError(ErrorCode.LID_TOO_LARGE, max=round(s.asr_max_bytes / (1024 * 1024)))
    if not s.lid_acoustic_enabled:
        raise AppError(ErrorCode.LID_UNAVAILABLE, detail="acoustic lid disabled")

    mono, rate, _duration = _decode_audio(data, s.asr_max_seconds)
    try:
        audio, duration = prepare(
            mono, rate, target_rate=s.asr_sample_rate, max_seconds=float(s.asr_max_seconds)
        )
    except AudioDecodeError as exc:
        raise AppError(ErrorCode.LID_AUDIO_UNUSABLE, detail=str(exc)) from exc
    except Exception as exc:  # noqa: BLE001
        raise AppError(ErrorCode.LID_INFERENCE_FAILED, detail=type(exc).__name__) from exc
    if duration < s.lid_min_seconds:
        raise AppError(ErrorCode.LID_AUDIO_TOO_SHORT, min=s.lid_min_seconds)

    try:
        result = _recognizer().recognize(audio, duration)
    except AcousticLidError as exc:
        logger.warning("声学 LID 失败 kind=%s detail=%s", exc.kind, exc)
        if exc.kind == "too_short":
            raise AppError(ErrorCode.LID_AUDIO_TOO_SHORT, min=s.lid_min_seconds) from exc
        if exc.kind == "unusable":
            raise AppError(ErrorCode.LID_AUDIO_UNUSABLE) from exc
        if exc.kind == "missing":
            raise AppError(ErrorCode.LID_MODEL_MISSING) from exc
        raise AppError(ErrorCode.LID_INFERENCE_FAILED, detail=type(exc).__name__) from exc
    except Exception as exc:  # noqa: BLE001 - 推理异常统一转成明确错误码
        logger.exception("声学 LID 推理异常")
        raise AppError(ErrorCode.LID_INFERENCE_FAILED, detail=type(exc).__name__) from exc

    accepted = (
        result.confidence >= s.lid_acoustic_confidence
        and result.margin >= s.lid_min_margin
        and result.window_agreement >= s.lid_min_window_agreement
    )
    label = result.top1_label
    code = LID_CODE_BY_LABEL.get(label, "")
    name = LANGUAGE_NAMES.get(code, "")
    topk = [
        [LID_CODE_BY_LABEL.get(lbl, lbl), prob] for lbl, prob in result.topk
    ]
    raw = {
        "engine": "wav2vec2-lid15",
        "method": "acoustic",
        "model": s.lid_checkpoint.stem,
        "topk": topk,
        "numWindows": result.num_windows,
        "windowAgreement": result.window_agreement,
        "margin": result.margin,
        "durationSec": result.duration_sec,
        "lowConfidence": not accepted,
    }
    if not accepted or not code:
        return LidResponse(languageCode="", languageName="", confidence=result.confidence, raw=raw)
    return LidResponse(languageCode=code, languageName=name, confidence=result.confidence, raw=raw)