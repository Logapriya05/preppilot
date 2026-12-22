# Mastery estimate

The number is an estimate from results the candidate reports. It is not a measured skill. The model is `mastery-v1` in `MasteryModel`, and its weights are judgement calls that no data supports yet.

For each topic:

1. Take the newest result of every question tagged with the topic. Repeating a question replaces its result and cannot add up.
2. **Independence** (weight 0.7) is the average credit: 1 alone, 0.6 with hints, 0.3 with the solution, 0 if not solved. Harder questions count two or three times as much as easy ones, and a result loses half its weight every 30 days.
3. **Recall** (weight 0.2) is the average review credit, with the same fading.
4. **Pace** (weight 0.1) is the share solved within 1.5 times the estimated time.
5. A part without evidence is left out, and the other weights are scaled up.
6. The score cannot pass a ceiling set by the hardest question solved without the solution: 30 for none, 60 for easy, 85 for medium, 100 for hard.

Fewer than three questions make the estimate provisional. Three or four are fair, five or more are good.

Every new result saves a snapshot with the model version, so the trend stays readable after the model changes.

# Revision intervals

The policy is `revision-v1` in `Spacing`. A question solved alone returns after 7, 3 or 2 days, depending on the chosen revision setting. It returns sooner after help, and the next day if it was not solved. After a review, the interval becomes 1 day if forgotten, 0.6 times if hard, 2.5 times if good and 4 times if easy, between 1 and 60 days. These numbers are a starting point, not proven best values.
