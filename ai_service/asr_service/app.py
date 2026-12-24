"""ASR 路由：``POST /api/asr``（multipart 上传音频）。

独立启动::

    python -m uvicorn asr_service.app:app --host 127.0.0.1 --port 8102
"""

from __future__ import annotations

from fastapi import APIRouter, FastAPI, File, Form, UploadFile

from common.errors import AppError, ErrorCode, install_error_handlers

from .pool import map_pool_error
from .schemas import AsrResponse
from .service import AsrSettings, _pool, transcribe

router = APIRouter(prefix="/api", tags=["asr"])


@router.post("/asr", response_model=AsrResponse, summary="本地 FunASR 语音识别")
async def recognize(
    file: UploadFile = File(..., description="WAV / MP3 / FLAC / OGG，≤10 MiB、≤30 秒"),
    language: str = Form(default="auto", description="auto 或语种代码（zh/en/ja/...）"),
) -> AsrResponse:
    data = await file.read()
    return transcribe(data, filename=file.filename or "", language=language)


def create_app() -> FastAPI:
    app = FastAPI(title="搭把手 FunASR 语音识别服务", version="2.0.0")
    install_error_handlers(app)
    app.include_router(router)

    @app.get("/health", tags=["health"])
    def health() -> dict:
        cfg = AsrSettings.load()
        try:
            pool = _pool()
            ok, detail = pool.availability()
        except Exception as exc:  # noqa: BLE001
            ok, detail = False, str(exc)
        return {
            "status": "UP" if ok else "DOWN",
            "service": "asr_service",
            "engine": "funasr",
            "model": cfg.model_name,
            "detail": detail or "ready",
        }

    return app


app = create_app()