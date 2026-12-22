import { type ReactNode, useState } from 'react';
import { longDate } from '../setup/format';
import type { Plan, Task } from './plan';

/** Calendar arithmetic in UTC, so clock changes can't add or lose a day. */
function addDays(date: string, days: number): string {
  const result = new Date(`${date}T00:00Z`);
  result.setUTCDate(result.getUTCDate() + days);
  return result.toISOString().slice(0, 10);
}

function mondayOf(date: string): string {
  return addDays(date, -((new Date(`${date}T00:00Z`).getUTCDay() + 6) % 7));
}

interface Props {
  version: Plan['version'];
  /** Days before this one count as past. An old version stops at the day it was replaced. */
  today: string;
  tasks: Task[];
  /** The week to open on. */
  start: string;
  showToday?: boolean;
  children: (tasks: Task[]) => ReactNode;
}

/** All weeks of a plan version at a glance, and the days of one week. */
export function Roadmap({ version, today, tasks, start, showToday, children }: Props) {
  const { startsOn, endsOn } = version;
  const [week, setWeek] = useState(mondayOf(start < startsOn ? startsOn : start > endsOn ? endsOn : start));
  const byDate = new Map<string, Task[]>();
  for (const task of tasks) byDate.set(task.date, [...(byDate.get(task.date) ?? []), task]);
  const minutes = (date: string) => (byDate.get(date) ?? []).reduce((sum, task) => sum + task.estimatedMinutes, 0);

  const weeks: string[] = [];
  for (let day = mondayOf(startsOn); day <= endsOn; day = addDays(day, 7)) weeks.push(day);
  const days = [0, 1, 2, 3, 4, 5, 6].map((offset) => addDays(week, offset)).filter((day) => day >= startsOn && day <= endsOn);
  const busiest = Math.max(1, ...[...byDate.keys()].map(minutes));
  const index = weeks.indexOf(week);

  return (
    <>
      <div className="overview" role="group" aria-label="Weeks in this plan">
        {weeks.map((monday, position) => (
          <button key={monday} aria-pressed={monday === week} aria-label={`Week ${position + 1}, from ${longDate(monday)}`} onClick={() => setWeek(monday)}>
            {[0, 1, 2, 3, 4, 5, 6].map((offset) => {
              const day = addDays(monday, offset);
              const list = byDate.get(day) ?? [];
              const finished = list.length > 0 && list.every((task) => task.status !== 'PENDING');
              return (
                <i
                  key={day} className={finished ? 'finished' : day < today && list.length > 0 ? 'missed' : undefined}
                  style={{ height: `${(minutes(day) / busiest) * 100}%` }}
                />
              );
            })}
          </button>
        ))}
      </div>
      <nav className="pager" aria-label="Week">
        <button className="link" disabled={index === 0} onClick={() => setWeek(addDays(week, -7))}>Previous week</button>
        <h2>Week {index + 1} of {weeks.length}</h2>
        <button className="link" disabled={index === weeks.length - 1} onClick={() => setWeek(addDays(week, 7))}>Next week</button>
      </nav>
      {days.map((day) => (
        <section key={day} className="day">
          <h2>
            {longDate(day)}
            {showToday && day === today && <b>Today</b>}
          </h2>
          {byDate.has(day) ? children(byDate.get(day) ?? []) : <p>Nothing planned.</p>}
        </section>
      ))}
    </>
  );
}
