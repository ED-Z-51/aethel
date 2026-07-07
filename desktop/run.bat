@echo off
chcp 65001 >nul
title Aethel - 以太伙伴
echo ========================================
echo   Aethel - 以太伙伴（一键启动）
echo ========================================
echo.

rem 切换到项目根目录
cd /d "%~dp0.."

rem 1. 构建前端
echo [1/3] 构建前端...
cd frontend-vue
call npm run build >nul 2>&1
if %errorlevel% neq 0 (
  echo 前端构建失败！尝试查看详细错误:
  call npm run build
  pause
  exit /b %errorlevel%
)
echo 前端构建完成 ✅
cd ..

rem 2. 编译后端、启动后端
echo [2/3] 启动后端（新窗口）...
cd backend
start "Aethel Backend" cmd /c mvn spring-boot:run
cd ..

echo 等待后端就绪（约 15 秒）...
echo 提示：后端窗口可最小化，关闭后端窗口即可停止服务
timeout /t 15 /nobreak >nul

rem 3. 启动桌面应用
echo [3/3] 启动桌面应用...
echo.
echo ========================================
echo   正在打开桌面应用...
echo   如果后端未就绪，关闭窗口重试即可
echo ========================================
cd desktop
start /wait npx.cmd electron .

echo.
echo 桌面应用已关闭。
echo 如需关闭后端，关闭 Aethel Backend 命令行窗口即可。
pause
