"""集中配置：``.env`` 文件 + 环境变量。

优先级：真实环境变量 > ``ai_service/.env`` > 代码默认值。
所有相对路径一律以 ``ai_service/`` 为基准，换机器、换盘符都不需要改代码。
"""

from __future__ import annotations

import os
from dataclasses import dataclass
from functools import lru_cache
from pathlib import Path

AI_SERVICE_ROOT = Path(__file__).resolve().parents[1]
ENV_FILE = AI_SERVICE_ROOT / ".env"


def _load_dotenv(path: Path) -> None:
    """把 .env 里的键值写入 os.environ（不覆盖已存在的真实环境变量）。"""
    if not path.is_file():
        return
    try:
        lines = path.read_text(encoding="utf-8").splitlines()
    except OSError:
        return
    for raw in lines:
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, _, value = line.partition("=")
        key = key.strip()
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in "\"'":
            value = value[1:-1]
        if key:
            os.environ.setdefault(key, value)


def _str(name: str, default: str) -> str:
    value = os.getenv(name)
    return default if value is None or not value.strip() else value.strip()


def _int(name: str, default: int) -> int:
    try:
        return int(_str(name, str(default)))
    except ValueError:
        return default


def _float(name: str, default: float) -> float:
    try:
        return float(_str(name, str(default)))
    except ValueError:
        return default


def _bool(name: str, default: bool) -> bool:
    value = _str(name, "1" if default else "0").lower()
    return value in {"1", "true", "yes", "on"}


def _path(name: str, default_rel: str) -> Path:
    raw = _str(name, default_rel)
    path = Path(raw).expanduser()
    return path if path.is_absolute() else (AI_SERVICE_ROOT / path).resolve()


@dataclass(frozen=True)
class Settings:
    """服务配置快照（启动时读取一次，可通过 get_settings.cache_clear() 刷新）。"""

    root: Path

    # ---- 服务自身 ----
    host: str
    port: int
    log_level: str

    # ---- 文本 LID ----
    lid_confidence: float
    lid_max_chars: int

    # ---- FunASR ----
    asr_max_bytes: int
    asr_max_seconds: int
    asr_sample_rate: int
    asr_device: str
    funasr_source_dir: Path
    funasr_model_dir: Path
    funasr_model_name: str

    # ---- Ollama ----
    ollama_base_url: str
    ollama_model: str
    ollama_connect_timeout: float
    ollama_read_timeout: float
    ollama_max_retries: int
    ollama_history_turns: int
    ollama_history_chars: int
    ollama_max_tokens: int
    ollama_temperature: float
    ollama_think: bool


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    _load_dotenv(ENV_FILE)
    return Settings(
        root=AI_SERVICE_ROOT,
        host=_str("AI_HOST", "127.0.0.1"),
        port=_int("AI_PORT", 8000),
        log_level=_str("LOG_LEVEL", "INFO").upper(),
        lid_confidence=_float("LID_CONFIDENCE", 0.55),
        lid_max_chars=_int("LID_MAX_CHARS", 1000),
        asr_max_bytes=_int("ASR_MAX_BYTES", 10 * 1024 * 1024),
        asr_max_seconds=_int("ASR_MAX_SECONDS", 30),
        asr_sample_rate=_int("ASR_SAMPLE_RATE", 16000),
        asr_device=_str("ASR_DEVICE", "auto"),
        funasr_source_dir=_path("FUNASR_SOURCE_DIR", "vendor/FunASR"),
        funasr_model_dir=_path(
            "FUNASR_MODEL_DIR", "models/FunAudioLLM/Fun-ASR-MLT-Nano-2512"
        ),
        funasr_model_name=_str("FUNASR_MODEL_NAME", "Fun-ASR-MLT-Nano-2512"),
        ollama_base_url=_str("OLLAMA_BASE_URL", "http://127.0.0.1:11434").rstrip("/"),
        ollama_model=_str("OLLAMA_MODEL", "qwen3:4b"),
        ollama_connect_timeout=_float("OLLAMA_CONNECT_TIMEOUT", 2.0),
        ollama_read_timeout=_float("OLLAMA_READ_TIMEOUT", 180.0),
        ollama_max_retries=_int("OLLAMA_MAX_RETRIES", 1),
        ollama_history_turns=_int("OLLAMA_HISTORY_TURNS", 6),
        ollama_history_chars=_int("OLLAMA_HISTORY_CHARS", 3000),
        ollama_max_tokens=_int("OLLAMA_MAX_TOKENS", 1536),
        ollama_temperature=_float("OLLAMA_TEMPERATURE", 0.3),
        ollama_think=_bool("OLLAMA_THINK", True),
    )