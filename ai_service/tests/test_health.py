"""健康检查测试：LID/ASR/OLLAMA 状态汇总，缺失明确 DOWN。"""

from __future__ import annotations

import unittest
from unittest.mock import patch

from fastapi.testclient import TestClient

from common import health
from main import app


class HealthTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.client = TestClient(app)

    def test_health_shape(self):
        with patch.object(health, "_check_asr", return_value={"status": "UP", "detail": "ready"}), patch.object(
            health, "_check_ollama", return_value={"status": "UP", "detail": "ready"}
        ):
            resp = self.client.get("/health")
        self.assertEqual(resp.status_code, 200)
        body = resp.json()
        self.assertEqual(body["status"], "UP")
        self.assertEqual(set(body["checks"].keys()), {"lid", "asr", "ollama"})

    def test_degraded_when_asr_model_missing(self):
        with patch.object(health, "_check_asr", return_value={"status": "DOWN", "detail": "FunASR 模型文件缺失：model.pt"}), patch.object(
            health, "_check_ollama", return_value={"status": "UP", "detail": "ready"}
        ):
            body = self.client.get("/health").json()
        self.assertEqual(body["status"], "DEGRADED")
        self.assertEqual(body["checks"]["asr"]["status"], "DOWN")
        self.assertIn("model.pt", body["checks"]["asr"]["detail"])

    def test_degraded_when_ollama_down(self):
        with patch.object(health, "_check_asr", return_value={"status": "UP", "detail": "ready"}), patch.object(
            health, "_check_ollama", return_value={"status": "DOWN", "detail": "客服模型暂时不可用"}
        ):
            body = self.client.get("/health").json()
        self.assertEqual(body["status"], "DEGRADED")
        self.assertEqual(body["checks"]["ollama"]["status"], "DOWN")


if __name__ == "__main__":
    unittest.main()