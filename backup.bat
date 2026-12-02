@echo off
setlocal
cd /d "%~dp0"
set MYSQL_BIN=E:\soft1\mysql-8.0.24-winx64\bin
set DB=yiluren
set USER=root
if "%DBPASS%"=="" (set PASS=830683) else (set PASS=%DBPASS%)

if not exist backups mkdir backups
for /f %%i in ('powershell -NoProfile -Command "Get-Date -Format yyyyMMdd_HHmmss"') do set STAMP=%%i
set OUT=backups\%DB%_%STAMP%.sql

"%MYSQL_BIN%\mysqldump.exe" -u%USER% -p%PASS% --default-character-set=utf8mb4 --single-transaction --skip-add-locks --no-tablespaces %DB% > "%OUT%" 2>backups\last_error.txt
if errorlevel 1 (
  echo [ERROR] Backup failed, see backups\last_error.txt
  type backups\last_error.txt
  pause
  exit /b 1
)
echo [OK] %OUT%
echo.
echo Files in backups:
dir /b backups\*.sql
pause