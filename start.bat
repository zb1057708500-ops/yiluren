@echo off
cd /d "%~dp0"
set PORT=8080

netstat -ano | findstr ":%PORT%" | findstr LISTENING >nul
if not errorlevel 1 (
  echo [INFO] Server already running.
  call :showurl
  start "" http://127.0.0.1:%PORT%
  ping -n 3 127.0.0.1 >nul
  exit /b 0
)

if not exist yiluren.jar (
  echo [ERROR] yiluren.jar not found.
  pause
  exit /b 1
)

echo ============================================
echo   Yiluren - Campus Lost and Found Platform
echo ============================================
call :showurl
echo   Close this window to stop the server.
echo ============================================
echo.
start "" http://127.0.0.1:%PORT%
java -jar yiluren.jar
pause
exit /b 0

:showurl
echo   Local : http://127.0.0.1:%PORT%
set LANIP=
for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /i "IPv4"') do if not defined LANIP set LANIP=%%a
set LANIP=%LANIP: =%
if defined LANIP echo   LAN   : http://%LANIP%:%PORT%  ^(same WiFi^)
exit /b 0