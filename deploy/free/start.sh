#!/bin/sh
# Starts the app from DATABASE_URL as Neon shows it: postgresql://user:password@host/database?sslmode=require
set -eu
: "${DATABASE_URL:?Set DATABASE_URL to the connection string of the database}"
address="${DATABASE_URL#*://}"
login="${address%%@*}"
export PREPPILOT_DB_USER="${login%%:*}"
export PREPPILOT_DB_PASSWORD="${login#*:}"
# The migrations need a direct connection, not the shared one that Neon offers first.
export PREPPILOT_DB_URL="jdbc:postgresql://$(printf %s "${address#*@}" | sed 's/-pooler\././')"
export SPRING_PROFILES_ACTIVE=prod,free
export SERVER_PORT="${PORT:-8080}"
# The memory settings must stay the same as when the class file was made.
exec java -XX:+UseSerialGC -Xms200m -Xmx300m -XX:TieredStopAtLevel=1 ${CLASS_CACHE:--XX:AOTCache=classes.aot} -jar preppilot-backend.jar
