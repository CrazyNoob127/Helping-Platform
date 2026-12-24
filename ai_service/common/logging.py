"""统一日志：级别可配，不打印请求正文、不打印密钥/令牌。"""

from __future__ import annotations

import logging
import sys

_FORMAT = "%(asctime)s %(levelname)s [%(name)s] %(message)s"
_NOISY = {
    "httpx": logging.WARNING,
    "httpcore": logging.WARNING,
    "urllib3": logging.WARNING,
    "funasr": logging.WARNING,
    "modelscope": logging.WARNING,
}


def setup_logging(level: str = "INFO") -> None:
    logging.basicConfig(level=getattr(logging, level.upper(), logging.INFO), format=_FORMAT, stream=sys.stdout)
    for name, lvl in _NOISY.items():
        logging.getLogger(name).setLevel(lvl)