@echo off
REM Compiles and starts the app (Maven downloads JavaFX + the Oracle driver the first time).
cd /d "%~dp0"
mvn -q javafx:run
