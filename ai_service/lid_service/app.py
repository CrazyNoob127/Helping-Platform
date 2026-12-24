"""LID 路由：``POST /api/lid``。

既可挂到统一入口（main.py），也可独立启动::

    python -m uvicorn lid_service.app:app --host 127.0.0.1 --port 8101
"""

from __future__ import annotations

from fastapi import APIRouter, FastAPI

from common.config import get_settings
from common.errors import install_error_handlers

from .schemas import LidRequest, LidResponse
from .service import recognize_text

router = APIRouter(prefix="/api", tags=["lid"])


@router.post("/lid", response_model=LidResponse, summary="文本语种识别")
def recognize(req: LidRequest) -> LidResponse:
    return recognize_text(req.text)


def create_app() -> FastAPI:
    app = FastAPI(title="搭把手 LID 语种识别服务", version="2.0.0")
    install_error_handlers(app)
    app.include_router(router)

    @app.get("/health", tags=["health"])
    def health() -> dict:
        settings = get_settings()
        return {
            "status": "UP",
            "service": "lid_service",
            "engine": "rule-based text lid",
            "confidenceThreshold": settings.lid_confidence,
            "maxChars": settings.lid_max_chars,
        }

    return app


app = create_app()