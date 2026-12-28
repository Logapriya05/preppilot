import { Link } from 'react-router-dom';
import { useAccount } from '../auth/account';
import { Loaded } from '../components/Loaded';
import { Dashboard } from '../plan/Dashboard';
import { usePlan } from '../plan/plan';
import { useAiStatus } from '../questions/ai';
import { type Setup, useSetup } from '../setup/candidate';
import { hours, longDate } from '../setup/format';

function Summary({ setup }: { setup: Setup }) {
  const hoursSet = setup.studyDays > 0;
  const ai = useAiStatus();
  return (
    <>
      {setup.goalSet && setup.targetDate && hoursSet ? (
        <section className="time-left">
          <p>
            <strong>{Math.round(setup.totalMinutes / 60).toLocaleString('en')}</strong> hours to study
          </p>
          <p>
            <strong>{setup.studyDays}</strong> study {setup.studyDays === 1 ? 'day' : 'days'} until{' '}
            {longDate(setup.targetDate)}
          </p>
        </section>
      ) : (
        <p className="lead">
          {setup.goalSet
            ? 'Your goal is saved. Add your weekly hours to see how much time you have.'
            : 'Start with your goal and the hours you can really give it.'}
        </p>
      )}
      {setup.crowdedDay && (
        <p className="alert">
          {setup.crowdedDay.questions} questions a day may not fit your shortest study day of{' '}
          {hours(setup.crowdedDay.availableMinutes)}, at about {setup.crowdedDay.assumedMinutesPerQuestion} minutes
          each. <Link to="/setup/preferences">Lower the number</Link> or <Link to="/setup/hours">add time</Link>.
        </p>
      )}
      {ai.data?.available && (
        <div className="actions describe">
          <Link className="button" to="/setup/describe">Describe your goal in a sentence</Link>
          <span>or go step by step:</span>
        </div>
      )}
      <ol className="legs">
        <li className={setup.goalSet ? 'done' : undefined}>
          <h2>Goal</h2>
          <p>Your role, interview date and level.</p>
          <Link to="/setup/goal">{setup.goalSet ? 'Change your goal' : 'Set your goal'}</Link>
        </li>
        <li className={hoursSet ? 'done' : undefined}>
          <h2>Hours</h2>
          <p>Your free time each weekday, and dates you are away.</p>
          <Link to="/setup/hours">{hoursSet ? 'Change your hours' : 'Set your hours'}</Link>
        </li>
        <li>
          <h2>First plan</h2>
          <p>A day-by-day schedule that fits your hours.</p>
          {setup.goalSet && hoursSet && <Link to="/plan/new">See if it fits</Link>}
        </li>
      </ol>
    </>
  );
}

export function Home() {
  const account = useAccount();
  const setup = useSetup();
  const plan = usePlan();
  return (
    <>
      <h1>Welcome, {account.data?.displayName}</h1>
      <Loaded query={plan}>
        {(current) =>
          current ? <Dashboard plan={current} /> : <Loaded query={setup}>{(data) => <Summary setup={data} />}</Loaded>
        }
      </Loaded>
    </>
  );
}
