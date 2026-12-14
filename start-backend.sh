#!/usr/bin/env bash
set -euo pipefail

echo "============================================"
echo "  BaoQi AI Report - Start Backend (8080)"
echo "============================================"

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR/report-backend"

export REPORT_DB_URL="jdbc:mysql://test-mysql.zhongbaozhiyun.com:3306/test-db-sync?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true"
export REPORT_DB_USER="all"
export REPORT_DB_PASSWORD="All#2025"

[ -x "./mvnw" ] || chmod +x "./mvnw"

echo "[1/2] Installing modules..."
if ! ./mvnw install -DskipTests -q; then
  echo "[ERROR] Build failed."
  exit 1
fi

echo "[2/2] Starting report-demo-app..."
exec ./mvnw spring-boot:run -pl report-demo-app
