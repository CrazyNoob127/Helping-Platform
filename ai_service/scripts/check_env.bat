@echo off
chcp 65001 >nul
setlocal
rem 环境自检：Python 环境 / 依赖 / 模型文件 / Ollama / 端口
set "PY=D:\Anaconda\envs\SDXX\python.exe"
if not exist "%PY%" ( echo [check_env] Python not found: %PY% & exit /b 1 )
cd /d "%~dp0.."
"%PY%" scripts\check_env.py
endlocal