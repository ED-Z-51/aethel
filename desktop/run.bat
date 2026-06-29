@echo off
chcp 65001 >nul
echo ========================================
echo   Aethel - 以太伙伴 桌面应用
echo ========================================
echo.
echo 正在启动，请稍候...
echo 首次启动会等待后端就绪，约 10-15 秒
echo.
cd /d "%~dp0desktop"
start /wait /b npx.cmd electron .
pause
