"""LID 服务：文本语种识别入口。"""

from __future__ import annotations

import logging
import re

from common.config import Settings, get_settings
from common.errors import AppError, ErrorCode

from .config import LidSettings
from .schemas import LidResponse
from .text_lid import detect

logger = logging.getLogger(__name__)

_CONTROL_RE = re.compile(r"[\x00-\x08\x0b\x0c\x0e-\x1f\x7f]")


def recognize_text(text: str, settings: Settings | None = None) -> LidResponse:
    """识别文本语种。输入非法抛 AppError；识别不出返回空 code（HTTP 仍为 200）。"""
    cfg = LidSettings.load(settings)
    cleaned = _CONTROL_RE.sub("", text or "").strip()
    if not cleaned:
        raise AppError(ErrorCode.LID_EMPTY_TEXT)
    if len(cleaned) > cfg.max_chars:
        raise AppError(ErrorCode.LID_TEXT_TOO_LONG, max=cfg.max_chars)

    try:
        result = detect(cleaned, threshold=cfg.confidence_threshold)
    except Exception as exc:  # 规则引擎不应抛错；兜底转成明确错误码
        logger.exception("文本语种识别异常")
        raise AppError(ErrorCode.LID_UNAVAILABLE, detail=type(exc).__name__) from exc

    raw = result.raw()
    raw["chars"] = len(cleaned)
    return LidResponse(
        languageCode=result.language_code,
        languageName=result.language_name,
        confidence=result.confidence,
        raw=raw,
    )