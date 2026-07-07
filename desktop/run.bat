@echo off
chcp 65001 >nul
title Aethel - 以太伙伴
echo ========================================
echo   Aethel - 以太伙伴（一键启动）
echo ========================================
echo.

rem ── 根目录 ──
cd /d "%~dp0.."
echo 项目目录: %cd%
echo.

rem ── 1. 构建前端 ──
echo [1/3] 构建前端...
cd frontend-vue
call npm run build
if %errorlevel% neq 0 (
  echo ❌ 前端构建失败，按任意键退出
  pause >nul
  exit /b
)
echo ✅ 前端构建完成
cd ..
echo.

rem ── 2. 启动后端 ──
echo [2/3] 启动后端（新窗口）...
cd backend
start "Aethel Backend" cmd /k mvn spring-boot:run
cd ..
echo.
echo 等待后端就绪（约 15 秒）...
timeout /t 15 /nobreak >nul
echo.

rem ── 3. 启动桌面应用 ──
echo [3/3] 启动桌面应用...
echo.
cd desktop
call npx.cmd electron .
if %errorlevel% neq 0 (
  echo.
  echo ❌ Electron 启动失败，可能未安装依赖
  echo 尝试: cd desktop ^&^& npm install
  pause
)
echo.
echo ✅ 桌面应用已关闭
pause
