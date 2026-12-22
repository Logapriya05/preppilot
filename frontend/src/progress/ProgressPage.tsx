import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY } from '../questions/catalog';
import { type Overview, type TopicProgress, useOverview, useTopicProgress, useWeeks } from './analytics';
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

function Topics({ topics }: { topics: TopicProgress[] }) {
  return (
    <ul className="mastery">
      {topics.map(({ topicId, name, mastery, questionsTried, questionsInTopic }) => (
        <li key={topicId}>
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
        </li>
      ))}
    </ul>
  );
}

export function ProgressPage() {
  const overview = useOverview();
  const topics = useTopicProgress();
  const weeks = useWeeks();
  return (
    <>
      <h1>Your progress</h1>
      <Loaded query={overview}>
        {(data) => (
          <>
            <Summary data={data} />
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
        <Loaded query={weeks}>{(data) => <WeeksChart weeks={data} />}</Loaded>
      </section>
      <section className="day">
        <h2>Topics</h2>
        <p>
          An estimate from 0 to 100, based on the results you record. Solving only easy questions can’t take it above
          60. Striped bars rest on fewer than three questions.
        </p>
        <Loaded query={topics}>{(data) => <Topics topics={data} />}</Loaded>
      </section>
      <Loaded query={overview}>{(data) => <Numbers data={data} />}</Loaded>
    </>
  );
}
