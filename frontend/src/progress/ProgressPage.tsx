import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { useAiProgress } from '../questions/ai';
import { AiText } from '../questions/AiText';
import { DIFFICULTY } from '../questions/catalog';
import { MISTAKES } from '../questions/results';
import { type Overview, type TopicProgress, useOverview, useTopicProgress, useTrends } from './analytics';
import { DaysTable } from './DaysTable';
import { ScoreTrend } from './ScoreTrend';
import { WeeksChart } from './WeeksChart';

const percent = (rate: number | null) => (rate === null ? 'None yet' : `${Math.round(rate * 100)}%`);

function Summary({ data }: { data: Overview }) {
  return (
    <section className="time-left">
      <p><strong>{data.questions}</strong> {data.questions === 1 ? 'question' : 'questions'} tried</p>
      <p><strong>{data.independentRate === null ? '0%' : percent(data.independentRate)}</strong> solved on your own</p>
      {data.tasks.total > 0 && <p><strong>{data.tasks.done}</strong> of {data.tasks.total} plan tasks done</p>}
    </section>
  );
}

function Numbers({ data }: { data: Overview }) {
  const { revision, tasks } = data;
  return (
    <>
      <section className="day">
        <h2>Habits and time</h2>
        <dl className="stats">
          <div><dt>Needed help</dt><dd>{percent(data.hintRate)}</dd></div>
          <div>
            <dt>Typical time a question</dt>
            <dd>{data.medianMinutes === null ? 'Not timed yet' : `${Math.round(data.medianMinutes)} min`}</dd>
          </div>
          {data.timedAttempts > 0 && (
            <div>
              <dt>Time spent, against estimate</dt>
              <dd>{data.timedMinutes} of {data.estimatedMinutes} min</dd>
            </div>
          )}
          <div><dt>Plan tasks missed</dt><dd>{tasks.missed}</dd></div>
          <div><dt>Revisions done</dt><dd>{revision.done}</dd></div>
          <div><dt>Revisions due now</dt><dd>{revision.dueToday + revision.overdue}</dd></div>
        </dl>
      </section>
      <section className="day">
        <h2>By difficulty</h2>
        <div className="scroll">
          <table className="table">
            <thead>
              <tr>
                <th scope="col">Level</th>
                <th scope="col">Attempts</th>
                <th scope="col">On my own</th>
                <th scope="col">With help</th>
                <th scope="col">Not solved</th>
              </tr>
            </thead>
            <tbody>
              {data.byDifficulty.map(({ difficulty, counts }) => (
                <tr key={difficulty}>
                  <th scope="row">{DIFFICULTY[difficulty]}</th>
                  <td>{counts.attempts}</td>
                  <td>{counts.independent}</td>
                  <td>{counts.withHints + counts.withSolution}</td>
                  <td>{counts.unsolved}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </>
  );
}

function TopicRow({ topic: { topicId, name, mastery, questionsTried, questionsInTopic } }: { topic: TopicProgress }) {
  const [open, setOpen] = useState(false);
  return (
    <li>
      <b>{name}</b>
      <div className="meter">
        {mastery && (
          <i className={mastery.confidence === 'PROVISIONAL' ? 'early' : undefined} style={{ width: `${mastery.score}%` }} />
        )}
      </div>
      <span>
        {mastery ? (
          <>
            <b>{mastery.score}</b>
            {mastery.confidence === 'PROVISIONAL' ? ', early guess, ' : ' from '}
            {questionsTried} of {questionsInTopic} tried
          </>
        ) : (
          'No results yet'
        )}
      </span>
      {mastery && (
        <button className="link" aria-expanded={open} aria-label={`Over time, ${name}`} onClick={() => setOpen(!open)}>
          Over time
        </button>
      )}
      {open && <div className="trend"><ScoreTrend topicId={topicId} /></div>}
    </li>
  );
}

function Mistakes({ mistakes }: { mistakes: Overview['mistakes'] }) {
  const top = mistakes[0];
  if (!top) return null;
  return (
    <section className="day">
      <h2>What went wrong</h2>
      <p>Counted from the mistakes you picked when saving a result.</p>
      <ul className="mastery">
        {mistakes.map(({ mistake, count }) => (
          <li key={mistake}>
            <b>{MISTAKES[mistake]}</b>
            <div className="meter"><i style={{ width: `${(count / top.count) * 100}%` }} /></div>
            <span><b>{count}</b> {count === 1 ? 'time' : 'times'}</span>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function ProgressPage() {
  const overview = useOverview();
  const topics = useTopicProgress();
  const trends = useTrends();
  const inWords = useAiProgress();
  return (
    <>
      <h1>Your progress</h1>
      <Loaded query={overview}>
        {(data) => (
          <>
            <Summary data={data} />
            {data.questions > 0 && <AiText label="Let the AI sum this up" request={inWords} />}
            {data.questions === 0 && (
              <p className="lead">
                Nothing recorded yet. <Link to="/questions">Pick a question</Link> and save how it went.
              </p>
            )}
          </>
        )}
      </Loaded>
      <section className="day">
        <h2>Attempts each week</h2>
        <Loaded query={trends}>{(data) => <><WeeksChart weeks={data.weeks} /><DaysTable days={data.days} /></>}</Loaded>
      </section>
      <section className="day">
        <h2>Topics</h2>
        <p>
          An estimate from 0 to 100, based on the results you record. Solving only easy questions can’t take it above
          60. Striped bars rest on fewer than three questions.
        </p>
        <Loaded query={topics}>{(data) => <ul className="mastery">{data.map((topic) => <TopicRow key={topic.topicId} topic={topic} />)}</ul>}</Loaded>
      </section>
      <Loaded query={overview}>{(data) => <><Mistakes mistakes={data.mistakes} /><Numbers data={data} /></>}</Loaded>
    </>
  );
}
