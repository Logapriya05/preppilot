# Putting PrepPilot online for free

Render runs the app and Neon keeps the database. Neither asks for a card, and without a card on the account neither can charge you: when a free limit is reached, the site pauses until the next month. Limits were read on 22 December 2026 on [render.com/docs/free](https://render.com/docs/free) and [neon.com/pricing](https://neon.com/pricing).

## What to expect

- The site sleeps after 15 minutes without visitors. The next visitor waits a minute or more while Render shows its own waiting page. Afterwards pages take under a second and sign-in 3 to 4 seconds.
- Measured on 22 December 2026 with the free server's limits (0.1 CPU, 512 MB) on a test machine: 67 seconds to the first page, 280 MB of memory in use. Before the class file described in `deploy/free/Dockerfile` it took 299 seconds. On Render itself, most pages took one to two seconds on 23 December 2026, starting a plan 9 seconds and signing up 5 to 9.
- This suits you, friends and a demonstration. It does not suit many people at once.
- Password reset by email is off until an email service is set up, and AI help is off until a free key is set.

## Set it up

1. **Database.** Sign up at [neon.com](https://neon.com) with GitHub or email. Create a project named `preppilot`, in the region closest to Singapore. Open "Connect" and copy the connection string, which starts with `postgresql://`. It contains a password, so do not share it or put it in the code.
2. **App.** Sign up at [render.com](https://render.com) with the GitHub account that owns the code. Choose New, Blueprint, and select the `preppilot` repository. Render reads `render.yaml` and asks for `DATABASE_URL`. Paste the connection string there and apply.
3. **Wait** about 10 minutes for the first build. Render then shows the address, such as `https://preppilot.onrender.com`. Register there. Accounts from your computer are not copied.
4. **Admin.** In Neon, open the SQL Editor and run this with your own email, then sign in again:

   ```
   update users set role = 'ADMIN' where email = 'you@example.com';
   ```

If Render asks for a card at any step, stop. Do not enter one.

## Later

- **Updates.** Each push to `main` goes online after the checks pass. The address `/actuator/info` on the site shows the commit that is running. Each build uses some of Render's 500 free build minutes a month.
- **AI help (optional).** It gives hints and reads a goal from a sentence. Make a free key at [console.groq.com](https://console.groq.com/keys). In Render, open the `preppilot` service, choose Environment, add `PREPPILOT_AI_KEY` with the key as its value, and save. Render starts the app again. Everything else is already set. Never put the key in the code or a message. If Groq asks for a card, stop. Its free plan allows 100 requests a day for the whole site ([limits](https://console.groq.com/docs/rate-limits), read on 28 December 2026); after that the AI help pauses. In Groq's settings, switch on Zero Data Retention so that it keeps no goals, questions or code.
- **Password reset (optional).** Brevo sends 300 emails a day for free. In Render, under Environment, set `PREPPILOT_MAIL_HOST` to `smtp-relay.brevo.com`, and `PREPPILOT_MAIL_USER`, `PREPPILOT_MAIL_PASSWORD` and `PREPPILOT_MAIL_FROM` to the values from Brevo. The port is 2525, because Render's free plan blocks the usual ones.

## Backups

Neon's free plan can go back 6 hours and makes no other copies. The job `Backup` on GitHub makes one every night, restores it on trial and keeps it encrypted for 30 days. It starts working when you add two secrets. In the repository open Settings, Secrets and variables, Actions, and add:

- `DATABASE_URL`: the same connection string that Render has.
- `BACKUP_PASSWORD`: a new password of at least 12 characters. Keep it somewhere safe, because nobody can open the copies without it.

Then open Actions, Backup, Run workflow to test it at once. GitHub writes to you when a night's backup fails.

If the repository is public, anyone signed in to GitHub can download these encrypted copies, and only the password protects them. Use a long random one, or keep the repository private.

To go back to a copy:

1. In Actions, Backup, open the run of the day you want and download `preppilot-database`. Unpack it.
2. Open it with your backup password: `gpg -o preppilot.dump -d preppilot.dump.gpg`. The new file holds personal data, so delete it afterwards.
3. Create a new, empty project in Neon and copy its connection string.
4. Fill it: `pg_restore --no-owner --no-acl --exit-on-error -d "<new connection string>" preppilot.dump`. This needs PostgreSQL 18's tools.
5. In Render, replace `DATABASE_URL` with the new string, and in GitHub too. The app gives its own account its rights when it starts.
