"""Ollama 对话路由：``POST /api/chat``（SSE 流式）。

Java 后端默认直连 Ollama（11434）；本路由供独立调试与自测使用。
事件与 Java 侧保持一致：meta -> delta* -> done / error。
"""

from __future__ import annotations

import json
import logging
from collections.abc import Iterator

from fastapi import APIRouter, FastAPI
from fastapi.responses import StreamingResponse

from common.config import get_settings
from common.errors import AppError, ErrorCode, error_payload, install_error_handlers
from lid_service.text_lid import detect

from .client import OllamaClient
from .prompt_builder import build_messages, format_recognized_text, trim_history
from .schemas import ChatRequest

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/api", tags=["chat"])

MAX_TEXT_CHARS = 500


def _frame(event: str, data: dict) -> str:
    return f"event: {event}\ndata: {json.dumps(data, ensure_ascii=False)}\n\n"


def stream_chat(req: ChatRequest) -> Iterator[str]:
    settings = get_settings()
    text = (req.text or "").strip()
    if not text:
        raise AppError(ErrorCode.CHAT_EMPTY_TEXT)
    if len(text) > MAX_TEXT_CHARS:
        raise AppError(ErrorCode.CHAT_TEXT_TOO_LONG, max=MAX_TEXT_CHARS)

    code = (req.languageCode or "").strip()
    name = (req.languageName or "").strip()
    if not code or not name:
        detected = detect(text, threshold=settings.lid_confidence)
        code, name = detected.language_code, detected.language_name

    user_content = format_recognized_text(text, name)
    history = trim_history(
        [turn.model_dump() for turn in req.history],
        settings.ollama_history_turns,
        settings.ollama_history_chars,
    )
    messages = build_messages(history, user_content)

    yield _frame("meta", {"userContent": user_content, "languageCode": code, "languageName": name})

    client = OllamaClient(settings)
    parts: list[str] = []
    try:
        for delta in client.chat_stream(messages):
            parts.append(delta)
            yield _frame("delta", {"text": delta})
        yield _frame("done", {"content": "".join(parts), "languageCode": code, "languageName": name})
    except AppError as exc:
        yield _frame("error", error_payload(exc.code, exc.detail))
    except Exception as exc:  # noqa: BLE001
        logger.exception("Ollama 流式生成异常")
        yield _frame("error", error_payload(ErrorCode.OLLAMA_BAD_RESPONSE, type(exc).__name__))


@router.post("/chat", summary="Ollama 客服对话（SSE）")
def chat(req: ChatRequest) -> StreamingResponse:
    # 先做输入校验（抛 AppError 走统一 JSON 错误）；通过后再进入流式
    text = (req.text or "").strip()
    if not text:
        raise AppError(ErrorCode.CHAT_EMPTY_TEXT)
    if len(text) > MAX_TEXT_CHARS:
        raise AppError(ErrorCode.CHAT_TEXT_TOO_LONG, max=MAX_TEXT_CHARS)
    return StreamingResponse(
        stream_chat(req),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "X-Accel-Buffering": "no"},
    )


def create_app() -> FastAPI:
    app = FastAPI(title="搭把手 Ollama 客服封装", version="2.0.0")
    install_error_handlers(app)
    app.include_router(router)
    return app


app = create_app()