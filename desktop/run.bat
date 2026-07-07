@echo off
title Aethel Launcher

echo ========================================
echo   Aethel - Launcher
echo ========================================
echo.

pushd "%~dp0.."

echo [1/3] Building frontend...
cd frontend-vue
call npm run build
if errorlevel 1 (
    echo Build failed - check npm output above
    pause
    exit /b
)
echo Frontend build OK

echo Copying frontend to backend static...
xcopy /E /Y dist\* ..\backend\src\main\resources\static\ >nul
cd ..

echo [2/3] Starting backend...
cd backend
start "Aethel-Backend" cmd /c mvn spring-boot:run
cd ..
echo Waiting for backend...
timeout /t 15 /nobreak >nul

echo [3/3] Starting desktop app...
cd desktop
start /wait /b npx.cmd electron .

echo Desktop app closed
pause
popd
