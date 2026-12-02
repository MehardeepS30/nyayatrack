#!/usr/bin/env bash
# Starts Oracle Database Free in Docker and loads Judiciary.sql into it.
# Needs Docker. Run from the project folder:  bash db/setup-db.sh
set -e
cd "$(dirname "$0")"

CONTAINER=judiciary-db
IMAGE=gvenzl/oracle-free:23-slim-faststart

if docker ps -a --format '{{.Names}}' | grep -qx "$CONTAINER"; then
    echo "Container $CONTAINER already exists, starting it..."
    docker start "$CONTAINER" > /dev/null
else
    echo "Creating container $CONTAINER (first time downloads about 1 GB)..."
    # APP_USER / APP_USER_PASSWORD make the image create the 'judiciary' schema for us
    docker run -d --name "$CONTAINER" -p 1521:1521 \
        -e ORACLE_PASSWORD=oracle \
        -e APP_USER=judiciary -e APP_USER_PASSWORD=judiciary \
        "$IMAGE" > /dev/null
fi

echo "Waiting for the database to be ready..."
until docker logs "$CONTAINER" 2>&1 | grep -q "DATABASE IS READY TO USE"; do
    sleep 3
done

echo "Loading Judiciary.sql (drops and recreates the 12 tables)..."
# the script is piped into SQL*Plus inside the container
docker exec -i "$CONTAINER" sqlplus -s judiciary/judiciary@//localhost/FREEPDB1 < Judiciary.sql \
    | grep -E "Table created|Function created|Procedure created|Trigger created|ORA-" | sort | uniq -c

echo "Done. Oracle is on localhost:1521, service FREEPDB1, user judiciary / judiciary."
