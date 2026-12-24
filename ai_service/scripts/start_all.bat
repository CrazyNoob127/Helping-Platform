@echo off
chcp 65001 >nul
setlocal
set "PY=D:\Anaconda\envs\SDXX\python.exe"
if not exist "%PY%" ( echo [ai_service] Python not found: %PY% & exit /b 1 )
cd /d "%~dp0.."
if "%AI_PORT%"=="" set "AI_PORT=8000"
echo [ai_service] python = %PY%
echo [ai_service] http://127.0.0.1:%AI_PORT%  (Ctrl+C to stop)
"%PY%" -m uvicorn main:app --host 127.0.0.1 --port %AI_PORT% --workers 1
endlocal