# Decisions

Each entry gives the choice, the reason and the cost. Decisions for later phases are added when their phase starts.

## 1. One modular application, not microservices

Accounts, plans and attempts change together in one transaction, and there is no scaling need that would justify splitting them. The cost is that module boundaries depend on discipline in review.

## 2. Cookie sessions stored in PostgreSQL, not JWT

The only client is our own page on the same origin. A server-side session can be ended at once, survives a restart, and keeps the credential in an `HttpOnly` cookie that page scripts cannot read. A JWT would stay valid until it expires unless we also kept a revocation list.

Cookies need CSRF protection, so writes must echo the `XSRF-TOKEN` cookie in a header. Each request also reads the session table. Because sessions replace tokens, there is no `/auth/refresh` endpoint, although the specification lists one as representative.

A session ends after 14 days without use. A password reset ends every session of that account. A role change or a disabled account takes effect at the next sign-in, until an admin screen exists that also ends the sessions.

## 3. UUID identifiers

IDs appear in URLs, and random UUIDs do not reveal how many users or plans exist. They take more space than numbers. Ownership is still checked on every request, because an unguessable ID is not a permission.

## 4. BCrypt at strength 12, passwords of 10 to 72 bytes

BCrypt ignores everything after 72 bytes, so longer passwords are refused instead of silently cut.

## 5. Registration says when an email is taken

The specification requires that password reset never reveals whether an email exists, and sign-in gives one answer for every failure. Registration does reveal it, because hiding it needs email confirmation, which needs a mail provider. Rate limits reduce the exposure.

## 6. Times are UTC instants from one clock

Code asks an injected `Clock`, so tests can fix the time. Calendar dates will be computed in the user's own time zone.

## 7. Spring Boot 4 instead of 3

The specification asks for Spring Boot 3 and for a supported release, but free support for 3.5, the last 3.x line, ended in June 2026. The owner chose Spring Boot 4 on 22 December 2026, so this replaces the "Spring Boot 3.x" requirement in section 3. Java stays at 21. The version is pinned in `backend/pom.xml`.

Two effects matter for later work. JSON uses Jackson 3 (`tools.jackson`), and Spring AI must be a release line that supports Spring Boot 4. Integration tests start a real server port, because in the mock environment Spring Boot 4 ignores our session cookie settings.

## 8. No Redis

Nothing yet is read often enough to need a cache.

## 9. Password reset links

A link holds a random 256-bit token. Only its SHA-256 hash is stored. It works once, for 30 minutes, and a newer link replaces it. The token follows a `#` in the address, so it never reaches a server log. The request always gets the same answer, and the lookup and mail run after the response, so timing gives nothing away.

## 10. Rate limits are counted in memory

This is enough while one copy of the backend runs. A restart clears the counts, and a second copy would double them; move them to PostgreSQL before running two. The limits are in `Limit.java`. They trust the client address given by the proxy, so the proxy must overwrite `X-Forwarded-For`, as `frontend/nginx.conf` does.

## 11. Deleting an account erases it

The account, goal, hours, preferences, reset links and sessions are removed at once, and nothing is kept. Decisions 22 and 33 settle this for AI cost records and the change history.

## 12. Goals, hours and dates

The weekly hours are also the daily limit on study minutes, so there is no separate "max minutes" field. Time zones must be region names, because a fixed offset is wrong after a clock change. The warning about a crowded day assumes 30 minutes a question. That is a placeholder until each question has its own estimate.

## 13. Topics and questions have readable IDs

Topic and question IDs are short names such as `two-pointers`, not UUIDs. They are public content, so there is nothing to hide, and imports, links and scheduler tests are easier to read. The cost is that an ID cannot change once plans refer to it, even if the title does.

## 14. Three attempts, then a small repair pass

The engine walks through the days once per attempt and tries up to three attempts, from the most comfortable to the tightest. Each attempt respects every hard constraint as it goes, so nothing broken needs repair. Since version 2, a last pass moves some revisions by a day or two to even out the load. It only touches revisions, so it cannot break an order that other work depends on, and it gives each moved task its own reason. The cost is that the engine can miss a schedule that a full search would find in a very tight plan.

