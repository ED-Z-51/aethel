@echo off
chcp 65001 >nul
title Aethel Launcher

echo ========================================
echo   Aethel - Launcher (dev mode)
echo ========================================
echo.
echo Starting frontend and backend dev servers...
echo Close their windows to stop them.
echo.

cd /d "%~dp0.."

echo [1/2] Starting frontend (Vite :3000)...
start "Aethel-Frontend" cmd /c cd /d "%cd%\frontend-vue" ^& npm run dev

echo [2/2] Starting backend (SpringBoot :8080)...
start "Aethel-Backend" cmd /c cd /d "%cd%\backend" ^& mvn spring-boot:run

echo Waiting 15s for servers to start...
timeout /t 15 /nobreak >nul

echo Starting desktop app...
cd desktop
start /wait /b npx.cmd electron .

echo Done.
pause
