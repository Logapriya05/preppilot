#!/bin/sh
# Starts the app from DATABASE_URL as Neon shows it: postgresql://user:password@host/database?sslmode=require
set -eu
: "${DATABASE_URL:?Set DATABASE_URL to the connection string of the database}"
address="${DATABASE_URL#*://}"
login="${address%%@*}"
# The owner in that address only runs the migrations. The app gets an account that cannot change tables (AppAccount). Its
# password is worked out from the owner's, so nobody has to store a second one.
export SPRING_FLYWAY_USER="${login%%:*}"
export SPRING_FLYWAY_PASSWORD="${login#*:}"
export PREPPILOT_APP_ACCOUNT=true
export PREPPILOT_DB_USER=preppilot_app
PREPPILOT_DB_PASSWORD="Pp-$(printf 'preppilot_app:%s' "${login#*:}" | sha256sum | cut -c1-48)"
export PREPPILOT_DB_PASSWORD
# The migrations need a direct connection, not the shared one that Neon offers first.
export PREPPILOT_DB_URL="jdbc:postgresql://$(printf %s "${address#*@}" | sed 's/-pooler\././')"
export SPRING_PROFILES_ACTIVE=prod,free
export SERVER_PORT="${PORT:-8080}"
# The memory settings must stay the same as when the class file was made.
exec java -XX:+UseSerialGC -Xms200m -Xmx300m -XX:TieredStopAtLevel=1 ${CLASS_CACHE:--XX:AOTCache=classes.aot} -jar preppilot-backend.jar
