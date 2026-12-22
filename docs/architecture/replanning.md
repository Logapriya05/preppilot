# Updating a plan

1. **Suggest.** The plan's saved input is compared with today's settings and results. The first match wins: interview date changed, hours changed, three or more missed tasks, a topic clearly weaker than assumed, a topic clearly stronger. A reason the candidate turned down is not suggested again for the same version.
2. **Preview.** The scheduler plans the days from today on. Attempted and skipped questions are left out, learning time already spent is subtracted, open reviews keep their real dates, and pinned tasks keep their day. Time and questions already done today count toward today's limits. The preview is saved, and the plan is not touched.
3. **Accept.** The plan row is locked and the input is built again. If it differs from the preview in any way, the preview is refused as outdated. Otherwise the same input gives the same schedule, which becomes the next version. Finished and skipped tasks are copied into it unchanged.

The proposal keeps the input and not the schedule, because the scheduler is deterministic. If the algorithm version changes between preview and acceptance, the preview is also refused.

## What results change

- One or two questions in a topic: the estimate counts for half and the candidate's own rating for the other half.
- Three or more: the estimate replaces the rating.
- Below 40, at least two more questions are required in the topic. From 75 on, none are, and the rest are optional.

These limits are judgement calls, like the scheduler's weights.
