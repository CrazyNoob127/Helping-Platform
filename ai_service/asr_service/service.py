"""ASR 服务：上传校验 + FunASR 识别（无任何其他 ASR / 无降级）。"""

from __future__ import annotations

import io
import logging
from functools import lru_cache

from common.config import Settings, get_settings
from common.errors import AppError, ErrorCode
from lid_service.text_lid import detect

from .config import AsrSettings
from .pool import FunASRModelPool, FunASRUnavailable, map_pool_error
from .schemas import AsrLanguage, AsrResponse

logger = logging.getLogger(__name__)

ALLOWED_FORMATS = frozenset({"WAV", "WAVEX", "MP3", "MPEG", "FLAC", "OGG"})
ALLOWED_CHANNELS = frozenset({1, 2})
ALLOWED_RATES = frozenset({8000, 11025, 12000, 16000, 22050, 24000, 32000, 44100, 48000, 48000})

# 语种代码 -> FunASR 语种提示词（“语音转写成{language}”模板）
_FUNASR_PROMPTS: dict[str, str] = {
    "zh": "中文",
    "en": "英文",
    "yue": "粤语",
    "ja": "日文",
    "ko": "韩文",
    "vi": "越南语",
    "id": "印尼语",
    "th": "泰语",
    "ms": "马来语",
    "tl": "菲律宾语",
    "ar": "阿拉伯语",
    "hi": "印地语",
    "pt": "葡萄牙语",
    "nl": "荷兰语",
    "pl": "波兰语",
}


@lru_cache(maxsize=1)
def _pool() -> FunASRModelPool:
    cfg = AsrSettings.load()
    return FunASRModelPool(cfg.source_dir, cfg.model_dir, cfg.model_name, cfg.device)


def reset_pool() -> None:
    """清空模型池缓存（测试或切换模型后调用）。"""
    _pool.cache_clear()
    FunASRModelPool._pool.clear()


def _decode(data: bytes, cfg: AsrSettings):
    import numpy as np
    import soundfile as sf

    try:
        with sf.SoundFile(io.BytesIO(data)) as audio:
            fmt = audio.format
            rate = audio.samplerate
            channels = audio.channels
            frames = audio.frames
            if fmt not in ALLOWED_FORMATS:
                raise AppError(ErrorCode.ASR_BAD_FORMAT, detail=f"format={fmt}")
            if channels not in ALLOWED_CHANNELS or rate not in ALLOWED_RATES:
                raise AppError(ErrorCode.ASR_BAD_FORMAT, detail=f"channels={channels}, rate={rate}")
            if frames > rate * cfg.max_seconds:
                raise AppError(ErrorCode.ASR_TOO_LONG, max=cfg.max_seconds)
            samples = audio.read(frames=-1, dtype="float32", always_2d=True)
    except AppError:
        raise
    except Exception as exc:
        raise AppError(ErrorCode.ASR_BAD_FORMAT, detail=type(exc).__name__) from exc

    if samples.size == 0:
        raise AppError(ErrorCode.ASR_UNUSABLE)
    if not np.isfinite(samples).all() or not np.any(samples):
        raise AppError(ErrorCode.ASR_UNUSABLE, detail="silent audio")
    mono = samples.mean(axis=1).astype("float32")
    duration = round(len(mono) / rate, 3)
    if duration > cfg.max_seconds + 0.05:
        raise AppError(ErrorCode.ASR_TOO_LONG, max=cfg.max_seconds)
    return mono, rate, duration


def transcribe(data: bytes, filename: str = "", language: str = "auto", settings: Settings | None = None) -> AsrResponse:
    """识别一段音频。仅 FunASR；模型缺失或推理失败直接抛 AppError（503）。"""
    cfg = AsrSettings.load(settings)

    if not data:
        raise AppError(ErrorCode.ASR_EMPTY_FILE)
    if len(data) > cfg.max_bytes:
        raise AppError(ErrorCode.ASR_TOO_LARGE, max=round(cfg.max_bytes / (1024 * 1024)))

    lang_key = (language or "auto").strip().lower()
    if lang_key not in ("auto", "") and lang_key not in _FUNASR_PROMPTS:
        raise AppError(ErrorCode.BAD_REQUEST, detail=f"unsupported language={language}")
    prompt = _FUNASR_PROMPTS.get(lang_key) if lang_key != "auto" else None

    samples, rate, duration = _decode(data, cfg)

    try:
        result = _pool().transcribe(samples, rate, prompt=prompt)
    except (FunASRUnavailable, Exception) as exc:  # noqa: BLE001 - 统一映射为明确错误码
        raise map_pool_error(exc) from exc

    detected = detect(result.text, threshold=0.55)
    language_obj = (
        AsrLanguage(languageCode=detected.language_code, languageName=detected.language_name)
        if detected.language_code
        else None
    )
    return AsrResponse(
        text=result.text,
        duration=duration,
        language=language_obj,
        engine="funasr",
        model=result.model_name,
        latencyMs=round(result.load_ms + result.infer_ms, 1),
    )