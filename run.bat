@echo off
rem Starts the game: packs the sprite atlas if needed, compiles, and runs the desktop version.
rem Double-click it, or run "run.bat" from a terminal.

rem Run from the folder this file is in, wherever it was started from.
cd /d "%~dp0"

call gradlew.bat lwjgl3:run
if errorlevel 1 (
    echo.
    echo The game did not start or exited with an error. See the messages above.
    pause
)
