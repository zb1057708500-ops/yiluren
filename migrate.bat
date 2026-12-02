@echo off
setlocal
cd /d "%~dp0"
set MYSQL_BIN=E:\soft1\mysql-8.0.24-winx64\bin
set DB=yiluren
set USER=root
if "%DBPASS%"=="" (set PASS=830683) else (set PASS=%DBPASS%)

echo [1/3] Exporting database...
if not exist backups mkdir backups
for /f %%i in ('powershell -NoProfile -Command "Get-Date -Format yyyyMMdd_HHmmss"') do set STAMP=%%i
set SQL=backups\%DB%_%STAMP%.sql
"%MYSQL_BIN%\mysqldump.exe" -u%USER% -p%PASS% --default-character-set=utf8mb4 --single-transaction --skip-add-locks --no-tablespaces %DB% > "%SQL%" 2>nul
if errorlevel 1 ( echo [ERROR] Export failed & pause & exit /b 1 )

echo [2/3] Collecting files...
if exist package rmdir /s /q package
mkdir package
copy /y yiluren.jar package\ >nul
copy /y start.bat package\ >nul
copy /y stop.bat package\ >nul
copy /y backup.bat package\ >nul
copy /y restore.bat package\ >nul
copy /y README-portable.txt package\README-portable.txt >nul 2>&1
copy /y "%SQL%" package\data.sql >nul

echo [3/3] Zipping...
powershell -NoProfile -Command "Compress-Archive -Path 'package\*' -DestinationPath 'yiluren-portable.zip' -Force"
if errorlevel 1 ( echo [ERROR] Zip failed & pause & exit /b 1 )
rmdir /s /q package

echo.
echo [OK] yiluren-portable.zip
dir /b yiluren-portable.zip
pause