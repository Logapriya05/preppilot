import type { Finding, SkipReason, Task } from './plan';

const REASONS: Record<string, string> = {
  WEAK_TOPIC: 'You said this topic is weak.',
  UNLOCKS_LATER_TOPICS: 'Later topics build on this one.',
  COVERS_TOPIC: 'It is part of the basic coverage of this topic.',
  EXTRA_PRACTICE: 'You have time for extra practice here.',
  MATCHES_LEVEL: 'Its difficulty fits where you should be in this topic.',
  REVISION_DUE: 'It is time to check that you still remember it.',
  REVISION_OVERDUE: 'This revision is late, so it comes first.',
  REGULAR_TEST: 'A timed test every two weeks shows how you are doing.',
  EVENS_OUT_DAYS: 'It was moved by a day or two to a lighter day.',
  PINNED: 'You pinned it to this day.',
};

export const reasonText = (code: string) => REASONS[code] ?? code;

export const SKIP_REASONS: { value: SkipReason; label: string }[] = [
  { value: 'NO_TIME', label: 'No time' },
  { value: 'TOO_HARD', label: 'Too hard' },
  { value: 'KNOWN_ALREADY', label: 'I know it already' },
  { value: 'OTHER', label: 'Something else' },
];

const plural = (count: number, one: string, many: string) => `${count} ${count === 1 ? one : many}`;

export function findingText({ code, amount, subject }: Finding): string {
  switch (code) {
    case 'OPTIONAL_QUESTIONS_LEFT_OUT':
      return `${plural(amount, 'optional question doesn’t', 'optional questions don’t')} fit your hours and daily question limit.`;
    case 'REVISIONS_LEFT_OUT':
      return `${plural(amount, 'revision doesn’t', 'revisions don’t')} fit and will be left out.`;
    case 'TESTS_LEFT_OUT':
      return `${plural(amount, 'timed test doesn’t', 'timed tests don’t')} fit and will be left out.`;
    case 'NO_SPARE_TIME':
      return 'There is no spare time, so one bad day can put you behind.';
    case 'REQUIRED_WORK_DOES_NOT_FIT':
      return `The basics need about ${Math.ceil(amount / 60)} more hours than your days can hold.`;
    case 'DAYS_TOO_SHORT':
      return `Some questions need ${amount} minutes in one sitting, and none of your days is that long.`;
    case 'NO_TIME':
      return 'You haven’t set any study hours before your interview date.';
    case 'PINNED_OVER_CAPACITY':
      return `The tasks pinned to ${subject} need more time than that day has.`;
    case 'PINNED_OVER_QUESTION_LIMIT':
      return `The tasks pinned to ${subject} go over your daily question limit.`;
    case 'PINNED_OUTSIDE_PLAN':
      return `A task is pinned to ${subject}, which is outside the plan.`;
    case 'PINNED_REPEATED':
      return 'A pinned question is already done or pinned twice.';
    case 'PINNED_NOT_AVAILABLE':
      return 'A pinned task is for a topic or question that is no longer offered. Unpin it to update your plan.';
    case 'PINNED_BEFORE_PREREQUISITES':
      return 'A pinned task comes before the topics it builds on can be covered.';
    default:
      return code;
  }
}

export function taskTitle(task: Task): string {
  switch (task.type) {
    case 'LEARN':
      return `Learn ${task.topicName?.toLowerCase()}`;
    case 'REVISION':
      return `Revise ${task.questionTitle}`;
    case 'ASSESSMENT':
      return 'Timed test on what you have covered';
    default:
      return task.questionTitle ?? '';
  }
}
