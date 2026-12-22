import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { hours, longDate } from '../setup/format';
import { ChangeList } from './ChangeList';
import { type Plan, usePlan, useTasks, useVersions } from './plan';
import { useAcceptedChanges } from './replan';
import { CAUSE } from './replanText';
import { Roadmap } from './Roadmap';
import { TaskList } from './TaskList';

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

function Versions({ plan }: { plan: Plan }) {
  const versions = useVersions(plan.id);
  const old = versions.data?.filter((version) => version.number !== plan.version.number) ?? [];
  if (old.length === 0) return null;
  return (
    <section className="day">
      <h2>Earlier versions</h2>
      <ul className="versions">
        {old.map((version) => (
          <li key={version.number}>
            <Link to={`/plan/versions/${version.number}`}>Version {version.number}</Link>
            <span>Made on {new Date(version.createdAt).toLocaleDateString('en-GB', { dateStyle: 'medium' })}, {hours(version.plannedMinutes)} planned</span>
          </li>
        ))}
      </ul>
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
      <Loaded query={tasks}>
        {(data) => (
          <Roadmap version={plan.version} today={plan.today} start={plan.today} tasks={data} showToday>
            {(day) => <TaskList planId={plan.id} tasks={day} />}
          </Roadmap>
        )}
      </Loaded>
      <History plan={plan} />
      <Versions plan={plan} />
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
