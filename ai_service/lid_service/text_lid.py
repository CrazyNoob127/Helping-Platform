"""文本语种识别：字符集判定（脚本）+ 拉丁语种词表打分。纯标准库，毫秒级。

返回空 code 表示「未识别」，调用方应展示「未识别」并允许重试/手填，不做强行归类。
"""

from __future__ import annotations

import re
import unicodedata
from dataclasses import asdict, dataclass, field

from . import profiles

_WORD_RE = re.compile(r"[a-zà-öø-ÿąćęłńóśźżăâđêôơư]+", re.IGNORECASE)
_LETTER_RE = re.compile(r"[^\W\d_]", re.UNICODE)


@dataclass(frozen=True)
class TextLidResult:
    language_code: str = ""
    language_name: str = ""
    confidence: float = 0.0
    method: str = "none"  # script / cantonese / lexicon / mixed / none
    low_confidence: bool = True
    topk: tuple[tuple[str, float], ...] = field(default_factory=tuple)

    def raw(self) -> dict:
        data = asdict(self)
        data["topk"] = [{"languageCode": code, "score": round(score, 3)} for code, score in self.topk]
        return data


def _in_ranges(cp: int, ranges: tuple[tuple[int, int], ...]) -> bool:
    return any(lo <= cp <= hi for lo, hi in ranges)


def _script_hits(text: str) -> dict[str, int]:
    hits: dict[str, int] = {}
    for ch in text:
        cp = ord(ch)
        for lo, hi, lang in profiles.SCRIPT_RANGES:
            if lo <= cp <= hi:
                hits[lang] = hits.get(lang, 0) + 1
                break
    return hits


def _han_count(text: str) -> int:
    return sum(1 for ch in text if _in_ranges(ord(ch), profiles.HAN_RANGES))


def _latin_words(text: str) -> list[str]:
    normalized = unicodedata.normalize("NFC", text).lower()
    return _WORD_RE.findall(normalized)


def _score_latin(words: list[str], text: str) -> dict[str, float]:
    """词表打分：被多个语种共用的词权重按 1/语种数 衰减，独有词权重 1。"""
    lowered = unicodedata.normalize("NFC", text).lower()
    membership: dict[str, int] = {}
    for word in set(words):
        membership[word] = sum(1 for lexicon in profiles.LEXICON.values() if word in lexicon)

    scores: dict[str, float] = {}
    for lang in profiles.LATIN_LANGUAGES:
        lexicon = profiles.LEXICON[lang]
        hits = sum(1.0 / membership[word] for word in words if word in lexicon)
        boost = sum(1 for ch in profiles.DIACRITIC_HINTS.get(lang, ()) if ch in lowered)
        scores[lang] = hits + 0.35 * min(boost, 4)
    return scores


def _pick(scores: dict[str, float], threshold: float) -> tuple[str, float, tuple[tuple[str, float], ...]]:
    ranked = sorted(scores.items(), key=lambda kv: kv[1], reverse=True)
    topk = tuple(ranked[:3])
    top1_lang, top1 = ranked[0]
    top2 = ranked[1][1] if len(ranked) > 1 else 0.0
    if top1 <= 0:
        return "", 0.0, topk
    confidence = round((top1 - top2) / top1, 3)
    if confidence < threshold:
        return "", confidence, topk
    return top1_lang, confidence, topk


def _result(code: str, confidence: float, method: str, topk=()) -> TextLidResult:
    if not code:
        return TextLidResult(low_confidence=True, method=method, topk=topk)
    return TextLidResult(
        language_code=code,
        language_name=profiles.LANGUAGE_NAMES[code],
        confidence=round(confidence, 3),
        method=method,
        low_confidence=False,
        topk=topk,
    )


def detect(text: str, threshold: float = 0.55) -> TextLidResult:
    """识别一段文本的语种。空串返回「未识别」。"""
    cleaned = (text or "").strip()
    if not cleaned:
        return TextLidResult(method="none")

    # 1) 非拉丁脚本（假名/谚文/泰文/阿拉伯文/天城文）直接判定
    script_hits = _script_hits(cleaned)
    han = _han_count(cleaned)
    words = _latin_words(cleaned)

    if script_hits:
        lang = max(script_hits.items(), key=lambda kv: kv[1])[0]
        # 假名 + 汉字混合仍判日语；汉字数量远大于假名时也按日语处理（日文常用汉字多）
        return _result(lang, 0.97, "script")

    # 2) 汉字：先看粤语特征字，再看是否与拉丁混排
    if han:
        if any(marker in cleaned for marker in profiles.CANTONESE_MARKERS):
            return _result("yue", 0.9, "cantonese")
        if words:
            latin_weight = len("".join(words))
            if latin_weight > han * 2:
                scores = _score_latin(words, cleaned)
                lang, conf, topk = _pick(scores, threshold)
                if lang:
                    return _result(lang, round(0.75 + 0.2 * conf, 3), "mixed", topk)
        return _result("zh", 0.95, "mixed" if words else "script")

    # 3) 纯拉丁：词表 + 变音符号打分
    if not words:
        return TextLidResult(method="none")
    scores = _score_latin(words, cleaned)
    lang, conf, topk = _pick(scores, threshold)
    if not lang:
        return TextLidResult(confidence=conf, method="lexicon", low_confidence=True, topk=topk)
    # 拉丁字母里混入了无法判定的字符（如夹杂大量非拉丁符号）时置信度略降
    letters = len(_LETTER_RE.findall(cleaned))
    coverage = min(1.0, len("".join(words)) / letters) if letters else 0.0
    return _result(lang, round(conf * (0.85 + 0.15 * coverage), 3), "lexicon", topk)