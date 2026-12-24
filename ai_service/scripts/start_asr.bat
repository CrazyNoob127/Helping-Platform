@echo off
chcp 65001 >nul
setlocal
rem 可选：单独启动 FunASR 调试服务（默认 8102）；统一入口 8000 已包含 ASR
set "PY=D:\Anaconda\envs\SDXX\python.exe"
if not exist "%PY%" ( echo [asr_service] Python not found: %PY% & exit /b 1 )
cd /d "%~dp0.."
if "%ASR_PORT%"=="" set "ASR_PORT=8102"
echo [asr_service] http://127.0.0.1:%ASR_PORT%
"%PY%" -m uvicorn asr_service.app:app --host 127.0.0.1 --port %ASR_PORT% --workers 1
endlocal