@echo off
chcp 65001 >nul
echo ========================================
echo   Aethel - 以太伙伴 独立模式启动
echo ========================================
echo.
echo 数据库: H2 (自动 ~/.aethel/data)
echo 前端:   http://localhost:8080
echo.
echo 正在启动，请稍候...
echo.
java -jar backend\target\aethel-backend-0.1.0.jar --spring.profiles.active=h2
pause
