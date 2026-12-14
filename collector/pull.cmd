@echo off
setlocal
cd /d "%~dp0"
if not exist "cache" mkdir "cache"
rem py -3 on this PC is 3.15 and does not have the collector dependencies.
rem One log file per day so a missed Monday run is still easy to find.
for /f %%I in ('powershell -NoProfile -Command "Get-Date -Format yyyy-MM-dd"') do set "LOGDATE=%%I"
if not defined LOGDATE set "LOGDATE=undated"
set "LOGFILE=cache\pull-%LOGDATE%.log"
echo ===== %DATE% %TIME% =====>> "%LOGFILE%"
py -3.13 -m collector pull >> "%LOGFILE%" 2>&1
exit /b %ERRORLEVEL%