## 15. A self-rating is the baseline, and a first test is optional

The candidate rates each topic, which is quick but subjective. A timed test before the first plan is optional, and its results outweigh the rating, as all recorded attempts do. The review before a plan says how many topics rest on a rating that no result confirms. Tests ask how sure the candidate is, but the answer is optional and does not change the estimate.

## 16. Question tasks finish with a result

A practice or revision task cannot simply be ticked. The candidate says how it went, and one transaction saves the attempt or review, finishes the task, plans the next review and updates the estimate. Without this rule the plan and the evidence would drift apart. A wrong entry is corrected by recording the question again, because the newest result is the one that counts.

## 17. The revision queue and the plan use different intervals

A new plan books revisions at fixed gaps, because no recall is known yet. The queue then sets real dates from how well each question was remembered. The two can differ until the plan is updated in phase 8, and the queue is the one to trust.

## 18. Plan updates are proposed, never automatic

PrepPilot suggests an update when it sees a reason, but only the candidate's acceptance changes the plan. A plan that moves by itself is hard to trust. The cost is that an ignored suggestion leaves the plan out of date.

## 19. A lock on the plan row

Accepting an update and changing a task both lock the plan first. Without it, a task finished while an update is saved could stay open in the new version. One candidate rarely does two things at once, so waiting costs little.

## 20. Our own AI interface with Spring AI behind it

The app talks to `AiProvider`, which has one method and no vendor types. The first implementation uses Spring AI and Claude; decision 36 adds a second. Each is created by hand instead of with the Spring AI starter, so that the app starts without a key.

The model for Claude is Opus 5.6 at low effort, set in configuration. Anthropic keeps requests to this model for 30 days. A cheaper model costs less per answer, and the change is one variable plus its two prices.

## 21. The AI has no tools and its answers are only shown

The AI cannot call our code, and no code reads its answers except to check their shape. Decision 37 makes one exception, for a draft that the candidate confirms. A successful prompt injection can therefore only produce a bad text for the person who wrote it. This also keeps it away from plans, tasks and mastery, as the specification demands.

## 22. AI spending is capped twice

Each account gets 20 calls an hour, and all accounts together share a daily budget in dollars. Registration is open, so a limit per account alone would not protect the owner's bill. The cost is that heavy use by some can end the AI help for everyone until midnight UTC. Failed calls count as free because the provider reports no tokens for them, and a few calls that run at the same time can overshoot the budget slightly.

Usage records stay after an account is erased, but without the account, so that erasing an account does not reset the budget. This settles the open point in decision 11 for AI records.

## 23. A refused question is not sent to another model

Claude can decline a request, and Anthropic offers an automatic retry on another model. Spring AI does not offer that option, and questions about algorithms are rarely declined, so the candidate simply sees that the AI declined.

## 24. Tests rely on the candidate's word

No code is run, so the candidate says what they solved. A test differs from normal practice in three ways: the server keeps the time, the questions are chosen for the candidate, and the answers cannot change after it closes. Questions without an answer lower the score but are not evidence about a topic.

There is no background job that closes tests. The next request that touches a test whose time is up closes it, so an abandoned test counts only when the candidate comes back.

## 25. A new plan keeps earlier results

Until phase 10, replacing a plan ignored recorded results, so solved questions came back. A new plan now starts from the same evidence as an update. Only open tasks and pinned days are left behind.

## 26. One server for the first release

One small server runs the whole app. More servers cost more and add setup, and nothing measured so far needs them. The cost is a short pause when a server restarts, and rate limits that count in memory. The database address is a setting, so the database can move without a code change.

## 27. Two editors cannot overwrite each other's question

The editor sends the version it opened, and the server refuses the change if someone saved a newer one. What was typed stays on the page. Topics have no such check, because they change rarely; the last change wins there.

## 28. Nothing in the project costs money by default

The owner does not want to pay for anything. The app runs on one computer with Docker or on free hosting, AI help is off without a key, and CI stays inside GitHub's free minutes. Anything that could cost money needs a deliberate step.

