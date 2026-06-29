@echo off
chcp 65001 >nul
echo ========================================
echo   Aethel - 以太伙伴 快速启动（MySQL模式）
echo ========================================
echo.
echo 数据库: MySQL (需本地运行)
echo 前端:   http://localhost:8080
echo.
echo 正在启动，请稍候...
echo.
java -jar backend\target\aethel-backend-0.1.0.jar
pause
