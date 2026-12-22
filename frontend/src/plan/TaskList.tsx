import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Answers } from '../components/Answers';
import { DIFFICULTY } from '../questions/catalog';
import { OUTCOMES, RECALLS, useRecallTask, useRecordAttempt } from '../questions/results';
import { type Task, useTaskChange } from './plan';
import { reasonText, taskTitle } from './text';

const KIND = { LEARN: 'Learn', PRACTICE: 'Practise', REVISION: 'Revise', ASSESSMENT: 'Test' };

function TaskRow({ planId, task }: { planId: string; task: Task }) {
  const change = useTaskChange(planId);
  const attempt = useRecordAttempt();
  const recall = useRecallTask();
  const [asking, setAsking] = useState(false);
  const [requestId] = useState(() => crypto.randomUUID());
  const title = taskTitle(task);
  const done = task.status === 'DONE';
  const link = task.questionId ? `/questions/${task.questionId}`
    : task.type === 'ASSESSMENT' && task.status === 'PENDING' ? `/tests?task=${task.id}` : null;
  const busy = change.isPending || attempt.isPending || recall.isPending;
  const error = change.error ?? attempt.error ?? recall.error;

  function tick() {
    // Question tasks finish with a result, which is kept, so they cannot be unticked.
    if (task.questionId) setAsking(!asking);
    else change.mutate({ id: task.id, change: { status: done ? 'PENDING' : 'DONE' } });
  }

  return (
    <li className={task.status.toLowerCase()}>
      <input
        type="checkbox" checked={done} disabled={busy || (done && task.questionId !== null)}
        aria-label={`${title}, done`} onChange={tick}
      />
      <div>
        <h3>{link ? <Link to={link}>{title}</Link> : title}</h3>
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
              className="link" aria-pressed={task.pinned} disabled={busy}
              onClick={() => change.mutate({ id: task.id, change: { pinned: !task.pinned } })}
            >
              {task.pinned ? 'Unpin' : 'Pin to day'}
            </button>
          )}
          <button
            className="link" disabled={busy}
            onClick={() => change.mutate({ id: task.id, change: { status: task.status === 'SKIPPED' ? 'PENDING' : 'SKIPPED' } })}
          >
            {task.status === 'SKIPPED' ? 'Bring back' : 'Skip'}
          </button>
        </div>
      )}
      {asking && !done && task.questionId && (
        task.type === 'REVISION' ? (
          <Answers
            question="How well did you remember it?" options={RECALLS} disabled={busy}
            onAnswer={(value) => recall.mutate({ id: task.id, recall: value })}
          />
        ) : (
          <Answers
            question="How did it go?" options={OUTCOMES} disabled={busy}
            onAnswer={(outcome) =>
              attempt.mutate({
                requestId, questionId: task.questionId ?? '', taskId: task.id, outcome,
                hintsUsed: outcome === 'HINT_ASSISTED' ? 1 : 0,
              })
            }
          />
        )
      )}
      {error && <p className="alert" role="alert">{error.message}</p>}
    </li>
  );
}

export function TaskList({ planId, tasks }: { planId: string; tasks: Task[] }) {
  return <ul className="tasks">{tasks.map((task) => <TaskRow key={task.id} planId={planId} task={task} />)}</ul>;
}
