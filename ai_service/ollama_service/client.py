"""Ollama 客户端：``/api/chat`` 流式（NDJSON）、超时、重试上限、健康检查。"""

from __future__ import annotations

import json
import logging
import time
from typing import Iterable, Iterator

import requests

from common.config import Settings, get_settings
from common.errors import AppError, ErrorCode

logger = logging.getLogger(__name__)


class OllamaClient:
    def __init__(self, settings: Settings | None = None) -> None:
        s = settings or get_settings()
        self.base_url = s.ollama_base_url.rstrip("/")
        self.model = s.ollama_model
        self.connect_timeout = s.ollama_connect_timeout
        self.read_timeout = s.ollama_read_timeout
        self.max_retries = max(0, s.ollama_max_retries)
        self.max_tokens = s.ollama_max_tokens
        self.temperature = s.ollama_temperature
        self.think = s.ollama_think

    # ---------- 健康检查 ----------
    def list_models(self) -> list[str]:
        try:
            resp = requests.get(f"{self.base_url}/api/tags", timeout=(self.connect_timeout, 3))
            resp.raise_for_status()
            payload = resp.json()
            return [str(item.get("name", "")) for item in payload.get("models", [])]
        except requests.RequestException as exc:
            raise AppError(ErrorCode.OLLAMA_UNAVAILABLE, detail=type(exc).__name__) from exc

    def health(self) -> tuple[bool, str]:
        try:
            models = self.list_models()
        except AppError as exc:
            return False, exc.message
        if self.model in models:
            return True, "ready"
        return False, "模型未找到：" + self.model

    # ---------- 对话 ----------
    def chat_stream(self, messages: list[dict[str, str]]) -> Iterator[str]:
        """流式生成，逐段产出文本。连接失败时在「尚未产出任何内容」前按上限重试。"""
        payload = {
            "model": self.model,
            "messages": messages,
            "stream": True,
            # qwen3:4b 为思考型模型：think=true 时 Ollama 把思考过程与最终答复分开返回，
            # 这里只取 message.content，message.thinking 直接忽略。
            "think": self.think,
            "options": {"temperature": self.temperature, "num_predict": self.max_tokens},
        }
        attempt = 0
        while True:
            produced = False
            try:
                with requests.post(
                    f"{self.base_url}/api/chat",
                    json=payload,
                    stream=True,
                    timeout=(self.connect_timeout, self.read_timeout),
                ) as resp:
                    if resp.status_code == 404:
                        raise AppError(ErrorCode.OLLAMA_MODEL_NOT_FOUND, detail="model not found")
                    if resp.status_code >= 400:
                        raise AppError(ErrorCode.OLLAMA_UNAVAILABLE, detail=f"http {resp.status_code}")
                    for line in resp.iter_lines(decode_unicode=True):
                        if not line:
                            continue
                        try:
                            chunk = json.loads(line)
                        except json.JSONDecodeError:
                            continue
                        if chunk.get("error"):
                            raise AppError(ErrorCode.OLLAMA_BAD_RESPONSE, detail=str(chunk["error"])[:200])
                        piece = (chunk.get("message") or {}).get("content")
                        if piece:
                            produced = True
                            yield piece
                        if chunk.get("done") is True:
                            return
                if not produced:
                    raise AppError(ErrorCode.OLLAMA_BAD_RESPONSE, detail="empty response")
                return
            except AppError:
                raise
            except requests.exceptions.Timeout as exc:
                if produced or attempt >= self.max_retries:
                    raise AppError(ErrorCode.OLLAMA_TIMEOUT) from exc
            except requests.exceptions.ConnectionError as exc:
                if produced or attempt >= self.max_retries:
                    raise AppError(ErrorCode.OLLAMA_UNAVAILABLE) from exc
            except requests.RequestException as exc:
                raise AppError(ErrorCode.OLLAMA_UNAVAILABLE, detail=type(exc).__name__) from exc
            attempt += 1
            time.sleep(0.4 * attempt)


def iter_ndjson_lines(lines: Iterable[str]) -> Iterator[dict]:
    """辅助函数：把 NDJSON 文本行解析为 dict（测试用）。"""
    for line in lines:
        if not line.strip():
            continue
        try:
            yield json.loads(line)
        except json.JSONDecodeError:
            continue