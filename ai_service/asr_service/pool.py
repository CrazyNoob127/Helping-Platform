"""FunASR 模型池：懒加载 + 单进程串行推理 + 实例缓存。

模型来自本地目录（默认 ``models/FunAudioLLM/Fun-ASR-MLT-Nano-2512``），
FunASR 源码来自 ``vendor/FunASR``（通过 sys.path 注入，不依赖 pip 安装）。
"""

from __future__ import annotations

import logging
import os
import sys
import threading
import time
from dataclasses import dataclass
from pathlib import Path
from typing import Any

import numpy as np

from common.errors import AppError, ErrorCode

from . import audio_utils

logger = logging.getLogger(__name__)

REQUIRED_MODEL_FILES: tuple[str, ...] = (
    "configuration.json",
    "config.yaml",
    "model.pt",
    "multilingual.tiktoken",
    "Qwen3-0.6B/config.json",
    "Qwen3-0.6B/tokenizer.json",
)


class FunASRUnavailable(RuntimeError):
    """FunASR 源码或模型文件缺失。"""


class FunASRInferenceError(RuntimeError):
    """FunASR 推理失败或没有识别出文字。"""


@dataclass(frozen=True)
class FunASRResult:
    text: str
    model_name: str
    load_ms: float
    infer_ms: float
    device: str
    audio_seconds: float


class FunASRModelPool:
    """全局模型池：同一模型目录在一次进程里只加载一次。"""

    _pool: dict[tuple[str, str], Any] = {}
    _pool_lock = threading.Lock()

    def __init__(self, source_dir: Path, model_dir: Path, model_name: str, device: str = "auto") -> None:
        self.source_dir = source_dir
        self.model_dir = model_dir
        self.model_name = model_name
        self.device = device
        self._infer_lock = threading.Lock()

    # ---------- 可用性 ----------
    def missing_model_files(self) -> list[str]:
        return [name for name in REQUIRED_MODEL_FILES if not (self.model_dir / name).is_file()]

    def availability(self) -> tuple[bool, str]:
        if not (self.source_dir / "funasr" / "__init__.py").is_file():
            return False, f"FunASR 源码目录缺失：{self.source_dir}"
        missing = self.missing_model_files()
        if missing:
            return False, f"FunASR 模型文件缺失：{', '.join(missing)}（目录 {self.model_dir}）"
        return True, ""

    # ---------- 加载 ----------
    def _ensure_funasr(self) -> None:
        source = self.source_dir
        if not (source / "funasr" / "__init__.py").is_file():
            raise FunASRUnavailable(f"找不到 FunASR 源码目录：{source}")
        if str(source) not in sys.path:
            sys.path.insert(0, str(source))
        # 只用本地权重，禁止联网下载
        os.environ.setdefault("HF_HUB_OFFLINE", "1")
        os.environ.setdefault("FUNASR_MODELSCOPE_LOCAL_ONLY", "1")

    def _resolve_device(self) -> str:
        if self.device != "auto":
            if self.device.startswith("cuda"):
                import torch

                if not torch.cuda.is_available():
                    raise FunASRUnavailable("ASR_DEVICE 指定了 cuda，但当前环境不可用")
            return self.device
        import torch

        return "cuda" if torch.cuda.is_available() else "cpu"

    def get(self) -> tuple[Any, str, float]:
        """取模型实例（首次加载，之后命中缓存）。返回 (model, device, load_ms)。"""
        ok, reason = self.availability()
        if not ok:
            raise FunASRUnavailable(reason)

        device = self._resolve_device()
        key = (str(self.model_dir), device)
        cached = self._pool.get(key)
        if cached is not None:
            return cached, device, 0.0

        with self._pool_lock:
            cached = self._pool.get(key)
            if cached is not None:
                return cached, device, 0.0

            start = time.perf_counter()
            self._ensure_funasr()
            try:
                import torch
                from funasr import AutoModel  # noqa: PLC0415  体积大，按需导入

                kwargs: dict[str, Any] = {
                    "model": str(self.model_dir),
                    "device": device,
                    "disable_update": True,
                    "disable_pbar": True,
                    "trust_remote_code": False,
                }
                if device.startswith("cuda") and torch.cuda.is_bf16_supported():
                    kwargs["llm_dtype"] = "bf16"
                model = AutoModel(**kwargs)
            except FunASRUnavailable:
                raise
            except Exception as exc:
                raise FunASRUnavailable(f"FunASR 模型加载失败：{exc}") from exc

            load_ms = round((time.perf_counter() - start) * 1000, 1)
            self._pool[key] = model
            logger.info("FunASR 模型已加载：%s（device=%s，%.0f ms）", self.model_name, device, load_ms)
            return model, device, load_ms

    # ---------- 推理 ----------
    def transcribe(self, samples: np.ndarray, rate: int, prompt: str | None = None) -> FunASRResult:
        """对采样点做识别；prompt 是语种提示（如「中文」），None 表示让模型自行判断。"""
        try:
            audio, duration = audio_utils.prepare(samples, rate, 16000)
        except audio_utils.AudioDecodeError as exc:
            raise FunASRInferenceError(str(exc)) from exc

        model, device, load_ms = self.get()
        import torch

        start = time.perf_counter()
        with self._infer_lock, torch.inference_mode():
            try:
                result = model.generate(
                    input=[torch.from_numpy(audio)],
                    batch_size=1,
                    cache={},
                    language=prompt,
                    itn=True,
                )
            except Exception as exc:
                raise FunASRInferenceError(f"FunASR 推理失败：{exc}") from exc
        infer_ms = round((time.perf_counter() - start) * 1000, 1)

        text = result[0].get("text") if result else None
        if not isinstance(text, str) or not text.strip():
            raise FunASRInferenceError("未识别出有效文字")
        return FunASRResult(
            text=text.strip(),
            model_name=self.model_name,
            load_ms=load_ms,
            infer_ms=infer_ms,
            device=device,
            audio_seconds=duration,
        )


def map_pool_error(exc: Exception) -> AppError:
    """把模型池异常映射为统一错误码（不泄露本机绝对路径细节，仅保留缺哪个文件）。"""
    if isinstance(exc, FunASRUnavailable):
        logger.error("FunASR 不可用：%s", exc)
        return AppError(ErrorCode.ASR_MODEL_MISSING, detail=str(exc))
    logger.error("FunASR 识别失败：%s", exc)
    return AppError(ErrorCode.ASR_INFERENCE_FAILED, detail=str(exc))