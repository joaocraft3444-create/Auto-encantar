@echo off
cd /d "%~dp0"
call gradlew.bat build
echo.
echo Se apareceu BUILD SUCCESSFUL, o .jar esta em build\libs
pause
