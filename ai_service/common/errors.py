"""统一错误码与响应结构。

所有错误响应形如::

    {"code": "ASR_MODEL_MISSING", "message": "中文提示", "messageEn": "English hint", "detail": ...}

成功响应直接返回各接口的 schema（LID / ASR / CHAT），不额外包一层。
"""

from __future__ import annotations

from enum import Enum
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException


class ErrorCode(str, Enum):
    # ---- LID ----
    LID_EMPTY_TEXT = "LID_EMPTY_TEXT"
    LID_TEXT_TOO_LONG = "LID_TEXT_TOO_LONG"
    LID_UNAVAILABLE = "LID_UNAVAILABLE"
    # ---- LID（音频 / 声学模型）----
    LID_EMPTY_FILE = "LID_EMPTY_FILE"
    LID_TOO_LARGE = "LID_TOO_LARGE"
    LID_BAD_FORMAT = "LID_BAD_FORMAT"
    LID_TOO_LONG = "LID_TOO_LONG"
    LID_AUDIO_TOO_SHORT = "LID_AUDIO_TOO_SHORT"
    LID_AUDIO_UNUSABLE = "LID_AUDIO_UNUSABLE"
    LID_MODEL_MISSING = "LID_MODEL_MISSING"
    LID_INFERENCE_FAILED = "LID_INFERENCE_FAILED"
    # ---- ASR（仅 FunASR，无任何兜底 ASR）----
    ASR_EMPTY_FILE = "ASR_EMPTY_FILE"
    ASR_TOO_LARGE = "ASR_TOO_LARGE"
    ASR_BAD_FORMAT = "ASR_BAD_FORMAT"
    ASR_TOO_LONG = "ASR_TOO_LONG"
    ASR_UNUSABLE = "ASR_UNUSABLE"
    ASR_MODEL_MISSING = "ASR_MODEL_MISSING"
    ASR_INFERENCE_FAILED = "ASR_INFERENCE_FAILED"
    # ---- Ollama ----
    CHAT_EMPTY_TEXT = "CHAT_EMPTY_TEXT"
    CHAT_TEXT_TOO_LONG = "CHAT_TEXT_TOO_LONG"
    OLLAMA_UNAVAILABLE = "OLLAMA_UNAVAILABLE"
    OLLAMA_TIMEOUT = "OLLAMA_TIMEOUT"
    OLLAMA_MODEL_NOT_FOUND = "OLLAMA_MODEL_NOT_FOUND"
    OLLAMA_BAD_RESPONSE = "OLLAMA_BAD_RESPONSE"
    # ---- 通用 ----
    BAD_REQUEST = "BAD_REQUEST"
    NOT_FOUND = "NOT_FOUND"
    INTERNAL_ERROR = "INTERNAL_ERROR"


