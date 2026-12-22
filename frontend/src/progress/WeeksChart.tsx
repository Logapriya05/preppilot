import { useState } from 'react';
import type { Week } from './analytics';

const SERIES = [
  { label: 'On my own', color: 'var(--teal)', of: (week: Week) => week.counts.independent },
  { label: 'With help', color: 'var(--sage)', of: (week: Week) => week.counts.withHints + week.counts.withSolution },
  { label: 'Not solved', color: 'var(--rust)', of: (week: Week) => week.counts.unsolved },
];

const TOP = 24;
const PLOT = 190;
const LEFT = 34;

const shortDate = (date: string) =>
  new Date(`${date}T00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short' });

const describe = (week: Week) =>
  `Week of ${shortDate(week.from)}: ${SERIES.map((series) => `${series.of(week)} ${series.label.toLowerCase()}`).join(', ')}`;

/** Attempts per week, split by result. The table below it holds the same numbers. */
export function WeeksChart({ weeks }: { weeks: Week[] }) {
  const [shown, setShown] = useState<Week | null>(null);
  const most = Math.max(4, ...weeks.map((week) => week.counts.attempts));
  // An even step keeps the middle grid line on a whole number.
  const top = Math.ceil(most / 4) * 4;
  // The drawing scales with the page, so a phone gets a narrower one to keep its text readable.
  const narrow = window.innerWidth < 640;
  const width = narrow ? 430 : 860;
  const bar = narrow ? 24 : 34;
  const slot = (width - LEFT) / weeks.length;
  const y = (value: number) => TOP + PLOT - (value / top) * PLOT;

  return (
    <figure className="chart">
      <div className="legend">
        {SERIES.map((series) => (
          <span key={series.label}><i style={{ background: series.color }} />{series.label}</span>
        ))}
      </div>
      <svg viewBox={`0 0 ${width} ${TOP + PLOT + 30}`} role="group" aria-label="Attempts per week by result">
        {[0, top / 2, top].map((value) => (
          <g key={value}>
            <line className="grid" x1={LEFT} x2={width} y1={y(value)} y2={y(value)} />
            <text x={LEFT - 10} y={y(value) + 4} textAnchor="end">{value}</text>
          </g>
        ))}
        {weeks.map((week, index) => {
          const x = LEFT + slot * index;
          let below = 0;
          const parts = SERIES.map((series) => {
            const value = series.of(week);
            const part = { ...series, value, from: below };
            below += value;
            return part;
          }).filter((part) => part.value > 0);
          return (
            <g
              key={week.from} className="week" tabIndex={0} role="img" aria-label={describe(week)}
              onMouseEnter={() => setShown(week)} onMouseLeave={() => setShown(null)}
              onFocus={() => setShown(week)} onBlur={() => setShown(null)}
            >
              <rect className="hit" x={x} y={TOP - 20} width={slot} height={PLOT + 50} rx={8} />
              {parts.map((part, order) => {
                const last = order === parts.length - 1;
                const bottom = y(part.from) - (order > 0 ? 2 : 0);
                const height = Math.max(2, bottom - y(part.from + part.value));
                const left = x + (slot - bar) / 2;
                const round = last ? Math.min(4, height) : 0;
                return (
                  <path
                    key={part.label} fill={part.color}
                    d={`M${left} ${bottom} v${round - height} q0 ${-round} ${round} ${-round} h${bar - 2 * round} q${round} 0 ${round} ${round} v${height - round} z`}
                  />
                );
              })}
              {week.counts.attempts > 0 && (
                <text className="total" x={x + slot / 2} y={y(week.counts.attempts) - 8} textAnchor="middle">
                  {week.counts.attempts}
                </text>
              )}
              <text x={x + slot / 2} y={TOP + PLOT + 22} textAnchor="middle">{shortDate(week.from)}</text>
            </g>
          );
        })}
      </svg>
      <p className="reading" aria-hidden="true">{shown ? describe(shown) : 'Point at a week for its numbers.'}</p>
      <details>
        <summary>Show as a table</summary>
        <div className="scroll">
          <table className="table">
            <thead>
              <tr>
                <th scope="col">Week of</th>
                {SERIES.map((series) => <th key={series.label} scope="col">{series.label}</th>)}
                <th scope="col">Plan tasks done</th>
                <th scope="col">Plan tasks missed</th>
              </tr>
            </thead>
            <tbody>
              {weeks.map((week) => (
                <tr key={week.from}>
                  <th scope="row">{shortDate(week.from)}</th>
                  {SERIES.map((series) => <td key={series.label}>{series.of(week)}</td>)}
                  <td>{week.tasksDone}</td>
                  <td>{week.tasksMissed}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  );
}
