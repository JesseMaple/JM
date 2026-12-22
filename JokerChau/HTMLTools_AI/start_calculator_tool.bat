@echo off
setlocal
cd /d "%~dp0"

where py >nul 2>nul
if not errorlevel 1 (
    py -3 "%~dp0calculator_server.py" --open
    goto :eof
)

where python >nul 2>nul
if not errorlevel 1 (
    python "%~dp0calculator_server.py" --open
    goto :eof
)

echo Python 3 was not found. Please install Python 3 first.
pause
