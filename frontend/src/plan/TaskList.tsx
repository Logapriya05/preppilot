import { Link } from 'react-router-dom';
import { DIFFICULTY } from '../questions/catalog';
import { type Task, useTaskChange } from './plan';
import { reasonText, taskTitle } from './text';

const KIND = { LEARN: 'Learn', PRACTICE: 'Practise', REVISION: 'Revise', ASSESSMENT: 'Test' };

export function TaskList({ planId, tasks }: { planId: string; tasks: Task[] }) {
  const change = useTaskChange(planId);
  return (
    <>
      {change.error && <p className="alert" role="alert">{change.error.message}</p>}
      <ul className="tasks">
        {tasks.map((task) => {
          const title = taskTitle(task);
          const done = task.status === 'DONE';
          return (
            <li key={task.id} className={task.status.toLowerCase()}>
              <input
                type="checkbox" checked={done} disabled={change.isPending} aria-label={`${title}, done`}
                onChange={() => change.mutate({ id: task.id, change: { status: done ? 'PENDING' : 'DONE' } })}
              />
              <div>
                <h3>{task.questionId ? <Link to={`/questions/${task.questionId}`}>{title}</Link> : title}</h3>
                <p>
                  {KIND[task.type]}
                  {task.type !== 'LEARN' && task.topicName && `, ${task.topicName.toLowerCase()}`}
                  {task.difficulty && `, ${DIFFICULTY[task.difficulty].toLowerCase()}`}
                  {task.status === 'SKIPPED' && ', skipped'}
                </p>
                <details>
                  <summary>Why this?</summary>
                  <ul>{task.reasons.map((code) => <li key={code}>{reasonText(code)}</li>)}</ul>
                </details>
              </div>
              <span>{task.estimatedMinutes} min</span>
              {!done && (
                <div className="task-actions">
                  {task.status === 'PENDING' && (
                    <button
                      className="link" aria-pressed={task.pinned} disabled={change.isPending}
                      onClick={() => change.mutate({ id: task.id, change: { pinned: !task.pinned } })}
                    >
                      {task.pinned ? 'Unpin' : 'Pin to day'}
                    </button>
                  )}
                  <button
                    className="link" disabled={change.isPending}
                    onClick={() => change.mutate({ id: task.id, change: { status: task.status === 'SKIPPED' ? 'PENDING' : 'SKIPPED' } })}
                  >
                    {task.status === 'SKIPPED' ? 'Bring back' : 'Skip'}
                  </button>
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </>
  );
}
