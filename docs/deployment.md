# Putting PrepPilot online

This is optional and costs money every month. To put PrepPilot online without paying, see [free hosting](free-hosting.md).

One server runs everything: Caddy for HTTPS, the web page, the app and PostgreSQL. This is the cheapest setup that is safe to use, and it suits the in-memory rate limits (decision 10). The files are in `deploy/`.

This setup was tried on a test machine with a self-made certificate, including a backup and a restore. It has not run on AWS yet.

## Before you start

1. **GitHub.** Put the code in a repository. Then open Actions, CI, "Run workflow" on `main`. When its checks pass, that run publishes both images to the GitHub container registry. Do the same before each update. For a private repository, the server must sign in once with `docker login ghcr.io` and a token that may only read packages.
2. **Server.** An EC2 instance with 2 GB of memory or more, such as `t3.small`, with Ubuntu, Docker and a disk of 20 GB. Turn on disk encryption. In its security group, open ports 80 and 443 to everyone. Use Session Manager instead of opening SSH.
3. **Address.** Give the server an Elastic IP and point a domain name to it.
4. **Email.** Verify the domain in Amazon SES, ask to leave its sandbox, and create SMTP credentials. Password reset needs it.

## First start

```
git clone <your repository> preppilot && cd preppilot/deploy
cp .env.example .env && chmod 600 .env     # then fill it in
docker compose up -d --wait
```

`DB_PASSWORD` belongs to the owner of the tables and `APP_DB_PASSWORD` to the account the app uses. The second account is created together with an empty database.

Open your address. Caddy gets the certificate on the first visit. To make yourself an admin, register and then run:

```
docker compose exec postgres psql -U preppilot -c "update users set role = 'ADMIN' where email = 'you@example.com'"
```

## New versions

```
./backup.sh
git pull && docker compose pull && docker compose up -d --wait
```

The page is away for about 20 seconds while the app restarts. To go back, set `VERSION` in `.env` to an earlier commit ID and start again. If the newer version had changed the database, restore the backup as well.

## Backups

Run `./backup.sh` every night with cron. It keeps 14 files, which contain personal data. A copy on the same server does not survive losing the server, so also copy the folder to a private, encrypted S3 bucket. `./restore.sh backups/<file>.dump` brings one back. Try a restore before you need one.

## Watching it

- `docker compose ps` shows whether each part is healthy, and `docker compose logs backend` shows the JSON logs. Search them for the correlation ID from an error message.
- Point an uptime service at your address.

## When one server is not enough

Move the database to Amazon RDS first, by changing `PREPPILOT_DB_URL`. Before running two copies of the app, move the rate limits to the database.
