@echo off
rem Stop HelpingHand AI (8000), backend (8081) and frontend (5174)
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

"%PS%" -NoLogo -NoProfile -ExecutionPolicy Bypass -File "%PS1%" -Stop
set "RC=%ERRORLEVEL%"
if not "%RC%"=="0" (
    echo.
    echo [FAILED] exit code %RC% - see the messages above.
    if "%~1"=="" pause
    exit /b %RC%
)
if "%~1"=="" (
    echo.
    echo Press any key to close this window...
    pause >nul
)
endlocal & exit /b 0