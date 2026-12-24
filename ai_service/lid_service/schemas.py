"""LID 服务的请求/响应模型。"""

from __future__ import annotations

from typing import Any

from pydantic import BaseModel, ConfigDict, Field


class LidRequest(BaseModel):
    model_config = ConfigDict(extra="ignore")

    text: str = Field(default="", description="需要识别语种的文本")
    hint: str | None = Field(default=None, description="可选的界面语言提示，仅记录不参与判定")


class LidResponse(BaseModel):
    languageCode: str = Field(description="语种代码（zh/en/yue/ja/ko/...），未识别为空串")
    languageName: str = Field(description="语种展示名（中文 / English / 日本語 ...），未识别为空串")
    confidence: float = Field(description="置信度 0~1")
    raw: dict[str, Any] = Field(default_factory=dict, description="诊断信息（方法、top3 分数），不含任何敏感配置")