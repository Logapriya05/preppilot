# Demo script

About ten minutes. It shows what makes PrepPilot different: the plan fits real hours and changes with a reason. Start with `docker compose up --build` and open http://localhost:3000. Set `PREPPILOT_AI_KEY` first if you want to show the AI help.

1. **Set a goal.** Register, choose an interview 50 days ahead, Java and SDE-1, and four hours a day.
2. **Take a first test (optional).** Open Tests, start one and answer a question. Point out that its result feeds the plan.
3. **See whether it fits.** Show the time available against the work, then start the plan. Go back once and set the hours very low to show that PrepPilot refuses a plan that cannot work.
4. **Explain a choice.** On Home, open "Why this?" on a task. The reasons come from the scheduler, not from AI.
5. **Record a weak result.** Open a question, show a hint and save "Not solved". Progress shows an early guess for the topic, and Revision has the question again within days.
6. **Miss work.** In a terminal, make four days pass:

   ```
   docker compose exec postgres psql -U preppilot -c "update scheduled_tasks set date = date - 4"
   ```

7. **Update the plan.** Home now suggests an update. Open it and read what moves and why. Nothing has changed yet. Accept it, then show the history on the Plan page.
8. **Show that it is safe.** `cd e2e && npm test` runs this whole story in a browser, and checks that a second account cannot open the plan.
9. **Show an AI outage.** With a wrong AI key, ask for a hint. The panel says that AI is unavailable, and saving a result still works.
10. **Show the numbers.** Open `docs/performance.md`.

## Claims you can make

Use only what was measured: the number of automated tests, the scheduler time for a stated plan size, and the API times with the machine and load. Do not claim users, scale or placements.
