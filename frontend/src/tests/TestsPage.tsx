import { type FormEvent, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { Choice } from '../components/Choice';
import { Loaded } from '../components/Loaded';
import { useTopics } from '../questions/catalog';
import { testTitle, type TestSummary, useStartTest, useTests } from './tests';

const LENGTHS = [
  { value: '30', label: '30 min' },
  { value: '45', label: '45 min' },
  { value: '60', label: '1 hour' },
  { value: '90', label: '1.5 hours' },
];

function StartForm({ first }: { first: boolean }) {
  const topics = useTopics();
  const start = useStartTest();
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [requestId] = useState(() => crypto.randomUUID());

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    start.mutate(
      {
        requestId,
        topicId: (form.get('topic') as string) || undefined,
        minutes: Number(form.get('minutes')),
        taskId: params.get('task') ?? undefined,
      },
      { onSuccess: (test) => void navigate(`/tests/${test.id}`) },
    );
  }

  return (
    <form className="setup" onSubmit={submit}>
      <div className="field">
        <label htmlFor="topic">What should it cover?</label>
        <select id="topic" name="topic" defaultValue="">
          <option value="">{first ? 'A bit of every topic' : 'All topics I have practised'}</option>
          {topics.data?.map((topic) => <option key={topic.id} value={topic.id}>{topic.name}</option>)}
        </select>
      </div>
      <Choice name="minutes" legend="How long?" value="45" options={LENGTHS} />
      {start.error && <p className="alert" role="alert">{start.error.message}</p>}
      <button className="button" disabled={start.isPending}>
        {start.isPending ? 'Choosing questions…' : 'Start the test'}
      </button>
    </form>
  );
}

function History({ tests }: { tests: TestSummary[] }) {
  if (tests.length === 0) return null;
  return (
    <section className="day">
      <h2>Your tests</h2>
      <ul className="reviews">
        {tests.map((test) => (
          <li key={test.id}>
            <h3><Link to={`/tests/${test.id}`}>{testTitle(test)}</Link></h3>
            <p>
              {test.solved} of {test.questions} solved,{' '}
              {new Date(test.startedAt).toLocaleDateString('en-GB', { dateStyle: 'medium' })}
            </p>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function TestsPage() {
  const tests = useTests();
  return (
    <>
      <h1>Timed tests</h1>
      <p className="lead">
        Solve a few questions against the clock, without hints. You write the code in your own editor and say what you
        solved.
      </p>
      <Loaded query={tests}>
        {(list) => {
          const open = list.find((test) => test.status === 'OPEN');
          return (
            <>
              {open ? (
                <p className="actions resume">
                  You have a test running. <Link className="button" to={`/tests/${open.id}`}>Go back to it</Link>
                </p>
              ) : (
                <StartForm first={list.length === 0} />
              )}
              <History tests={list.filter((test) => test.status !== 'OPEN')} />
            </>
          );
        }}
      </Loaded>
    </>
  );
}
