@echo off
REM ═══════════════════════════════════════════════════════════
REM NexusChat — Compile and Run Script (Windows)
REM ═══════════════════════════════════════════════════════════

cd /d "%~dp0"

set LIB_DIR=lib
set SRC_DIR=src
set OUT_DIR=out
set CP=%LIB_DIR%\Java-WebSocket-1.5.6.jar;%LIB_DIR%\h2-2.2.224.jar;%LIB_DIR%\json-20240303.jar;%LIB_DIR%\slf4j-api-2.0.12.jar;%LIB_DIR%\slf4j-simple-2.0.12.jar

echo ══════════════════════════════════════
echo      NexusChat — Build ^& Run
echo ══════════════════════════════════════
echo.

REM Check Java
where java >nul 2>nul
if %ERRORLEVEL% neq 0 (
    echo ERROR: Java not found. Please install Java 17+.
    pause
    exit /b 1
)

echo Java version:
java --version 2>&1
echo.

REM Compile
echo Compiling...
if not exist "%OUT_DIR%" mkdir "%OUT_DIR%"
javac -d %OUT_DIR% -cp %CP% %SRC_DIR%\chat\*.java
if %ERRORLEVEL% neq 0 (
    echo ERROR: Compilation failed.
    pause
    exit /b 1
)
echo Compilation successful!
echo.

REM Run
echo Starting NexusChat Server...
echo    TCP port: 12345 ^| WebSocket port: 8080
echo    Open frontend\index.html in your browser
echo    Press Ctrl+C to stop
echo.

java -cp %OUT_DIR%;%CP% chat.ChatServer %*
pause
