@echo off
setlocal
cd /d "%~dp0"
set MYSQL_BIN=E:\soft1\mysql-8.0.24-winx64\bin
set USER=root
if "%DBPASS%"=="" (set PASS=830683) else (set PASS=%DBPASS%)

if "%~1"=="" (
  echo Usage: restore.bat backups\yiluren_20261202_153000.sql [target_db]
  echo Example: restore.bat backups\yiluren_20261202_153000.sql
  pause
  exit /b 1
)
set FILE=%~1
set DB=%~2
if "%DB%"=="" set DB=yiluren

if not exist "%FILE%" (
  echo [ERROR] File not found: %FILE%
  pause
  exit /b 1
)

echo Target database: %DB%
echo Source file: %FILE%
echo.
echo WARNING: existing data in [%DB%] will be overwritten.
choice /c YN /m "Continue"
if errorlevel 2 exit /b 0

"%MYSQL_BIN%\mysql.exe" -u%USER% -p%PASS% -e "DROP DATABASE IF EXISTS %DB%; CREATE DATABASE %DB% DEFAULT CHARACTER SET utf8mb4;" 2>nul
if errorlevel 1 (
  echo [ERROR] Cannot create database %DB%
  pause
  exit /b 1
)
"%MYSQL_BIN%\mysql.exe" -u%USER% -p%PASS% --default-character-set=utf8mb4 %DB% < "%FILE%" 2>backups\last_error.txt
if errorlevel 1 (
  echo [ERROR] Restore failed, see backups\last_error.txt
  type backups\last_error.txt
  pause
  exit /b 1
)
echo.
echo [OK] Restored into %DB%
pause