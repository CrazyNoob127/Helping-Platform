"""LID 服务配置（阈值与长度上限来自 common.config.Settings）。"""

from __future__ import annotations

from dataclasses import dataclass

from common.config import Settings, get_settings


@dataclass(frozen=True)
class LidSettings:
    confidence_threshold: float
    max_chars: int

    @classmethod
    def load(cls, settings: Settings | None = None) -> "LidSettings":
        s = settings or get_settings()
        return cls(confidence_threshold=s.lid_confidence, max_chars=s.lid_max_chars)