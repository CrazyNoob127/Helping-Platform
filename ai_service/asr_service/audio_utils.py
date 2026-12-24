"""音频预处理：统一成 16 kHz 单声道 float32。"""

from __future__ import annotations

import logging

import numpy as np

logger = logging.getLogger(__name__)


class AudioDecodeError(ValueError):
    """音频为空、含无效值或时长不合理。"""


def to_mono(samples: np.ndarray) -> np.ndarray:
    """多声道取平均成单声道 float32。"""
    audio = np.asarray(samples, dtype="float32")
    if audio.ndim > 1:
        audio = audio.mean(axis=1)
    if not audio.size:
        raise AudioDecodeError("音频为空")
    if not np.isfinite(audio).all():
        raise AudioDecodeError("音频包含无效采样值")
    return audio


def resample(samples: np.ndarray, rate: int, target_rate: int) -> np.ndarray:
    """重采样到目标采样率：优先 torchaudio 多相滤波，退回 numpy 线性插值。"""
    if rate == target_rate or not samples.size:
        return samples
    if rate <= 0:
        raise AudioDecodeError(f"采样率非法：{rate}")
    try:
        import torch
        from torchaudio.functional import resample as ta_resample  # noqa: PLC0415

        return ta_resample(torch.from_numpy(samples), int(rate), int(target_rate)).numpy().astype("float32")
    except Exception as exc:  # torchaudio 缺失时兜底
        logger.debug("torchaudio 重采样不可用（%s），退回线性插值", exc)
        target = max(1, int(round(samples.size * target_rate / rate)))
        return np.interp(np.linspace(0, samples.size - 1, target), np.arange(samples.size), samples).astype("float32")


def prepare(samples: np.ndarray, rate: int, target_rate: int = 16000, max_seconds: float | None = None) -> tuple[np.ndarray, float]:
    """单声道 + 重采样 + 限长，返回 (音频, 时长秒)。"""
    audio = to_mono(samples)
    audio = resample(audio, rate, target_rate)
    if not np.any(audio):
        raise AudioDecodeError("音频为静音")
    if max_seconds:
        limit = int(max_seconds * target_rate)
        if audio.size > limit:
            audio = audio[:limit]
    return audio, round(audio.size / target_rate, 3)