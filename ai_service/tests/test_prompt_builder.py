"""提示词构造与「文字（语种）」格式化测试。"""

from __future__ import annotations

import unittest

from ollama_service.prompt_builder import (
    SUPPORT_SYSTEM_PROMPT,
    build_messages,
    format_recognized_text,
    parse_recognized_text,
    trim_history,
)


class FormatTests(unittest.TestCase):
    def test_chinese(self):
        self.assertEqual(format_recognized_text("明天能来修水管吗", "中文"), "明天能来修水管吗（中文）")

    def test_english(self):
        self.assertEqual(format_recognized_text("How do I reset my password?", "English"), "How do I reset my password?（English）")

    def test_keeps_existing_brackets(self):
        self.assertEqual(format_recognized_text("请问（急）能来吗", "中文"), "请问（急）能来吗（中文）")

    def test_idempotent(self):
        self.assertEqual(format_recognized_text("Already tagged（中文）", "中文"), "Already tagged（中文）")

    def test_no_language(self):
        self.assertEqual(format_recognized_text("你好", ""), "你好")

    def test_parse(self):
        self.assertEqual(parse_recognized_text("请问（急）能来吗（中文）"), ("请问（急）能来吗", "中文"))
        self.assertEqual(parse_recognized_text("你好"), ("你好", ""))


class HistoryTests(unittest.TestCase):
    def test_trim_by_turns(self):
        turns = []
        for i in range(10):
            turns.append({"role": "user", "content": f"q{i}（中文）"})
            turns.append({"role": "assistant", "content": f"a{i}"})
        kept = trim_history(turns, max_turns=3, max_chars=10000)
        self.assertEqual(len(kept), 6)
        self.assertEqual(kept[0]["content"], "q7（中文）")

    def test_trim_by_chars(self):
        turns = [
            {"role": "user", "content": "q1" * 50},
            {"role": "assistant", "content": "a1" * 50},
            {"role": "user", "content": "q2"},
            {"role": "assistant", "content": "a2"},
        ]
        kept = trim_history(turns, max_turns=6, max_chars=100)
        self.assertEqual(len(kept), 2)
        self.assertEqual(kept[0]["content"], "q2")

    def test_build_messages_order(self):
        msgs = build_messages([{"role": "user", "content": "hi（English）"}], "你好（中文）")
        self.assertEqual(msgs[0]["role"], "system")
        self.assertEqual(msgs[0]["content"], SUPPORT_SYSTEM_PROMPT)
        self.assertEqual(msgs[-1], {"role": "user", "content": "你好（中文）"})
        self.assertIn("语种", SUPPORT_SYSTEM_PROMPT)


if __name__ == "__main__":
    unittest.main()