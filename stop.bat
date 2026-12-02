@echo off
set PORT=8080
echo Stopping server on port %PORT% ...
for /f "tokens=5" %%a in ('netstat -ano ^| findstr ":%PORT%" ^| findstr LISTENING') do (
    taskkill /F /PID %%a >nul 2>&1
    echo Stopped PID %%a
)
timeout /t 1 >nul
netstat -ano | findstr ":%PORT%" | findstr LISTENING >nul
if errorlevel 1 (echo Port %PORT% is free now.) else (echo Port %PORT% is still in use.)
pause