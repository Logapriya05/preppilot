import { type PointerEvent, useState } from 'react';
import { Loaded } from '../components/Loaded';
import { type ScorePoint, useTopicHistory } from './analytics';

const TOP = 14;
const PLOT = 130;
const LEFT = 34;
const RIGHT = 14;

const dayOf = (at: string) => new Date(at).toLocaleDateString('en-CA');
const shortDate = (date: string) =>
  new Date(`${date}T00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });

/** The score at the end of each day that had a result. */
function byDay(points: ScorePoint[]) {
  const days = new Map(points.map((point) => [dayOf(point.at), point.score]));
  return [...days].map(([date, score]) => ({ date, score, time: Date.parse(date) }));
}

function Trend({ points }: { points: ScorePoint[] }) {
  const days = byDay(points);
  const [shown, setShown] = useState<number | null>(null);
  const first = days[0];
  const last = days.at(-1);
  if (!first || !last) return <p>No results yet.</p>;
  if (first === last) return <p>All results so far are from {shortDate(first.date)}. The line starts with your next day of practice.</p>;

  const width = window.innerWidth < 640 ? 430 : 860;
  const x = (time: number) => LEFT + ((time - first.time) / (last.time - first.time)) * (width - LEFT - RIGHT);
  const y = (score: number) => TOP + PLOT - (score / 100) * PLOT;
  const active = shown === null ? undefined : days[shown];

  function point(event: PointerEvent<SVGSVGElement>) {
    const box = event.currentTarget.getBoundingClientRect();
    const at = ((event.clientX - box.left) / box.width) * width;
    const distances = days.map((day) => Math.abs(x(day.time) - at));
    setShown(distances.indexOf(Math.min(...distances)));
  }

  return (
    <figure className="chart">
      <svg
        viewBox={`0 0 ${width} ${TOP + PLOT + 28}`} role="img" onPointerMove={point} onPointerLeave={() => setShown(null)}
        aria-label={`Score from ${first.score} on ${shortDate(first.date)} to ${last.score} on ${shortDate(last.date)}`}
      >
        {[0, 50, 100].map((value) => (
          <g key={value}>
            <line className="grid" x1={LEFT} x2={width - RIGHT} y1={y(value)} y2={y(value)} />
            <text x={LEFT - 10} y={y(value) + 4} textAnchor="end">{value}</text>
          </g>
        ))}
        {active && <line className="cross" x1={x(active.time)} x2={x(active.time)} y1={TOP} y2={TOP + PLOT} />}
        <polyline className="line" points={days.map((day) => `${x(day.time)},${y(day.score)}`).join(' ')} />
        {days.map((day) => <circle key={day.date} className="dot" cx={x(day.time)} cy={y(day.score)} r={4.5} />)}
        <text x={LEFT} y={TOP + PLOT + 22}>{shortDate(first.date)}</text>
        <text x={width - RIGHT} y={TOP + PLOT + 22} textAnchor="end">{shortDate(last.date)}</text>
      </svg>
      <p className="reading" aria-hidden="true">
        {active ? `${shortDate(active.date)}: ${active.score}` : `From ${first.score} to ${last.score}. Point at the line for a day.`}
      </p>
      <details>
        <summary>Show as a table</summary>
        <table className="table">
          <thead><tr><th scope="col">Day</th><th scope="col">Score</th></tr></thead>
          <tbody>{days.map((day) => <tr key={day.date}><th scope="row">{shortDate(day.date)}</th><td>{day.score}</td></tr>)}</tbody>
        </table>
      </details>
    </figure>
  );
}

export function ScoreTrend({ topicId }: { topicId: string }) {
  const history = useTopicHistory(topicId);
  return <Loaded query={history}>{(points) => <Trend points={points} />}</Loaded>;
}
