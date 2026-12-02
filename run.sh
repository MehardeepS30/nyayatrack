#!/usr/bin/env bash
# Compiles and starts the app (Maven downloads JavaFX + the Oracle driver the first time).
cd "$(dirname "$0")" && mvn -q javafx:run
