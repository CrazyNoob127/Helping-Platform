"""Ollama 对话接口的请求/响应模型。"""

from __future__ import annotations

from typing import Literal

from pydantic import BaseModel, ConfigDict, Field


class HistoryTurn(BaseModel):
    model_config = ConfigDict(extra="ignore")
    role: Literal["user", "assistant"]
    content: str = Field(default="", max_length=4000)


class ChatRequest(BaseModel):
    model_config = ConfigDict(extra="ignore")

    text: str = Field(default="", description="用户输入（未带语种后缀）")
    languageCode: str | None = Field(default=None, description="LID 语种代码，可空")
    languageName: str | None = Field(default=None, description="LID 语种展示名，可空")
    history: list[HistoryTurn] = Field(default_factory=list, description="历史问答（按时间正序）")


class ChatMeta(BaseModel):
    userContent: str
    languageCode: str = ""
    languageName: str = ""


class ChatDone(BaseModel):
    content: str
    languageCode: str = ""
    languageName: str = ""