import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { longDate } from '../setup/format';
import { type Plan, type Task, useTasks } from './plan';
import { useSuggestion } from './replan';
import { SUGGESTION } from './replanText';
import { TaskList } from './TaskList';

function daysBetween(from: string, to: string): number {
  return Math.round((Date.parse(`${to}T00:00Z`) - Date.parse(`${from}T00:00Z`)) / 86_400_000);
}

function Suggestion({ planId }: { planId: string }) {
  const { data: trigger } = useSuggestion(planId);
  if (!trigger) return null;
  return (
    <p className="alert suggestion">
      {SUGGESTION[trigger]} <Link to="/plan/update">See an updated plan</Link>
    </p>
  );
}

function Today({ plan, tasks }: { plan: Plan; tasks: Task[] }) {
  const today = tasks.filter((task) => task.date === plan.today);
  const late = tasks.filter((task) => task.date < plan.today && task.status === 'PENDING');
  const next = tasks.find((task) => task.date > plan.today);
  const done = tasks.filter((task) => task.status === 'DONE').length;
  const daysLeft = daysBetween(plan.today, plan.version.endsOn);
  return (
    <>
      <Suggestion planId={plan.id} />
      <section className="time-left">
        <p><strong>{Math.max(0, daysLeft)}</strong> {daysLeft === 1 ? 'day' : 'days'} until your interview</p>
        <p><strong>{done}</strong> of {tasks.length} tasks done</p>
        <p><strong>{today.reduce((sum, task) => sum + (task.status === 'PENDING' ? task.estimatedMinutes : 0), 0)}</strong> minutes left today</p>
      </section>
      <section className="day">
        <h2>Today, {longDate(plan.today)}</h2>
        {today.length > 0 ? (
          <TaskList planId={plan.id} tasks={today} />
        ) : (
          <p>{next ? `Nothing planned today. Next up: ${longDate(next.date)}.` : 'Nothing left in this plan.'}</p>
        )}
      </section>
      {late.length > 0 && (
        <section className="day">
          <h2>Missed on earlier days</h2>
          <TaskList planId={plan.id} tasks={late} />
        </section>
      )}
      <p className="after"><Link to="/plan">See the whole plan</Link></p>
    </>
  );
}

export function Dashboard({ plan }: { plan: Plan }) {
  const tasks = useTasks(plan.id);
  return <Loaded query={tasks}>{(data) => <Today plan={plan} tasks={data} />}</Loaded>;
}
