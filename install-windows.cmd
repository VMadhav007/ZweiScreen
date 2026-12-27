@echo off
setlocal
cd /d "%~dp0"
if /i "%~1"=="--remove" goto manage
if not exist ".venv\Scripts\python.exe" (
    py -3.12 -m venv .venv
    if errorlevel 1 goto failed
)
fc /b requirements-windows.txt ".venv\installed-windows.txt" >nul 2>&1
if errorlevel 1 (
    ".venv\Scripts\python.exe" -m pip install -r requirements-windows.txt
    if errorlevel 1 goto failed
    copy /y requirements-windows.txt ".venv\installed-windows.txt" >nul
)
:manage
".venv\Scripts\python.exe" startup.py %*
exit /b %errorlevel%
:failed
echo Check Python 3.12 x64 and network access.
exit /b 1
