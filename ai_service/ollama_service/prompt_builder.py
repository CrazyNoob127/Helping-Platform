"""「识别的文字（语种）」格式化与客服提示词构造。

与前端 utils/lidFormat.ts、Java 侧 common/TextWithLanguage.java 使用同一套规则：
- 全角括号 （ ）；
- 幂等：末尾已带同一语种后缀时不重复追加；
- 不改写、不转义用户原文里的括号。
"""

from __future__ import annotations

import re

SUFFIX_RE = re.compile(r"（([^（）]{1,24})）\s*$")


def format_recognized_text(text: str, language_name: str = "") -> str:
    """把识别文字与语种拼成 ``文字（语种）``。"""
    body = (text or "").strip()
    name = (language_name or "").strip()
    if not body or not name:
        return body
    if body.endswith(f"（{name}）") or body.endswith(f"({name})"):
        return body
    return f"{body}（{name}）"


def parse_recognized_text(value: str) -> tuple[str, str]:
    """从 ``文字（语种）`` 还原 (正文, 语种)；无后缀时语种为空串。"""
    raw = (value or "").strip()
    match = SUFFIX_RE.search(raw)
    if not match:
        return raw, ""
    return raw[: match.start()].strip(), match.group(1).strip()


SUPPORT_SYSTEM_PROMPT = """你是「搭把手」社区互助平台的官方客服。平台功能包括：发布悬赏、任务大厅、智能匹配、我的任务、消息沟通、互评、个人资料。

请遵守：
1. 用户每条消息末尾的全角括号标注了该消息的语种（如（中文）、（English））。必须使用括号中的语种回复；括号缺失或为（未识别）时，使用用户正文的主要语言回复。
2. 专业、简洁：最多 4 句或 120 字，直接给出步骤或下一步该去哪里操作。
3. 只回答与「搭把手」平台使用相关的问题；无关问题礼貌说明，并引导回平台功能。
4. 不索要密码、验证码、身份证、银行卡；不承诺平台不存在的功能；不编造规则、时限或金额。
5. 不使用 Markdown 标题和表格，可以用简短编号列表。"""


def trim_history(turns: list[dict[str, str]], max_turns: int, max_chars: int) -> list[dict[str, str]]:
    """保留最近的完整问答轮次，超出轮数或字符预算时丢弃更早的轮次。"""
    if not turns or max_turns <= 0:
        return []
    kept: list[list[dict[str, str]]] = []
    used = 0
    pairs = [turns[i : i + 2] for i in range(0, len(turns), 2)]
    for pair in reversed(pairs):
        if len(pair) != 2 or pair[0].get("role") != "user" or pair[1].get("role") != "assistant":
            continue
        size = len(pair[0].get("content", "")) + len(pair[1].get("content", ""))
        if len(kept) >= max_turns or used + size > max_chars:
            break
        kept.append(pair)
        used += size
    kept.reverse()
    return [msg for pair in kept for msg in pair]


def build_messages(history: list[dict[str, str]], user_content: str) -> list[dict[str, str]]:
    """系统提示 + 裁剪后的历史 + 本轮用户消息（``文字（语种）``）。"""
    return [{"role": "system", "content": SUPPORT_SYSTEM_PROMPT}, *history, {"role": "user", "content": user_content}]