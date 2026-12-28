# Known limits and what was left out

## Limits

- PrepPilot runs no code. Results are what the candidate reports.
- Scheduler weights, the mastery estimate and the revision intervals are judgement calls. No study or user data supports them.
- There are 65 original questions over 13 topics.
- The scheduler can miss a plan in a very tight calendar, because it does not search all possibilities.
- The target role, company and language do not change the plan. Every topic counts as equally relevant.
- If a pinned task's topic or question is taken out of the catalogue, the update asks the candidate to unpin it.
- Rate limits hold for one running copy of the app.
- Email addresses are not confirmed. Admins are set in the database.
- The AI help has never run against a real service, only against stand-ins.
- Password reset is off on the live site until an email service is set up, and there is no page to change a password while signed in.
- The container used on the live site is not built in CI. CI tests the Docker Compose version.
- See also the open points in [security](security.md).

## Left out of this version on purpose

The specification names these as enhancements for after the first release (2.2), so they are not counted as missing: company packs, mock interviews, calendar export and notifications, a revision policy tuned on real outcomes, an optimising solver, and more learning tracks.

It also rules some things out for the first release (2.3): microservices, event streaming, Kubernetes, running code, scraping question banks, and promises of interview success.

## Decided against

Paid hosting and a paid AI key, because the owner does not want to pay (decision 28).
