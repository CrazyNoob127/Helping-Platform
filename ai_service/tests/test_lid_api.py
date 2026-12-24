"""LID / health 接口测试（TestClient）。"""

from __future__ import annotations

import unittest

from fastapi.testclient import TestClient

from main import app


class LidApiTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_lid_ok(self):
        resp = self.client.post("/api/lid", json={"text": "明天能来修水管吗"})
        self.assertEqual(resp.status_code, 200)
        data = resp.json()
        self.assertEqual(data["languageCode"], "zh")
        self.assertEqual(data["languageName"], "中文")
        self.assertGreater(data["confidence"], 0.5)
        self.assertIn("raw", data)
        self.assertIn("method", data["raw"])

    def test_lid_empty(self):
        resp = self.client.post("/api/lid", json={"text": "   "})
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "LID_EMPTY_TEXT")

    def test_lid_missing_field(self):
        resp = self.client.post("/api/lid", json={})
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "LID_EMPTY_TEXT")

    def test_lid_too_long(self):
        resp = self.client.post("/api/lid", json={"text": "中" * 1001})
        self.assertEqual(resp.status_code, 400)
        self.assertEqual(resp.json()["code"], "LID_TEXT_TOO_LONG")

    def test_lid_unrecognized_returns_200(self):
        resp = self.client.post("/api/lid", json={"text": "123456"})
        self.assertEqual(resp.status_code, 200)
        data = resp.json()
        self.assertEqual(data["languageCode"], "")
        self.assertEqual(data["languageName"], "")

    def test_not_found_uses_error_shape(self):
        resp = self.client.get("/api/not-exists")
        self.assertEqual(resp.status_code, 404)
        self.assertEqual(resp.json()["code"], "NOT_FOUND")


if __name__ == "__main__":
    unittest.main()