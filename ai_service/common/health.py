"""健康检查：逐项报告 LID / FunASR / Ollama 状态，模型缺失时明确标 DOWN。"""

from __future__ import annotations

import importlib.util

from .config import Settings, get_settings

SERVICE_NAME = "helpinghand-ai-service"
VERSION = "2.0.0"


def _check_lid(settings: Settings) -> dict:
    return {
        "status": "UP",
        "engine": "rule-based text lid",
        "detail": f"confidenceThreshold={settings.lid_confidence}, maxChars={settings.lid_max_chars}",
    }


def _check_asr(settings: Settings) -> dict:
    from asr_service.pool import FunASRModelPool

    pool = FunASRModelPool(
        settings.funasr_source_dir, settings.funasr_model_dir, settings.funasr_model_name, settings.asr_device
    )
    ok, detail = pool.availability()
    if ok and importlib.util.find_spec("torch") is None:
        ok, detail = False, "torch 未安装"
    return {
        "status": "UP" if ok else "DOWN",
        "engine": "funasr",
        "model": settings.funasr_model_name,
        "detail": detail or "ready",
    }


def _check_ollama(settings: Settings) -> dict:
    from ollama_service.client import OllamaClient

    ok, detail = OllamaClient(settings).health()
    return {
        "status": "UP" if ok else "DOWN",
        "engine": "ollama",
        "model": settings.ollama_model,
        "detail": detail,
    }


def build_health(settings: Settings | None = None) -> dict:
    s = settings or get_settings()
    checks = {
        "lid": _check_lid(s),
        "asr": _check_asr(s),
        "ollama": _check_ollama(s),
    }
    overall = "UP" if all(item["status"] == "UP" for item in checks.values()) else "DEGRADED"
    return {"status": overall, "service": SERVICE_NAME, "version": VERSION, "checks": checks}