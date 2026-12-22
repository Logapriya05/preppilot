import { longDate } from '../setup/format';
import type { Change } from './replan';
import { changeReason, changeTitle } from './replanText';

const GROUPS = [
  { kind: 'MOVED', title: 'Moved' },
  { kind: 'ADDED', title: 'Added' },
  { kind: 'REMOVED', title: 'Taken out' },
] as const;

/** The changes by kind. Long groups start closed, because one update can move most of a plan. */
export function ChangeList({ changes }: { changes: Change[] }) {
  return GROUPS.map(({ kind, title }) => {
    const list = changes.filter((change) => change.kind === kind);
    if (list.length === 0) return null;
    return (
      <details key={kind} className="changes" open={list.length <= 12}>
        <summary>{title}: {list.length}</summary>
        <ul>
          {list.map((change, index) => (
            <li key={index}>
              <b>{changeTitle(change)}</b>
              <span>
                {change.from && kind !== 'ADDED' && longDate(change.from)}
                {kind === 'MOVED' && ' to '}
                {change.to && longDate(change.to)}
              </span>
              <small>{changeReason(change)}</small>
            </li>
          ))}
        </ul>
      </details>
    );
  });
}
