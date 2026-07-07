@echo off
chcp 65001 >nul
title Aethel Launcher

echo ========================================
echo   Aethel - Launcher
echo ========================================
echo.
echo Opening frontend and backend in Windows Terminal tabs...
echo.

cd /d "%~dp0.."

start "" wt -d "%cd%\frontend-vue" cmd /k npm run dev ^; new-tab -d "%cd%\backend" cmd /k mvn spring-boot:run

echo Waiting 15s for servers to start...
timeout /t 15 /nobreak >nul

echo Starting desktop app...
cd desktop
start /wait /b npx.cmd electron .

echo Done.
pause
