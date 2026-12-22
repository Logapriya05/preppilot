import { useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { forgetAccount, useAccount } from '../auth/account';
import { CoursePicture } from '../components/CoursePicture';
import { Logo } from '../components/Logo';

const CHANGES = [
  {
    kind: 'Moved',
    task: 'Binary search on the answer',
    when: 'Thursday to Friday',
    why: 'You missed Thursday, and Saturday’s task depends on it.',
  },
  {
    kind: 'Added',
    task: 'Search boundaries, one easy problem',
    when: 'Saturday',
    why: 'Your last two attempts at this pattern needed hints.',
  },
  {
    kind: 'Kept',
    task: 'Revise two-pointer pair search',
    when: 'Friday',
    why: 'You solved it nine days ago and recall is due.',
  },
  {
    kind: 'Dropped',
    task: 'Optional hard problem on monotonic stacks',
    when: 'Was Sunday',
    why: 'The days left before your interview cannot fit it.',
  },
];

function DeletedNotice() {
  const client = useQueryClient();
  useEffect(() => forgetAccount(client), [client]);
  return (
    <p className="deleted" role="status">
      Your account and its data have been deleted.
    </p>
  );
}

export function Landing() {
  const account = useAccount();
  const { state } = useLocation() as { state: { accountDeleted?: boolean } | null };
  const start = account.data
    ? { to: '/home', label: 'Open your plan' }
    : { to: '/register', label: 'Create your account' };

  return (
    <>
      <header className="bar">
        <Logo />
        <nav aria-label="Main">
          {account.data ? <Link to="/home">Home</Link> : <Link to="/login">Sign in</Link>}
        </nav>
      </header>

      <main>
        {state?.accountDeleted && <DeletedNotice />}
        <section className="hero">
          <div className="hero-text">
            <h1>A DSA plan that changes course when you do</h1>
            <p>
              Tell PrepPilot your interview date and the hours you really have. It builds a day-by-day plan that
              fits, then replans when you miss a day or get stuck.
            </p>
            <Link className="button" to={start.to}>
              {start.label}
            </Link>
          </div>
          <CoursePicture />
        </section>

        <section className="fit">
          <div>
            <h2>First, it checks that the plan fits</h2>
            <p>
              Days off, breaks and spare time come out before any problem goes in. If your goal needs more hours than
              you have, PrepPilot says so and shows what you could change.
            </p>
          </div>
          <figure>
            <figcaption>Example: 50 days at 4 hours a day</figcaption>
            <div className="fit-row">
              <span>Time you have</span>
              <div className="track">
                <i className="usable" style={{ width: '75%' }}>150 h to plan</i>
                <i className="off" style={{ width: '12%' }}>24 h off</i>
                <i className="off" style={{ width: '13%' }}>26 h spare</i>
              </div>
            </div>
            <div className="fit-row">
              <span>Time your goal needs</span>
              <div className="track">
                <i className="new" style={{ width: '48%' }}>96 h practice</i>
                <i className="rest" style={{ width: '19%' }}>38 h revision and tests</i>
              </div>
            </div>
            <p className="verdict">It fits, with 16 hours to spare.</p>
          </figure>
        </section>

        <section className="replan">
          <h2>Then it explains every change</h2>
          <p>
            You see a new version before it replaces the old one, and you decide whether to accept it. Finished work
            is never touched.
          </p>
          <ul>
            {CHANGES.map((change) => (
              <li key={change.kind} className={change.kind.toLowerCase()}>
                <b>{change.kind}</b>
                <div>
                  <h3>{change.task}</h3>
                  <span>{change.when}</span>
                </div>
                <p>{change.why}</p>
              </li>
            ))}
          </ul>
          <small>Example changes after one missed day.</small>
        </section>
      </main>

      <footer className="close">
        <h2>Pick your date. Start with today’s hours.</h2>
        <Link className="button" to={start.to}>
          {start.label}
        </Link>
      </footer>
    </>
  );
}