## 29. Free hosting in one container

The owner wants the app online without paying. Render's free plan runs one small container, so the app itself serves the pages there (`PagesConfig`), and Neon keeps the database, because Render's free database is deleted after 30 days. The code is still built and tested with Java 21. Only this container runs on Java 25, which can store loaded classes in a file; the start became four times faster. A native image would start faster still, but it needs a much larger build machine and its own testing. Database connections close when idle so that the database can sleep and its free hours last.

## 30. Every plan update is a new version

An accepted update adds a version and marks the old one as superseded. Nothing in an old version changes, so the candidate can compare and the history stays true. A partial unique index allows one active version per plan and one active plan per account, so even a fault in the code cannot leave two. Each version keeps its input, its format number and the scheduler version. The cost is that finished tasks are copied into every version.

## 31. Row versions, request IDs and one lock

Three different problems get three different tools. A row version stops one save from silently undoing another. A request ID chosen by the browser, unique in the database, makes a repeated attempt, preview or test count once, which matters on a phone that loses its connection. The lock of decision 19 keeps a plan update and a task change apart. The lock alone would be simpler, but it cannot recognise a request that was sent twice.

## 32. A weighted sum chooses the next task

A sum of seven parts is easy to explain, test and store with each task. An optimising solver could find better plans, but it is slower, harder to explain and only as good as the same guessed weights. The weights are judgement calls: weakness counts most because that is where time helps most, and repetition is the only part that lowers a score, so that one topic does not take over. Changing a weight needs a new version.

When not everything fits, the plan is not refused at once. Hard limits are never broken, wishes are given up in a fixed order, and each one becomes a finding that the candidate must accept. Only missing time for required work, or pins that cannot hold, makes a plan infeasible.

The mastery score follows the same idea and has the same weakness: it is an estimate from what candidates report, with guessed weights. That is why it comes with a confidence label and a ceiling set by difficulty, and why results replace the rating only from three questions on.

## 33. A change history without personal data

Deleting an account must erase the person, but an owner must still see what happened. The history therefore holds IDs, an action and a time. When the account goes, the link to it is emptied and the rows stay. It is written in the same transaction as the change, so a refused change leaves no row.

## 34. A separate database account for the app

The scripts at startup need to own the tables, and the app does not. On free hosting the owner enters one connection string. At each start the app runs the scripts with it, then creates the account `preppilot_app` and gives it rights on rows only. Its password is worked out from the owner's, so nobody has to store or change a second one. The cost is that both live in the same settings: this protects against a flaw in the app's queries, not against someone who can read the settings.

## 35. Backups run in GitHub Actions

The free database goes back only 6 hours. A daily job copies it, restores the copy into an empty database, counts what is in it, and keeps it encrypted for 30 days. It fits in GitHub's free minutes and is kept apart from the database's own company. The copy is encrypted before it is stored, with a password only the owner knows. A copy that was never restored is only a hope, so a failed trial restore fails the job.

## 36. Two AI services behind one interface

Claude has no free plan. Groq has one that cannot send a bill, and speaks a format that several services share. `AiProvider` already kept the rest of the app apart from the service, so a second class was enough. The checks on answers, limits and budget are the same for both. The free plan allows few requests a day for everyone together; when they are used up, the app says that AI help is not available. How good the free model's hints are has not been judged.

At first the second class called the service directly. Since December 2026 it uses Spring AI's OpenAI model, so the app has one way of calling an AI. The app still decides itself when to try again, because the library would also wait and ask again at the service's limit. The cost is a 75 MB library, which makes the download and the container larger.

## 37. The AI reads a goal, the scheduler plans it

Typing a sentence is easier than filling in a form, and reading free text is what a language model is good at. Building a calendar is not: a model can put five hours of work on a two-hour day, and nobody can test or explain why. So the AI only turns the text into a draft of the form, the candidate confirms it, and the scheduler stays the only planner. There is no internet search, because company question lists found there are unreliable. The cost is one more step for the candidate, who must read the draft.
