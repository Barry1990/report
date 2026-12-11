@echo off
echo ============================================
echo   BaoQi AI Report - Start Frontend (5173)
echo ============================================
cd /d "%~dp0report-frontend"
if not exist "node_modules" (
    echo [1/2] Installing frontend dependencies...
    call pnpm install
    if errorlevel 1 (
        echo [ERROR] pnpm install failed.
        pause
        exit /b 1
    )
)
echo [2/2] Starting Vite dev server...
call pnpm dev
pause
