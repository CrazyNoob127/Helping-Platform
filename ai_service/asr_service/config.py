"""ASR 服务配置。"""

from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path

from common.config import Settings, get_settings


@dataclass(frozen=True)
class AsrSettings:
    max_bytes: int
    max_seconds: int
    sample_rate: int
    device: str
    source_dir: Path
    model_dir: Path
    model_name: str

    @classmethod
    def load(cls, settings: Settings | None = None) -> "AsrSettings":
        s = settings or get_settings()
        return cls(
            max_bytes=s.asr_max_bytes,
            max_seconds=s.asr_max_seconds,
            sample_rate=s.asr_sample_rate,
            device=s.asr_device,
            source_dir=s.funasr_source_dir,
            model_dir=s.funasr_model_dir,
            model_name=s.funasr_model_name,
        )