# code -> (HTTP 状态码, 中文提示, 英文提示)
ERROR_META: dict[ErrorCode, tuple[int, str, str]] = {
    ErrorCode.LID_EMPTY_TEXT: (400, "请输入需要识别语种的文字", "Please enter text to detect its language"),
    ErrorCode.LID_TEXT_TOO_LONG: (400, "文字过长，请控制在 {max} 字以内", "Text is too long; keep it within {max} characters"),
    ErrorCode.LID_UNAVAILABLE: (503, "语种识别暂不可用，请稍后重试", "Language detection is temporarily unavailable, please try again later"),
    ErrorCode.LID_EMPTY_FILE: (400, "请上传非空的音频文件", "Please upload a non-empty audio file"),
    ErrorCode.LID_TOO_LARGE: (413, "音频文件不能超过 {max} MiB", "Audio file must not exceed {max} MiB"),
    ErrorCode.LID_BAD_FORMAT: (415, "仅支持 WAV、MP3、FLAC、OGG 音频", "Only WAV, MP3, FLAC and OGG audio are supported"),
    ErrorCode.LID_TOO_LONG: (422, "音频不能超过 {max} 秒", "Audio must not exceed {max} seconds"),
    ErrorCode.LID_AUDIO_TOO_SHORT: (422, "音频太短（至少需要 {min} 秒），无法判断语种", "Audio is too short (at least {min} s) to detect the language"),
    ErrorCode.LID_AUDIO_UNUSABLE: (422, "音频没有有效人声或为静音，请重新录音或上传", "No usable speech in the audio; please record again or upload another file"),
    ErrorCode.LID_MODEL_MISSING: (503, "语种识别模型缺失或不可用，请稍后重试或手动填写", "Language detection model is missing or unavailable; try again later or fill in the language manually"),
    ErrorCode.LID_INFERENCE_FAILED: (503, "语种识别失败，请稍后重试或手动填写", "Language detection failed; try again later or fill in the language manually"),
    ErrorCode.ASR_EMPTY_FILE: (400, "请上传非空的音频文件", "Please upload a non-empty audio file"),
    ErrorCode.ASR_TOO_LARGE: (413, "音频文件不能超过 {max} MiB", "Audio file must not exceed {max} MiB"),
    ErrorCode.ASR_BAD_FORMAT: (415, "仅支持 WAV、MP3、FLAC、OGG 音频", "Only WAV, MP3, FLAC and OGG audio are supported"),
    ErrorCode.ASR_TOO_LONG: (422, "录音不能超过 {max} 秒", "Recording must not exceed {max} seconds"),
    ErrorCode.ASR_UNUSABLE: (422, "未能识别出有效文字，请重新录音或改用文本输入", "No speech was recognized; please record again or type your message"),
    ErrorCode.ASR_MODEL_MISSING: (503, "语音识别模型缺失或不可用，请改用文本输入", "Speech recognition model is missing or unavailable; please type instead"),
    ErrorCode.ASR_INFERENCE_FAILED: (503, "语音识别失败，请改用文本输入", "Speech recognition failed; please type instead"),
    ErrorCode.CHAT_EMPTY_TEXT: (400, "请输入要发送的内容", "Please enter a message"),
    ErrorCode.CHAT_TEXT_TOO_LONG: (400, "消息不能超过 {max} 字", "Message must not exceed {max} characters"),
    ErrorCode.OLLAMA_UNAVAILABLE: (503, "客服模型暂时不可用，请稍后重试", "Support model is temporarily unavailable, please try again later"),
    ErrorCode.OLLAMA_TIMEOUT: (504, "客服模型响应超时，请重试", "Support model timed out, please try again"),
    ErrorCode.OLLAMA_MODEL_NOT_FOUND: (503, "未找到配置的客服模型，请检查本地 Ollama", "Configured support model was not found in local Ollama"),
    ErrorCode.OLLAMA_BAD_RESPONSE: (502, "客服模型返回异常，请重试", "Support model returned an invalid response, please try again"),
    ErrorCode.BAD_REQUEST: (400, "请求参数不合法", "Invalid request parameters"),
    ErrorCode.NOT_FOUND: (404, "接口不存在", "Endpoint not found"),
    ErrorCode.INTERNAL_ERROR: (500, "服务内部错误，请稍后重试", "Internal server error, please try again later"),
}


class AppError(Exception):
    """业务错误：携带稳定错误码与双语提示，由异常处理器统一转成 JSON。"""

    def __init__(self, code: ErrorCode, detail: Any = None, **fmt: Any) -> None:
        _, zh, en = ERROR_META[code]
        self.code = code
        self.status_code = ERROR_META[code][0]
        self.message = zh.format(**fmt) if fmt else zh
        self.message_en = en.format(**fmt) if fmt else en
        self.detail = detail
        super().__init__(f"{code.value}: {self.message}")


def error_payload(code: ErrorCode, detail: Any = None, **fmt: Any) -> dict[str, Any]:
    _, zh, en = ERROR_META[code]
    return {
        "code": code.value,
        "message": zh.format(**fmt) if fmt else zh,
        "messageEn": en.format(**fmt) if fmt else en,
        "detail": detail,
    }


def install_error_handlers(app: FastAPI) -> None:
    @app.exception_handler(AppError)
    async def _app_error(_: Request, exc: AppError) -> JSONResponse:
        # 直接用 AppError 已按 fmt 格式化好的双语提示，避免 {max}/{min} 等占位符原样返回
        return JSONResponse(
            status_code=exc.status_code,
            content={
                "code": exc.code.value,
                "message": exc.message,
                "messageEn": exc.message_en,
                "detail": exc.detail,
            },
        )

    @app.exception_handler(RequestValidationError)
    async def _validation_error(_: Request, exc: RequestValidationError) -> JSONResponse:
        return JSONResponse(status_code=400, content=error_payload(ErrorCode.BAD_REQUEST, str(exc.errors()[:2])))

    @app.exception_handler(StarletteHTTPException)
    async def _http_error(_: Request, exc: StarletteHTTPException) -> JSONResponse:
        code = ErrorCode.NOT_FOUND if exc.status_code == 404 else ErrorCode.INTERNAL_ERROR
        return JSONResponse(status_code=exc.status_code, content=error_payload(code, str(exc.detail)))

    @app.exception_handler(Exception)
    async def _unhandled(_: Request, exc: Exception) -> JSONResponse:
        return JSONResponse(status_code=500, content=error_payload(ErrorCode.INTERNAL_ERROR))