@echo off
setlocal
cd /d "%~dp0"
if not exist "cache" mkdir "cache"
rem Drop dated pull logs once they are this many days old.
set "LOG_RETENTION_DAYS=30"
forfiles /P "cache" /M "pull-*.log" /D -%LOG_RETENTION_DAYS% /C "cmd /c del @path" >nul 2>&1
for /f %%I in ('powershell -NoProfile -Command "Get-Date -Format yyyy-MM-dd"') do set "LOGDATE=%%I"
if not defined LOGDATE set "LOGDATE=undated"
set "LOGFILE=cache\pull-%LOGDATE%.log"
echo ===== %DATE% %TIME% =====>> "%LOGFILE%"
if exist ".venv\Scripts\python.exe" (
    ".venv\Scripts\python.exe" -m collector pull >> "%LOGFILE%" 2>&1
) else (
    py -3.13 -m collector pull >> "%LOGFILE%" 2>&1
)
exit /b %ERRORLEVEL%
