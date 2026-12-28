import { DAYS, type Day, type Week } from './candidate';
import { hours } from './format';

const MAX_MINUTES = 720;
const dayName = (day: Day) => day.charAt(0) + day.slice(1).toLowerCase();

/** One slider for each weekday, and their total. */
export function WeekInputs({ week, onChange }: { week: Week; onChange: (week: Week) => void }) {
  const total = DAYS.reduce((sum, day) => sum + week[day], 0);
  return (
    <>
      <div className="week">
        {DAYS.map((day) => (
          <div key={day}>
            <label htmlFor={day}>{dayName(day)}</label>
            <input
              id={day} type="range" min={0} max={MAX_MINUTES} step={30} value={week[day]}
              aria-valuetext={week[day] ? hours(week[day]) : 'Off'}
              style={{ '--fill': `${(week[day] / MAX_MINUTES) * 100}%` } as React.CSSProperties}
              onChange={(event) => onChange({ ...week, [day]: Number(event.target.value) })}
            />
            <output htmlFor={day}>{week[day] ? hours(week[day]) : 'Off'}</output>
          </div>
        ))}
      </div>
      <p className="week-total">{hours(total)} a week</p>
    </>
  );
}
