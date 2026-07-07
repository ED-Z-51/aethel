@echo off
chcp 65001 >nul
title Aethel Launcher

echo ========================================
echo   Aethel - Launcher
echo ========================================
echo.
echo Opening all services in Windows Terminal tabs...
echo.

cd /d "%~dp0.."

start "" wt ^
    -d "%cd%\frontend-vue" --title "Frontend" cmd /k npm run dev ^; ^
    new-tab -d "%cd%\backend" --title "Backend" cmd /k mvn spring-boot:run ^; ^
    new-tab -d "%cd%\desktop" --title "Desktop" cmd /k echo Waiting 15s for servers... ^& timeout /t 15 /nobreak ^>nul ^& npx.cmd electron .

echo All 3 tabs opened in Windows Terminal.
echo Close the terminal to stop everything.
echo.
pause
