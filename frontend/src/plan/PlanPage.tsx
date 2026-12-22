import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { longDate } from '../setup/format';
import { ChangeList } from './ChangeList';
import { type Plan, type Task, usePlan, useTasks } from './plan';
import { useAcceptedChanges } from './replan';
import { CAUSE } from './replanText';
import { TaskList } from './TaskList';

/** Calendar arithmetic in UTC, so clock changes can't add or lose a day. */
function addDays(date: string, days: number): string {
  const result = new Date(`${date}T00:00Z`);
  result.setUTCDate(result.getUTCDate() + days);
  return result.toISOString().slice(0, 10);
}

function mondayOf(date: string): string {
  return addDays(date, -((new Date(`${date}T00:00Z`).getUTCDay() + 6) % 7));
}

function Roadmap({ plan, tasks }: { plan: Plan; tasks: Task[] }) {
  const { startsOn, endsOn } = plan.version;
  const start = plan.today < startsOn ? startsOn : plan.today > endsOn ? endsOn : plan.today;
  const [week, setWeek] = useState(mondayOf(start));
  const byDate = new Map<string, Task[]>();
  for (const task of tasks) byDate.set(task.date, [...(byDate.get(task.date) ?? []), task]);
  const minutes = (date: string) => (byDate.get(date) ?? []).reduce((sum, task) => sum + task.estimatedMinutes, 0);

  const weeks: string[] = [];
  for (let day = mondayOf(startsOn); day <= endsOn; day = addDays(day, 7)) weeks.push(day);
  const days = [0, 1, 2, 3, 4, 5, 6].map((offset) => addDays(week, offset)).filter((day) => day >= startsOn && day <= endsOn);
  const busiest = Math.max(1, ...[...byDate.keys()].map(minutes));
  const index = weeks.indexOf(week);

  return (
    <>
      <div className="overview" role="group" aria-label="Weeks in this plan">
        {weeks.map((monday, position) => (
          <button key={monday} aria-pressed={monday === week} aria-label={`Week ${position + 1}, from ${longDate(monday)}`} onClick={() => setWeek(monday)}>
            {[0, 1, 2, 3, 4, 5, 6].map((offset) => {
              const day = addDays(monday, offset);
              const list = byDate.get(day) ?? [];
              const finished = list.length > 0 && list.every((task) => task.status !== 'PENDING');
              return (
                <i
                  key={day} className={finished ? 'finished' : day < plan.today && list.length > 0 ? 'missed' : undefined}
                  style={{ height: `${(minutes(day) / busiest) * 100}%` }}
                />
              );
            })}
          </button>
        ))}
      </div>
      <nav className="pager" aria-label="Week">
        <button className="link" disabled={index === 0} onClick={() => setWeek(addDays(week, -7))}>Previous week</button>
        <h2>Week {index + 1} of {weeks.length}</h2>
        <button className="link" disabled={index === weeks.length - 1} onClick={() => setWeek(addDays(week, 7))}>Next week</button>
      </nav>
      {days.map((day) => (
        <section key={day} className="day">
          <h2>
            {longDate(day)}
            {day === plan.today && <b>Today</b>}
          </h2>
          {byDate.has(day) ? <TaskList planId={plan.id} tasks={byDate.get(day) ?? []} /> : <p>Nothing planned.</p>}
        </section>
      ))}
    </>
  );
}

function History({ plan }: { plan: Plan }) {
  const changes = useAcceptedChanges(plan.id);
  if (!changes.data?.length) return null;
  return (
    <section className="day">
      <h2>Earlier updates</h2>
      {changes.data.map((update) => (
        <details key={update.id} className="update">
          <summary>
            {CAUSE[update.trigger]},{' '}
            {update.decidedAt && new Date(update.decidedAt).toLocaleDateString('en-GB', { dateStyle: 'medium' })}
          </summary>
          <ChangeList changes={update.changes} />
        </details>
      ))}
    </section>
  );
}

function PlanWithTasks({ plan }: { plan: Plan }) {
  const tasks = useTasks(plan.id);
  return (
    <>
      <h1>Your plan for {plan.targetRole}</h1>
      <p className="lead">Interview on {longDate(plan.version.endsOn)}.</p>
      <p className="after"><Link className="button quiet" to="/plan/update">Update my plan</Link></p>
      <Loaded query={tasks}>{(data) => <Roadmap plan={plan} tasks={data} />}</Loaded>
      <History plan={plan} />
    </>
  );
}

export function PlanPage() {
  const plan = usePlan();
  return (
    <Loaded query={plan}>
      {(data) =>
        data ? (
          <PlanWithTasks plan={data} />
        ) : (
          <>
            <h1>You don’t have a plan yet</h1>
            <p className="lead">Set your goal and hours, then see if everything fits.</p>
            <p className="after"><Link className="button" to="/home">Go to setup steps</Link></p>
          </>
        )
      }
    </Loaded>
  );
}
