@echo off
echo ============================================
echo   BaoQi AI Report - Start Backend (8080)
echo ============================================
cd /d "%~dp0report-backend"
set "REPORT_DB_URL=jdbc:mysql://test-mysql.zhongbaozhiyun.com:3306/test-db-sync?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true"
set "REPORT_DB_USER=all"
set "REPORT_DB_PASSWORD=All#2025"
echo [1/2] Installing modules...
call "%~dp0report-backend\mvnw.cmd" install -DskipTests -q
if errorlevel 1 (
    echo [ERROR] Build failed.
    pause
    exit /b 1
)
echo [2/2] Starting report-demo-app...
call "%~dp0report-backend\mvnw.cmd" spring-boot:run -pl report-demo-app
pause
