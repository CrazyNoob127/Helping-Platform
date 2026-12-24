# 启动搭把手本地 AI 服务（LID + FunASR + Ollama 封装）—— 统一入口 127.0.0.1:8000
# 固定使用 conda 环境 SDXX，不依赖全局 Python。
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
$python = 'D:\Anaconda\envs\SDXX\python.exe'
if (-not (Test-Path $python)) { Write-Error "找不到 Python：$python"; exit 1 }

Set-Location -LiteralPath $root
$port = if ($env:AI_PORT) { $env:AI_PORT } else { '8000' }
Write-Host "[ai_service] python = $python"
Write-Host "[ai_service] http://127.0.0.1:$port  (Ctrl+C 停止)"
& $python -m uvicorn main:app --host 127.0.0.1 --port $port --workers 1