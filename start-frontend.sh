#!/usr/bin/env bash
set -euo pipefail

echo "============================================"
echo "  BaoQi AI Report - Start Frontend (5173)"
echo "============================================"

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR/report-frontend"

if [ ! -d "node_modules" ]; then
  echo "[1/2] Installing frontend dependencies..."
  if ! pnpm install; then
    echo "[ERROR] pnpm install failed."
    exit 1
  fi
fi

echo "[2/2] Starting Vite dev server..."
exec pnpm dev
