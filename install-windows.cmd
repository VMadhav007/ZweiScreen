@echo off
setlocal
cd /d "%~dp0"
if /i "%~1"=="--remove" goto manage
call start-windows.cmd --setup-only
if errorlevel 1 exit /b 1
:manage
".venv\Scripts\python.exe" startup.py %*
if errorlevel 1 (
    pause
    exit /b 1
)
exit /b 0
