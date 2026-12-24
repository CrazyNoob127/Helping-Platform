"""LID 路由：``POST /api/lid``（文本）与 ``POST /api/lid/audio``（音频，声学模型）。

既可挂到统一入口（main.py），也可独立启动::

    python -m uvicorn lid_service.app:app --host 127.0.0.1 --port 8101
"""

from __future__ import annotations

from fastapi import APIRouter, FastAPI, File, UploadFile

from common.config import get_settings
from common.errors import install_error_handlers

from .schemas import LidRequest, LidResponse
from .service import recognize_audio, recognize_text

router = APIRouter(prefix="/api", tags=["lid"])


@router.post("/lid", response_model=LidResponse, summary="文本语种识别（规则引擎）")
def recognize(req: LidRequest) -> LidResponse:
    return recognize_text(req.text)


@router.post("/lid/audio", response_model=LidResponse, summary="音频语种识别（wav2vec2 声学模型，multipart: file）")
async def recognize_audio_route(
    file: UploadFile = File(..., description="WAV / MP3 / FLAC / OGG，≤10 MiB、≤30 秒"),
) -> LidResponse:
    data = await file.read()
    return recognize_audio(data, filename=file.filename or "")


def create_app() -> FastAPI:
    app = FastAPI(title="搭把手 LID 语种识别服务", version="2.1.0")
    install_error_handlers(app)
    app.include_router(router)

    @app.get("/health", tags=["health"])
    def health() -> dict:
        settings = get_settings()
        return {
            "status": "UP" if settings.lid_checkpoint.is_file() else "DOWN",
            "service": "lid_service",
            "engine": "wav2vec2-lid15 (audio) + rule-based (text)",
            "model": settings.lid_checkpoint.name,
            "confidenceThreshold": settings.lid_acoustic_confidence,
            "maxChars": settings.lid_max_chars,
        }

    return app


app = create_app()