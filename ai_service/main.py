"""搭把手本地 AI 服务统一入口。

启动（在 ai_service 目录下）::

    D:\\Anaconda\\envs\\SDXX\\python.exe -m uvicorn main:app --host 127.0.0.1 --port 8000

接口：
- GET  /health              逐项健康检查
- POST /api/lid             文本语种识别（规则引擎）
- POST /api/lid/audio       音频语种识别（wav2vec2 声学模型，multipart）
- POST /api/asr             FunASR 语音识别（multipart）
- POST /api/chat            Ollama 客服对话（SSE，可选调试）
"""

from __future__ import annotations

import logging

from fastapi import FastAPI
from fastapi.responses import JSONResponse

from asr_service.app import router as asr_router
from common.config import get_settings
from common.errors import install_error_handlers
from common.health import build_health
from common.logging import setup_logging
from lid_service.app import router as lid_router
from ollama_service.app import router as chat_router

logger = logging.getLogger(__name__)


def create_app() -> FastAPI:
    settings = get_settings()
    setup_logging(settings.log_level)

    app = FastAPI(
        title="搭把手本地 AI 服务",
        description="LID 语种识别 + FunASR 语音识别 + Ollama 客服封装（仅监听本机）",
        version="2.0.0",
    )
    install_error_handlers(app)
    app.include_router(lid_router)
    app.include_router(asr_router)
    app.include_router(chat_router)

    @app.get("/health", tags=["health"], summary="健康检查")
    def health() -> JSONResponse:
        payload = build_health(settings)
        # 始终返回 200，由 status 字段表达 UP / DEGRADED，便于探活区分「进程活着」与「依赖齐全」
        return JSONResponse(payload)

    logger.info("ai_service 初始化完成：host=%s port=%s", settings.host, settings.port)
    return app


app = create_app()


if __name__ == "__main__":
    import uvicorn

    _settings = get_settings()
    uvicorn.run("main:app", host=_settings.host, port=_settings.port, workers=1)