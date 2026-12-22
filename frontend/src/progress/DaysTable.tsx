import { longDate } from '../setup/format';
import type { Day } from './analytics';

/** Results of the last two weeks by day, newest first. */
export function DaysTable({ days }: { days: Day[] }) {
  return (
    <details>
      <summary>Show the last 14 days</summary>
      <div className="scroll">
        <table className="table">
          <thead>
            <tr>
              <th scope="col">Day</th>
              <th scope="col">Attempts</th>
              <th scope="col">Solved</th>
            </tr>
          </thead>
          <tbody>
            {[...days].reverse().map((day) => (
              <tr key={day.date}>
                <th scope="row">{longDate(day.date)}</th>
                <td>{day.attempts}</td>
                <td>{day.solved}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </details>
  );
}
