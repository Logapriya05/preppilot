#!/bin/sh
# Runs the app once against a throwaway database and stores the classes it loads.
set -eu
service postgresql start
su postgres -c "psql -qc \"create user app password 'app' createrole\" -c 'create database app owner app'"
cd /app
export DATABASE_URL="postgresql://app:app@localhost:$(pg_lsclusters -h | awk '{print $3}')/app"
export PREPPILOT_PUBLIC_URL=http://localhost PORT=18080
CLASS_CACHE="-XX:AOTMode=record -XX:AOTConfiguration=classes.conf" sh start.sh >/tmp/log 2>&1 &
app=$!
for second in $(seq 180); do
  curl -sf localhost:18080/actuator/health/liveness >/dev/null && break
  kill -0 "$app" 2>/dev/null || break
  sleep 1
done
curl -sf localhost:18080/ >/dev/null || { grep -v Skipping /tmp/log | tail -n 50; exit 1; }
api=localhost:18080/api/v1
curl -sf -c /tmp/cookies "$api/auth/csrf"
curl -s -b /tmp/cookies -H "X-XSRF-TOKEN: $(awk '/XSRF/ {print $7}' /tmp/cookies)" -H 'Content-Type: application/json' \
  -d '{"email":"nobody@example.com","password":"not-a-real-one"}' "$api/auth/login"
kill "$app"
wait "$app" || true
CLASS_CACHE="-XX:AOTMode=create -XX:AOTConfiguration=classes.conf -XX:AOTCache=classes.aot" sh start.sh >>/tmp/log 2>&1
test -s classes.aot || { grep -v Skipping /tmp/log | tail -n 50; exit 1; }
