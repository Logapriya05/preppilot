import { type FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { fieldError } from '../api/client';
import { Field } from '../components/Field';
import { Loaded } from '../components/Loaded';
import {
  type Availability, DAYS, type Day, useAddException, useAvailability, useRemoveException, useSaveWeek, type Week,
} from './candidate';
import { hours, longDate, today } from './format';

const MAX_MINUTES = 720;
const dayName = (day: Day) => day.charAt(0) + day.slice(1).toLowerCase();

function WeekForm({ saved }: { saved: Week }) {
  const [week, setWeek] = useState(saved);
  const save = useSaveWeek();
  const navigate = useNavigate();
  const total = DAYS.reduce((sum, day) => sum + week[day], 0);

  function submit(event: FormEvent) {
    event.preventDefault();
    save.mutate(week, { onSuccess: () => void navigate('/setup/preferences') });
  }

  return (
    <form className="setup" onSubmit={submit}>
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <div className="week">
        {DAYS.map((day) => (
          <div key={day}>
            <label htmlFor={day}>{dayName(day)}</label>
            <input
              id={day} type="range" min={0} max={MAX_MINUTES} step={30} value={week[day]}
              aria-valuetext={week[day] ? hours(week[day]) : 'Off'}
              style={{ '--fill': `${(week[day] / MAX_MINUTES) * 100}%` } as React.CSSProperties}
              onChange={(event) => setWeek({ ...week, [day]: Number(event.target.value) })}
            />
            <output htmlFor={day}>{week[day] ? hours(week[day]) : 'Off'}</output>
          </div>
        ))}
      </div>
      <p className="week-total">{hours(total)} a week</p>
      <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save and set preferences'}</button>
    </form>
  );
}

function Exceptions({ list }: { list: Availability['exceptions'] }) {
  const add = useAddException();
  const remove = useRemoveException();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const element = event.currentTarget;
    const form = new FormData(element);
    add.mutate(
      {
        date: String(form.get('date')),
        availableMinutes: Math.round(Number(form.get('exceptionHours')) * 60),
        reason: String(form.get('reason')),
      },
      { onSuccess: () => element.reset() },
    );
  }

  const error = add.error ?? remove.error;
  return (
    <section className="exceptions">
      <h2>Dates that are different</h2>
      <p>Add days off, or days when you have more or less time than usual.</p>
      {error && <p className="alert" role="alert">{error.message}</p>}
      {list.length > 0 && (
        <ul>
          {list.map((item) => (
            <li key={item.id}>
              <b>{longDate(item.date)}</b>
              <span>{item.availableMinutes ? hours(item.availableMinutes) : 'Day off'}</span>
              <span>{item.reason}</span>
              <button
                className="link" disabled={remove.isPending} aria-label={`Remove ${longDate(item.date)}`}
                onClick={() => remove.mutate(item.id)}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      )}
      <form onSubmit={submit}>
        <Field id="date" label="Date" type="date" min={today()} required error={fieldError(add.error, 'date')} />
        <Field id="exceptionHours" label="Hours (0 is a day off)" type="number" min={0} max={12} step={0.5} defaultValue={0} required error={fieldError(add.error, 'availableMinutes')} />
        <Field id="reason" label="Reason (optional)" maxLength={100} error={fieldError(add.error, 'reason')} />
        <button className="button quiet" disabled={add.isPending}>Add date</button>
      </form>
    </section>
  );
}

export function HoursPage() {
  const availability = useAvailability();
  return (
    <>
      <h1>How much time do you have?</h1>
      <p className="lead">Be honest rather than ambitious. The plan will only use the hours you set here.</p>
      <Loaded query={availability}>
        {(data) => (
          <>
            <WeekForm saved={data.minutes} />
            <Exceptions list={data.exceptions} />
          </>
        )}
      </Loaded>
    </>
  );
}
