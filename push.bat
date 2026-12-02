@echo off
cd /d "%~dp0"
echo ============================================
echo  Push to GitHub: zb1057708500-ops/yiluren
echo  A browser window will open for sign-in.
echo ============================================
echo.
git push -u origin main
echo.
if errorlevel 1 (
  echo [FAILED] Please check the message above.
) else (
  echo [OK] Code pushed. Open https://github.com/zb1057708500-ops/yiluren
)
pause