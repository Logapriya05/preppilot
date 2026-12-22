/** Minutes as hours, such as "2.5 h". */
export function hours(minutes: number): string {
  return `${Number((minutes / 60).toFixed(1))} h`;
}

/** A calendar date from the server, shown without shifting it between time zones. */
export function longDate(date: string): string {
  return new Date(`${date}T00:00`).toLocaleDateString('en-GB', {
    weekday: 'short', day: 'numeric', month: 'long', year: 'numeric',
  });
}

/** Today in the browser's own time zone, as YYYY-MM-DD. */
export function today(): string {
  return new Date().toLocaleDateString('en-CA');
}
