@echo off
rem ============================================================
rem  HelpingHand launcher (double-click me)
rem  AI       : 8000  (local FastAPI: FunASR + LID + Ollama)
rem  Backend  : 8081  (old 8080 is taken by another project)
rem  Frontend : 5174  (old 5173 is taken by another Vite)
rem  Arguments are forwarded to start.ps1, e.g.:
rem      start.bat -NoBrowser
rem      start.bat -Mode jar
rem      start.bat -NoAI
rem      start.bat -Rebuild
rem      start.bat -Restart
rem      start.bat -Stop
rem      start.bat -Status
rem ============================================================
setlocal
set "PS1=%~dp0start.ps1"
if not exist "%PS1%" (
    echo [ERROR] start.ps1 not found next to this file.
    pause
    exit /b 1
)

set "PS="
if exist "%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe" set "PS=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
if defined PS goto run
for %%I in (pwsh.exe) do if not "%%~$PATH:I"=="" set "PS=%%~$PATH:I"
:run
if not defined PS (
    echo [ERROR] PowerShell not found. Please run start.ps1 manually.
    pause
    exit /b 1
)

"%PS%" -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%PS1%" %*
set "RC=%ERRORLEVEL%"
if not "%RC%"=="0" (
    echo.
    echo [FAILED] exit code %RC% - see the messages above / logs\ folder.
    pause
    exit /b %RC%
)
rem Only when launched by double-click (no arguments) keep the window open,
rem so the printed URLs stay readable. Services keep running in background.
if "%~1"=="" (
    echo.
    echo [OK] Services are running in background. Press any key to close this window...
    pause >nul
)
endlocal & exit /b 0
