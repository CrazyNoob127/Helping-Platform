"""ASR 服务的响应模型。"""

from __future__ import annotations

from pydantic import BaseModel, Field


class AsrLanguage(BaseModel):
    languageCode: str = ""
    languageName: str = ""


class AsrResponse(BaseModel):
    text: str = Field(description="识别出的文字")
    duration: float = Field(description="音频时长（秒）")
    language: AsrLanguage | None = Field(default=None, description="对识别文本做语种识别的结果；无法识别为 null")
    engine: str = Field(default="funasr", description="固定为 funasr（本地唯一 ASR）")
    model: str = Field(default="", description="FunASR 模型显示名")
    latencyMs: float = Field(default=0.0, description="本次识别耗时（毫秒）")