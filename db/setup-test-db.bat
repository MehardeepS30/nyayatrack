@echo off
REM Creates the TEST database used by "mvn test": a second Oracle container on port 1522.
REM It is separate from the demo database (judiciary-db on port 1521), so tests can change data freely.
REM Needs Docker Desktop running. Run from the project folder:  db\setup-test-db.bat
REM The tests reload Judiciary.sql into it themselves, so you only need to run this once.
cd /d "%~dp0"

docker start judiciary-test-db >nul 2>&1
if errorlevel 1 (
    echo Creating container judiciary-test-db...
    docker run -d --name judiciary-test-db -p 1522:1521 -e ORACLE_PASSWORD=oracle -e APP_USER=judiciary -e APP_USER_PASSWORD=judiciary gvenzl/oracle-free:23-slim-faststart
)

echo Waiting for the test database to be ready...
:wait
timeout /t 3 >nul
docker logs judiciary-test-db 2>&1 | findstr /C:"DATABASE IS READY TO USE" >nul
if errorlevel 1 goto wait

echo Done. Test database is on localhost:1522, service FREEPDB1. Now run:  mvn test
