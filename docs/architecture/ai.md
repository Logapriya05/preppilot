# AI help

The AI gives hints, explanations and complexity reviews on the question page. It can also suggest which mistake a note describes, sum up the progress page, and put the reasons for a task into plain words. The last two get only numbers and reason codes that PrepPilot worked out before. Before a plan exists, it can read a typed goal. It is optional. Without a key the panel is hidden, and when the provider fails only the panel shows an error.

## A call

1. The controller loads the question from the catalogue. The browser sends only IDs, choices, earlier hints and code.
2. `AiService` checks the hourly limit of the account, the daily budget and that fewer than 10 calls are running.
3. The fixed instructions go in the system message. All data, including user text, goes as one JSON object in the user message.
4. An `AiProvider` sends it with a JSON schema, a limit on output tokens and 40 seconds. Lost connections, timeouts and server errors are tried once more. The setting `preppilot.ai.service` picks one of two, both through Spring AI: `ClaudeProvider`, or `ChatCompletionsProvider`, which uses Spring AI's OpenAI model for services such as Groq that share its format.
5. The answer must be complete and have exactly the expected text fields, or fit the record that a typed goal is read into. Anything else is rejected.
6. One usage record is saved with feature, prompt version, model, tokens, estimated cost, status and time taken. The texts are neither stored nor logged.

No database transaction is open during the call.

## Reading a typed goal

`POST /ai/goal` gets the text and the candidate's own date. `GoalReader` sends them with the topic list and a schema with an interview date or a length of time, minutes for each weekday, and weak topics.

- The AI returns "6 weeks" as an amount and a unit, and Java works out the date. Models are unreliable at calendar sums.
- A date in the past or more than two years away, an impossible number of minutes and an unknown topic are dropped. The page says what is missing.
- Nothing is saved. The page shows the draft in a form. When the candidate confirms, the three normal setup requests validate and save it, and the normal scheduler plans.
- The page says that the text goes to an outside service. The role and company are not read, because they do not change a plan.

A successful prompt injection could only fill in the attacker's own form with values that the form allows anyway.

## Error codes

| Code | Status | Meaning |
| --- | --- | --- |
| `AI_OFF` | 503 | No key is set |
| `AI_UNAVAILABLE` | 503 | The provider failed or took too long; the log has the cause |
| `AI_BAD_ANSWER` | 503 | The answer was cut off or malformed |
| `AI_BUSY` | 503 | Too many calls at once |
| `AI_BUDGET_SPENT` | 503 | The daily budget is used up |
| `AI_DECLINED` | 422 | The AI refused |

## Changing a prompt

The instructions are in `AiFeature`. Raise the prompt version with every change, so that usage records show which one was used.

## Without the AI

A browser test runs with an address that leads nowhere and checks that saving results, planning and progress still work. Server tests cover a timeout, the provider's own limit (429), a wrong key, a refusal, malformed answers and a kind of mistake that does not exist.

## Known limits

- The AI is told not to give the solution in a hint, but a model can slip. There is no second check.
- Answers can be wrong. The page says so.
- A weekly total, such as "10 hours a week", is not spread over days. The candidate sets the days.
- The cost is an estimate from the configured prices, not the bill.
