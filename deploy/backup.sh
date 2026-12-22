#!/bin/sh
# Saves the live database to deploy/backups and keeps the newest 14 files. Run it daily with cron.
set -eu
umask 077
cd "$(dirname "$0")"
mkdir -p backups
file="backups/preppilot-$(date -u +%Y%m%d-%H%M%S).dump"
docker compose exec -T postgres pg_dump -U preppilot -Fc preppilot > "$file.part"
mv "$file.part" "$file"
ls -1t backups/*.dump | tail -n +15 | xargs -r rm --
echo "Saved $file"
