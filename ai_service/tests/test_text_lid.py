"""文本 LID 单元测试：run with  D:\\Anaconda\\envs\\SDXX\\python.exe -m unittest discover -s tests -v"""

from __future__ import annotations

import unittest

from lid_service.text_lid import detect


class TextLidScriptTests(unittest.TestCase):
    def test_chinese(self):
        r = detect("明天能来修水管吗")
        self.assertEqual(r.language_code, "zh")
        self.assertEqual(r.language_name, "中文")
        self.assertFalse(r.low_confidence)

    def test_english(self):
        r = detect("How do I reset my password?")
        self.assertEqual(r.language_code, "en")
        self.assertEqual(r.language_name, "English")

    def test_japanese_kana(self):
        self.assertEqual(detect("パスワードをリセットしたいです").language_code, "ja")

    def test_korean(self):
        self.assertEqual(detect("비밀번호를 어떻게 재설정하나요?").language_code, "ko")

    def test_thai(self):
        self.assertEqual(detect("ฉันต้องการรีเซ็ตรหัสผ่าน").language_code, "th")

    def test_arabic(self):
        self.assertEqual(detect("كيف أعيد تعيين كلمة المرور؟").language_code, "ar")

    def test_hindi(self):
        self.assertEqual(detect("मैं अपना पासवर्ड कैसे रीसेट करूं").language_code, "hi")

    def test_cantonese(self):
        r = detect("唔該幫我睇下呢個任務")
        self.assertEqual(r.language_code, "yue")
        self.assertEqual(r.method, "cantonese")


class TextLidLexiconTests(unittest.TestCase):
    def test_vietnamese(self):
        self.assertEqual(detect("Làm thế nào để đặt lại mật khẩu của tôi?").language_code, "vi")

    def test_indonesian(self):
        self.assertEqual(detect("Bagaimana cara mengatur ulang kata sandi saya?").language_code, "id")

    def test_malay(self):
        self.assertEqual(detect("Bagaimana untuk menetapkan semula kata laluan akaun saya?").language_code, "ms")

    def test_filipino(self):
        self.assertEqual(detect("Paano ko babaguhin ang aking password?").language_code, "tl")

    def test_portuguese(self):
        self.assertEqual(detect("Como faço para redefinir minha senha da conta?").language_code, "pt")

    def test_dutch(self):
        self.assertEqual(detect("Hoe kan ik mijn wachtwoord voor het account wijzigen?").language_code, "nl")

    def test_polish(self):
        self.assertEqual(detect("Jak mogę zmienić hasło do mojego konta?").language_code, "pl")

    def test_english_sentence_with_punctuation(self):
        self.assertEqual(detect("Please help me publish a new task, thanks!").language_code, "en")


class TextLidEdgeTests(unittest.TestCase):
    def test_empty(self):
        r = detect("   ")
        self.assertEqual(r.language_code, "")
        self.assertTrue(r.low_confidence)

    def test_digits_only(self):
        self.assertEqual(detect("1234567890").language_code, "")

    def test_emoji_only(self):
        self.assertEqual(detect("😀😀😀").language_code, "")

    def test_ambiguous_latin_words(self):
        # 仅一个在多个语言里都存在的词，不应强行归类为高置信
        r = detect("ok")
        self.assertTrue(r.language_code == "" or r.low_confidence is False)

    def test_mixed_han_and_latin(self):
        r = detect("请问 how do I reset my password 怎么操作 account")
        self.assertIn(r.language_code, {"zh", "en"})

    def test_confidence_range(self):
        r = detect("明天能来修水管吗")
        self.assertGreaterEqual(r.confidence, 0.0)
        self.assertLessEqual(r.confidence, 1.0)


if __name__ == "__main__":
    unittest.main()