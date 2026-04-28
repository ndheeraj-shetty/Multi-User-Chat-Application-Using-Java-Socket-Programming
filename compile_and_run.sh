#!/bin/bash
# ═══════════════════════════════════════════════════════════
# NexusChat — Compile and Run Script (macOS / Linux)
# ═══════════════════════════════════════════════════════════

set -e

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
cd "$SCRIPT_DIR"

LIB_DIR="lib"
SRC_DIR="src"
OUT_DIR="out"
CP="${LIB_DIR}/Java-WebSocket-1.5.6.jar:${LIB_DIR}/h2-2.2.224.jar:${LIB_DIR}/json-20240303.jar:${LIB_DIR}/slf4j-api-2.0.12.jar:${LIB_DIR}/slf4j-simple-2.0.12.jar"

echo "╔══════════════════════════════════════╗"
echo "║     NexusChat — Build & Run          ║"
echo "╚══════════════════════════════════════╝"
echo ""

# Check Java
if ! command -v java &> /dev/null; then
    echo "❌ Java not found. Please install Java 17+."
    exit 1
fi

echo "☕ Java version:"
java --version 2>&1 | head -1
echo ""

# Compile
echo "🔨 Compiling..."
mkdir -p "$OUT_DIR"
javac -d "$OUT_DIR" -cp "$CP" ${SRC_DIR}/chat/*.java
echo "✅ Compilation successful!"
echo ""

# Run
echo "🚀 Starting NexusChat Server..."
echo "   TCP port: 12345 | WebSocket port: 8080"
echo "   Open frontend/index.html in your browser"
echo "   Press Ctrl+C to stop"
echo ""

java -cp "${OUT_DIR}:${CP}" chat.ChatServer "$@"
