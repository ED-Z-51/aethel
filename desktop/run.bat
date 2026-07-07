@echo on
chcp 65001 >nul
title Aethel - 以太伙伴
echo 按任意键开始启动流程...
pause >nul
echo ========================================
echo   Aethel - 以太伙伴（一键启动 - 调试模式）
echo ========================================

rem ── 根目录 ──
cd /d "%~dp0.."
echo 项目目录: %cd%
echo 按任意键继续构建前端...
pause >nul

rem ── 1. 构建前端 ──
echo [1/3] 构建前端...
cd frontend-vue
call npm run build
if %errorlevel% neq 0 (
  echo ❌ 前端构建失败！错误码: %errorlevel%
  pause
  exit /b
)
echo ✅ 前端构建完成
cd ..
echo 按任意键继续启动后端...
pause >nul

rem ── 2. 启动后端 ──
echo [2/3] 启动后端（后台窗口）...
cd backend
start "Aethel Backend" cmd /c mvn spring-boot:run
cd ..
echo 等待 15 秒让后端就绪...
timeout /t 15 /nobreak >nul
echo 按任意键启动桌面应用...
pause >nul

rem ── 3. 启动桌面应用 ──
echo [3/3] 启动桌面应用...
cd desktop
start /wait /b npx.cmd electron .
echo ✅ 桌面应用已关闭
pause
