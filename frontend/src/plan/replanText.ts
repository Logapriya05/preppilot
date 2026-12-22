import { hours, longDate } from '../setup/format';
import type { Change, Proposal, Trigger } from './replan';

export const SUGGESTION: Partial<Record<Trigger, string>> = {
  DEADLINE_CHANGED: 'Your interview date changed.',
  AVAILABILITY_CHANGED: 'Your study hours changed.',
  MISSED_TASKS: 'You have several missed tasks.',
  LOW_PERFORMANCE: 'Some topics are going worse than your plan assumed.',
  HIGH_PERFORMANCE: 'Some topics are going better than your plan assumed.',
};

export const CAUSE: Record<Trigger, string> = {
  INITIAL: 'First plan',
  DEADLINE_CHANGED: 'New interview date',
  AVAILABILITY_CHANGED: 'New study hours',
  MISSED_TASKS: 'Missed tasks',
  LOW_PERFORMANCE: 'More practice where you struggled',
  HIGH_PERFORMANCE: 'Less practice where you did well',
  MANUAL_REPLAN: 'You asked for an update',
};

const REASONS: Record<string, string> = {
  MISSED: 'its day has passed',
  RECALL: 'follows how well you remembered it',
  NEEDS_WORK: 'your recent results here were weak',
  GOING_WELL: 'your recent results here were strong',
  TOPIC_FINISHED: 'you marked the topic as finished',
  MADE_TO_FIT: 'to fit the rest of the plan',
};

export const changeReason = (change: Change) => REASONS[change.reason] ?? '';

export function changeTitle(change: Change): string {
  if (change.type === 'LEARN') return `Learn ${change.topicName?.toLowerCase()}`;
  if (change.type === 'REVISION') return `Revise ${change.questionTitle}`;
  return change.type === 'ASSESSMENT' ? 'Timed test' : (change.questionTitle ?? '');
}

/** Changes with a cause of their own, and those that only make room for them. */
function split({ changes }: Proposal): string[] {
  const changed = changes.filter((change) => change.kind !== 'KEPT');
  const toFit = changed.filter((change) => change.reason === 'MADE_TO_FIT').length;
  const caused = changed.length - toFit;
  if (caused === 0 || toFit === 0) return [];
  return [
    `${caused} ${caused === 1 ? 'change follows' : 'changes follow'} from what happened. ` +
      `${toFit === 1 ? 'The other one makes' : `The other ${toFit} make`} the rest fit around ${caused === 1 ? 'it' : 'them'}.`,
  ];
}

export function facts(proposal: Proposal): string[] {
  const { summary } = proposal;
  const list: string[] = [];
  if (summary.deadlineBefore) {
    list.push(`Your interview moved from ${longDate(summary.deadlineBefore)} to ${longDate(summary.deadline)}.`);
  }
  if (summary.weekMinutesBefore !== null) {
    list.push(`You now study ${hours(summary.weekMinutes)} a week instead of ${hours(summary.weekMinutesBefore)}.`);
  }
  if (summary.missed > 0) {
    list.push(`${summary.missed} missed ${summary.missed === 1 ? 'task gets' : 'tasks get'} a new day or ${summary.missed === 1 ? 'is' : 'are'} dropped.`);
  }
  if (summary.weakerTopics.length > 0) list.push(`Needs more work: ${summary.weakerTopics.join(', ')}.`);
  if (summary.strongerTopics.length > 0) list.push(`Going well: ${summary.strongerTopics.join(', ')}.`);
  return [...list, ...split(proposal)];
}
