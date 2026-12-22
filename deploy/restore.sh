#!/bin/sh
# Replaces the live database with a backup: ./restore.sh backups/<file>.dump
set -eu
file=$(realpath "$1")
cd "$(dirname "$0")"
printf 'This replaces all current data with %s. Type yes to go on: ' "$file"
read -r answer
[ "$answer" = yes ] || exit 1
docker compose stop backend
docker compose exec -T postgres dropdb -U preppilot --force preppilot
docker compose exec -T postgres createdb -U preppilot preppilot
docker compose exec -T postgres pg_restore -U preppilot -d preppilot --exit-on-error < "$file"
docker compose up -d --wait
