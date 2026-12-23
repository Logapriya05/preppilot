# AI help

The AI gives hints, explanations and complexity reviews on the question page. It can also suggest which mistake a note describes, sum up the progress page, and put the reasons for a task into plain words. The last two get only numbers and reason codes that PrepPilot worked out before. It is optional. Without a key the panel is hidden, and when the provider fails only the panel shows an error.

## A call

1. The controller loads the question from the catalogue. The browser sends only IDs, choices, earlier hints and code.
2. `AiService` checks the hourly limit of the account, the daily budget and that fewer than 10 calls are running.
3. The fixed instructions go in the system message. All data, including user text, goes as one JSON object in the user message.
4. An `AiProvider` sends it with a JSON schema, a limit on output tokens and 40 seconds. Lost connections, timeouts and server errors are tried once more. The setting `preppilot.ai.service` picks one of two: `ClaudeProvider`, through Spring AI, or `ChatCompletionsProvider`, for services such as Groq that share one common format.
5. The answer must be complete and have exactly the expected text fields. Anything else is rejected.
6. One usage record is saved with feature, prompt version, model, tokens, estimated cost, status and time taken. The texts are neither stored nor logged.

No database transaction is open during the call.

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
- The cost is an estimate from the configured prices, not the bill.
