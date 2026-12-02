@echo off
REM Starts Oracle Database Free in Docker and loads Judiciary.sql into it (Windows).
REM Needs Docker Desktop running. Run from the project folder:  db\setup-db.bat
cd /d "%~dp0"

docker start judiciary-db >nul 2>&1
if errorlevel 1 (
    echo Creating container judiciary-db - first time downloads about 1 GB...
    docker run -d --name judiciary-db -p 1521:1521 -e ORACLE_PASSWORD=oracle -e APP_USER=judiciary -e APP_USER_PASSWORD=judiciary gvenzl/oracle-free:23-slim-faststart
)

echo Waiting for the database to be ready...
:wait
timeout /t 3 >nul
docker logs judiciary-db 2>&1 | findstr /C:"DATABASE IS READY TO USE" >nul
if errorlevel 1 goto wait

echo Loading Judiciary.sql...
type Judiciary.sql | docker exec -i judiciary-db sqlplus -s judiciary/judiciary@//localhost/FREEPDB1 | findstr /C:"created" /C:"ORA-"

echo Done. Oracle is on localhost:1521, service FREEPDB1, user judiciary / judiciary.
