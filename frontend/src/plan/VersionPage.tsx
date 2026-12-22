import { Link, useParams } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { longDate } from '../setup/format';
import { type Plan, type Task, usePlan, useVersions, useVersionTasks, type Version } from './plan';
import { Roadmap } from './Roadmap';
import { taskTitle } from './text';

const STATUS = { PENDING: 'Not done', DONE: 'Done', SKIPPED: 'Skipped' };

function OldTasks({ tasks }: { tasks: Task[] }) {
  return (
    <ul className="versions">
      {tasks.map((task) => (
        <li key={task.id}>
          <b>{task.questionId ? <Link to={`/questions/${task.questionId}`}>{taskTitle(task)}</Link> : taskTitle(task)}</b>
          <span>{task.estimatedMinutes} min, {STATUS[task.status].toLowerCase()}</span>
        </li>
      ))}
    </ul>
  );
}

function OldVersion({ plan, version, replacedAt }: { plan: Plan; version: Version; replacedAt: string }) {
  const tasks = useVersionTasks(plan.id, version.number);
  const replacedOn = new Date(replacedAt).toLocaleDateString('en-CA');
  return (
    <>
      <h1>Version {version.number} of your plan</h1>
      <p className="lead">You used it until {longDate(replacedOn)}. It shows what was done by then, and it can’t be changed.</p>
      <Loaded query={tasks}>
        {(data) => (
          <Roadmap version={version} today={replacedOn} start={version.startsOn} tasks={data}>
            {(day) => <OldTasks tasks={day} />}
          </Roadmap>
        )}
      </Loaded>
    </>
  );
}

function FindVersion({ plan, number }: { plan: Plan; number: number }) {
  const versions = useVersions(plan.id);
  return (
    <Loaded query={versions}>
      {(list) => {
        const version = list.find((item) => item.number === number);
        const next = list.find((item) => item.number === number + 1);
        return version && next ? (
          <OldVersion key={number} plan={plan} version={version} replacedAt={next.createdAt} />
        ) : (
          <h1>There is no such earlier version</h1>
        );
      }}
    </Loaded>
  );
}

export function VersionPage() {
  const { number } = useParams();
  const plan = usePlan();
  return (
    <>
      <Link className="back" to="/plan">Back to your current plan</Link>
      <Loaded query={plan}>
        {(data) => (data ? <FindVersion plan={data} number={Number(number)} /> : <h1>You don’t have a plan yet</h1>)}
      </Loaded>
    </>
  );
}
