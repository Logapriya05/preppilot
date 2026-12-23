#!/bin/sh
# Copies the online database, proves that the copy can be restored, and encrypts it. Needs Docker and gpg.
#   DATABASE_URL=... BACKUP_PASSWORD=... sh backup.sh <new folder>
# To open a copy again, see "Backups" in docs/free-hosting.md.
set -eu
: "${DATABASE_URL:?Set DATABASE_URL to the connection string of the database}"
: "${BACKUP_PASSWORD:?Set BACKUP_PASSWORD to the password for the copies}"
[ "${#BACKUP_PASSWORD}" -ge 12 ] || { echo "BACKUP_PASSWORD needs at least 12 characters." >&2; exit 1; }
umask 077
image=postgres:18-alpine
mkdir "$1"
file="$1/preppilot.dump"
trial="preppilot-restore-$$"
trap 'docker rm -f "$trial" >/dev/null 2>&1; rm -f "$file"' EXIT

# The tools need a direct connection, not the shared one that Neon offers first.
DATABASE_URL=$(printf %s "$DATABASE_URL" | sed 's/-pooler\././')
export DATABASE_URL
docker run --rm --network host -e DATABASE_URL "$image" \
  sh -c 'pg_dump "$DATABASE_URL" --format=custom' > "$file"

docker run -d --name "$trial" --network none -e POSTGRES_HOST_AUTH_METHOD=trust "$image" >/dev/null
for second in $(seq 60); do
  docker exec "$trial" pg_isready -q -h 127.0.0.1 -U postgres && break
  sleep 1
done
docker exec -i "$trial" sh -c 'pg_restore -U postgres -d postgres --no-owner --no-acl --exit-on-error' < "$file"
sql="SELECT (SELECT count(*) FROM questions) || ' questions, ' || (SELECT count(*) FROM users) || ' accounts, '
  || (SELECT count(*) FROM plans) || ' plans, ' || (SELECT count(*) FROM question_attempts) || ' results, version '
  || (SELECT max(version::int) FROM flyway_schema_history WHERE success)"
restored=$(docker exec "$trial" psql -U postgres -tAc "$sql")
case "$restored" in
  "0 questions"* | "") echo "The restored copy is empty." >&2; exit 1 ;;
esac

printf %s "$BACKUP_PASSWORD" | gpg --batch --yes --pinentry-mode loopback --passphrase-fd 0 \
  --symmetric --cipher-algo AES256 --output "$file.gpg" "$file"
echo "Copied and restored on trial: $restored"
