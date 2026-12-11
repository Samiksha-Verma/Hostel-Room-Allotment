@echo off
REM Compiles the Java backend and starts it. Open http://localhost:8080
cd /d "%~dp0backend"
if not exist out mkdir out
javac --release 17 -d out -cp lib\sqlite-jdbc.jar src\hostel\*.java
if errorlevel 1 exit /b 1
java -cp "out;lib\sqlite-jdbc.jar" hostel.Main
