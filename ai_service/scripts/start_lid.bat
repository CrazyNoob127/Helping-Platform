@echo off
chcp 65001 >nul
setlocal
rem 可选：单独启动 LID 调试服务（默认 8101）；统一入口 8000 已包含 LID
set "PY=D:\Anaconda\envs\SDXX\python.exe"
if not exist "%PY%" ( echo [lid_service] Python not found: %PY% & exit /b 1 )
cd /d "%~dp0.."
if "%LID_PORT%"=="" set "LID_PORT=8101"
echo [lid_service] http://127.0.0.1:%LID_PORT%
"%PY%" -m uvicorn lid_service.app:app --host 127.0.0.1 --port %LID_PORT% --workers 1
endlocal