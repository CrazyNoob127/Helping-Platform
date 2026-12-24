"""环境自检：在 ai_service 目录下运行（scripts\\check_env.bat 会调用本文件）。"""

from __future__ import annotations

import importlib.util
import socket
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from common.config import get_settings  # noqa: E402
from asr_service.pool import REQUIRED_MODEL_FILES  # noqa: E402

OK = "OK  "
FAIL = "FAIL"


def main() -> int:
    s = get_settings()
    problems = 0

    print(f"[python] {sys.executable}  {sys.version.split()[0]}")
    if Path(sys.executable).resolve() != Path(r"D:\Anaconda\envs\SDXX\python.exe").resolve():
        print("  ! 当前解释器不是 D:\\Anaconda\\envs\\SDXX\\python.exe")

    print("\n[packages]")
    for name in ("fastapi", "uvicorn", "pydantic", "multipart", "requests", "numpy", "soundfile", "torch", "torchaudio", "transformers"):
        exists = importlib.util.find_spec(name) is not None
        print(f"  {OK if exists else FAIL} {name}")
        problems += 0 if exists else 1

    print("\n[models / source]")
    if s.lid_acoustic_enabled:
        ok = s.lid_checkpoint.is_file()
        print(f"  {OK if ok else FAIL} LID acoustic checkpoint: {s.lid_checkpoint}")
        problems += 0 if ok else 1
    else:
        print(f"  SKIP LID acoustic disabled (LID_ACOUSTIC_ENABLED=false)")
    src = s.funasr_source_dir
    ok = (src / "funasr" / "__init__.py").is_file()
    print(f"  {OK if ok else FAIL} FunASR source: {src}")
    problems += 0 if ok else 1
    for rel in REQUIRED_MODEL_FILES:
        p = s.funasr_model_dir / rel
        ok = p.is_file()
        print(f"  {OK if ok else FAIL} model file: {rel}")
        problems += 0 if ok else 1

    print("\n[ollama]")
    try:
        from ollama_service.client import OllamaClient

        ok, detail = OllamaClient(s).health()
        print(f"  {OK if ok else FAIL} {s.ollama_base_url}  model={s.ollama_model}  ({detail})")
        problems += 0 if ok else 1
    except Exception as exc:  # noqa: BLE001
        print(f"  {FAIL} ollama: {exc}")
        problems += 1

    print("\n[ports]")
    for name, port in (("ai_service", s.port), ("lid(optional)", 8101), ("asr(optional)", 8102), ("ollama", 11434)):
        with socket.socket() as sock:
            sock.settimeout(0.3)
            busy = sock.connect_ex(("127.0.0.1", port)) == 0
        print(f"  {'IN USE' if busy else 'free  '} {name}: {port}")

    print(f"\n结果：{'全部通过' if problems == 0 else f'{problems} 项需要处理'}")
    return 0 if problems == 0 else 1


if __name__ == "__main__":
    raise SystemExit(main())