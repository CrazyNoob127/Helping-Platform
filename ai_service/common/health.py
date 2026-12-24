"""健康检查：逐项报告 LID / FunASR / Ollama 状态，模型缺失时明确标 DOWN。"""

from __future__ import annotations

import importlib.util

from .config import Settings, get_settings

SERVICE_NAME = "helpinghand-ai-service"
VERSION = "2.0.0"


def _check_lid(settings: Settings) -> dict:
    """LID：文本走规则引擎；音频走声学模型（权重/依赖缺失时标 DOWN，文本仍可用）。"""
    text_ok = True
    if not settings.lid_acoustic_enabled:
        return {
            "status": "UP",
            "engine": "rule-based text lid (acoustic disabled)",
            "detail": f"confidenceThreshold={settings.lid_confidence}, maxChars={settings.lid_max_chars}",
        }
    model_ok = settings.lid_checkpoint.is_file()
    deps_ok = importlib.util.find_spec("torch") is not None and importlib.util.find_spec("transformers") is not None
    ok = text_ok and model_ok and deps_ok
    if ok:
        detail = (
            f"acoustic={settings.lid_checkpoint.name}, device={settings.lid_device}, "
            f"window={settings.lid_window_seconds}s/{settings.lid_hop_seconds}s"
        )
    elif not model_ok:
        detail = f"缺少声学模型文件：{settings.lid_checkpoint.name}"
    else:
        detail = "缺少依赖：torch / transformers"
    return {
        "status": "UP" if ok else "DOWN",
        "engine": "wav2vec2-lid15 (audio) + rule-based (text)",
        "detail": detail,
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