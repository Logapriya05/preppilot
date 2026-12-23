# Security and privacy

What protects the app today, where to find it, and what is still open.

| Risk | Protection |
| --- | --- |
| Stolen passwords | BCrypt at strength 12. Sign-in, registration and reset are rate limited (`Limit.java`) |
| Stolen sessions | `HttpOnly`, `Secure`, `SameSite=Lax` cookie, a new ID at sign-in, server-side sign-out |
| Forged requests | CSRF token on every write. No CORS headers, so other sites cannot read answers |
| Reading someone else's data | Services take the signed-in account's ID and answer 404 for anything else. Tested for plans, updates, attempts, revision and tests |
| SQL injection | Spring Data queries with parameters only |
| Script injection | React escapes all text, AI answers included. A content security policy blocks foreign scripts |
| Prompt injection | User text is data, never instructions. The AI has no tools (decision 21) |
| Too much load or cost | Rate limits on planning and AI, a daily AI budget, 1 MB request bodies |
| Leaked internals | Errors carry a code and a correlation ID. Health details, metrics and the API browser are not public in `prod` |
| Unnoticed changes | Account, plan, topic and question changes are recorded with account ID and time, for admins at `/admin/history`. Rows are only ever added |
| A flaw in the app that reaches the database | In `deploy/` the app's account cannot change or drop tables |
| Known flaws in packages | CI fails when `npm audit` or the OSV scanner finds one, or when SpotBugs sees a likely bug |
| Secrets | Only in environment variables. The database password in `docker-compose.yml` is for local use |

## Personal data

The app stores the name, email, goal, hours, results and notes of a candidate. Deleting the account removes all of it at once. Only AI cost records and the change history stay, without a link to the account. The history holds IDs, never names, emails or texts. Logs hold correlation IDs and error causes, not passwords, notes or prompts. With a key set, questions, code and hints go to Anthropic when a candidate asks for AI help.

## Open points

- Rate limits are counted in memory, so they hold for one running copy (decision 10).
- Emails are not confirmed, so registration reveals whether an email is taken (decision 5).
- Admins are set in the database. There is no second factor, and sign-ins are not part of the change history.
- On 22 December 2026 `npm audit` and the OSV scanner (155 Java packages) found no known vulnerabilities. The base images of the containers are not scanned.
- GitHub's free plan cannot protect the `main` branch of a private repository. Images are published only from `main` and only by hand.
- With free hosting, the app's database account owns the tables, the database accepts any address that has the password, and it can go back only 6 hours.
- No outside security test has been done.
