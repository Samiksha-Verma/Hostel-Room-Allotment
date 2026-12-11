#!/usr/bin/env bash
# Compiles the Java backend and starts it. Open http://localhost:8080
set -e
cd "$(dirname "$0")/backend"
mkdir -p out
javac --release 17 -d out -cp lib/sqlite-jdbc.jar src/hostel/*.java
java -cp "out:lib/sqlite-jdbc.jar" hostel.Main
