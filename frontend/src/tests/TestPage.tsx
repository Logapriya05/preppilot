import { useEffect, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Answers } from '../components/Answers';
import { ConfidenceOptions } from '../components/ConfidenceOptions';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY } from '../questions/catalog';
import { clock } from '../questions/timer';
import { type Test, type TestItem, testTitle, useAnswerTest, useSubmitTest, useTest, useTestResult } from './tests';

const ANSWERS: { value: 'yes' | 'no'; label: string }[] = [
  { value: 'yes', label: 'Yes, solved' },
  { value: 'no', label: 'No' },
];

const answerText = (item: TestItem) => (item.solved === null ? 'not answered' : item.solved ? 'solved' : 'not solved');

/** Counts down from the server's answer. */
function useCountdown(seconds: number): number {
  const [endsAt] = useState(() => Date.now() + seconds * 1000);
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const id = setInterval(() => setNow(Date.now()), 500);
    return () => clearInterval(id);
  }, []);
  return Math.max(0, Math.ceil((endsAt - now) / 1000));
}

/** Seconds spent looking at each question, kept over a reload of the tab. */
function useTimeSpent(testId: string, position: number): (at: number) => number {
  const key = (at: number) => `test:${testId}:${at}`;
  const read = (at: number) => Number(sessionStorage.getItem(key(at))) || 0;
  useEffect(() => {
    const id = setInterval(() => sessionStorage.setItem(key(position), String(read(position) + 1)), 1000);
    return () => clearInterval(id);
  });
  return read;
}

function RunningTest({ test }: { test: Test }) {
  const [position, setPosition] = useState(() => test.items.find((item) => item.solved === null)?.position ?? 1);
  const [confirming, setConfirming] = useState(false);
  const [sure, setSure] = useState<{ at: number; value: string } | null>(null);
  const left = useCountdown(test.secondsLeft);
  const spent = useTimeSpent(test.id, position);
  const answer = useAnswerTest(test.id);
  const submit = useSubmitTest(test.id);
  const item = test.items.find((each) => each.position === position) ?? test.items[0];
  const unanswered = test.items.filter((each) => each.solved === null).length;

  const { mutate: finish } = submit;
  const finished = useRef(false);
  useEffect(() => {
    if (left === 0 && !finished.current) {
      finished.current = true;
      finish(undefined);
    }
  }, [left, finish]);

  if (!item) return null;
  const confidence = sure?.at === position ? sure.value : String(item.confidence ?? '');
  return (
    <>
      <h1>{testTitle(test)}</h1>
      <div className="timer test-clock">
        <strong role="timer" aria-label="Time left">{clock(left)}</strong>
        <span>left of {test.minutes} minutes</span>
      </div>
      <nav className="test-steps" aria-label="Questions">
        {test.items.map((each) => (
          <button
            key={each.position} aria-current={each.position === position ? 'step' : undefined}
            className={each.solved === null ? undefined : 'answered'}
            aria-label={`Question ${each.position}, ${answerText(each)}`} onClick={() => setPosition(each.position)}
          >
            {each.position}
          </button>
        ))}
      </nav>
      <article className="question">
        <h2>{item.title}</h2>
        <p className="facts">
          <b className={`level ${item.difficulty.toLowerCase()}`}>{DIFFICULTY[item.difficulty]}</b>
          <span>About {item.estimatedMinutes} minutes</span>
          <span>{item.solved === null ? 'Not answered yet' : `Marked as ${answerText(item)}`}</span>
        </p>
        <p className="statement">{item.statement}</p>
      </article>
      <div className="field sure">
        <label htmlFor="sure">How sure do you feel? (optional)</label>
        <select id="sure" value={confidence} onChange={(event) => setSure({ at: position, value: event.target.value })}>
          <option value="">No answer</option>
          <ConfidenceOptions />
        </select>
      </div>
      <Answers
        question="Did you solve it?" options={ANSWERS} disabled={answer.isPending || submit.isPending}
        onAnswer={(value) =>
          answer.mutate(
            { position, solved: value === 'yes', elapsedSeconds: Math.max(1, spent(position)), confidence: Number(confidence) || undefined },
            {
              onSuccess: (updated) => {
                const next = updated.items.find((each) => each.solved === null);
                if (next) setPosition(next.position);
              },
            },
          )
        }
      />
      {(answer.error ?? submit.error) && (
        <p className="alert" role="alert">{(answer.error ?? submit.error)?.message}</p>
      )}
      <div className="actions test-end">
        {confirming && unanswered > 0 ? (
          <>
            <span>{unanswered === 1 ? 'One question has' : `${unanswered} questions have`} no answer yet.</span>
            <button className="button" disabled={submit.isPending} onClick={() => submit.mutate(undefined)}>
              Finish anyway
            </button>
            <button className="link" onClick={() => setConfirming(false)}>Keep going</button>
          </>
        ) : (
          <button
            className={unanswered > 0 ? 'button quiet' : 'button'} disabled={submit.isPending}
            onClick={() => (unanswered > 0 ? setConfirming(true) : submit.mutate(undefined))}
          >
            {submit.isPending ? 'Finishing…' : 'Finish the test'}
          </button>
        )}
      </div>
    </>
  );
}

function Scores({ title, rows }: { title: string; rows: { name: string; solved: number; questions: number }[] }) {
  return (
    <section className="day">
      <h2>{title}</h2>
      <dl className="stats">
        {rows.map((row) => (
          <div key={row.name}><dt>{row.name}</dt><dd>{row.solved} of {row.questions}</dd></div>
        ))}
      </dl>
    </section>
  );
}

function FinishedTest({ test }: { test: Test }) {
  const result = useTestResult(test.id);
  return (
    <Loaded query={result}>
      {(data) => (
        <>
          <h1>{testTitle(test)}</h1>
          <p className="lead">{test.status === 'EXPIRED' ? 'Time ran out. ' : ''}These results now count in your progress.</p>
          <section className="time-left">
            <p><strong>{data.solved} of {data.questions}</strong> solved</p>
            <p><strong>{Math.round(data.elapsedSeconds / 60)}</strong> minutes on the questions you answered</p>
          </section>
          <p className="small-print">
            A short test is an estimate from what you reported, not proof of a skill. Questions without an answer lower
            this score, but they don’t change what PrepPilot thinks of the topic.
          </p>
          <Scores title="By topic" rows={data.byTopic} />
          <Scores title="By difficulty" rows={data.byDifficulty.map((row) => ({ ...row, name: DIFFICULTY[row.difficulty] }))} />
          <section className="day">
            <h2>Questions</h2>
            <ul className="reviews">
              {test.items.map((item) => (
                <li key={item.position}>
                  <h3><Link to={`/questions/${item.questionId}`}>{item.title}</Link></h3>
                  <p>
                    {item.solved === null ? 'Not answered' : item.solved ? 'Solved' : 'Not solved'}
                    {item.elapsedSeconds && `, ${clock(item.elapsedSeconds)}`}
                  </p>
                </li>
              ))}
            </ul>
          </section>
          <p className="actions"><Link to="/tests">All tests</Link></p>
        </>
      )}
    </Loaded>
  );
}

export function TestPage() {
  const { id = '' } = useParams();
  const test = useTest(id);
  return (
    <Loaded query={test}>
      {(data) => (data.status === 'OPEN' ? <RunningTest key={data.id} test={data} /> : <FinishedTest test={data} />)}
    </Loaded>
  );
}
