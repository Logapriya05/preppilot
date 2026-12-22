import { useEffect, useState } from 'react';

interface Saved {
  /** Milliseconds counted before the current run. */
  before: number;
  startedAt: number | null;
  /** When the timer was first started for this attempt. */
  first?: number;
}

const LONGEST = 6 * 3600;

function load(key: string): Saved {
  try {
    const saved = JSON.parse(sessionStorage.getItem(key) ?? '') as Saved;
    if (typeof saved.before === 'number') return saved;
  } catch {
    // Nothing saved yet.
  }
  return { before: 0, startedAt: null };
}

/** A stopwatch that survives a reload of the tab. Paused time does not count. */
export function useTimer(questionId: string) {
  const key = `timer:${questionId}`;
  const [state, setState] = useState(() => load(key));
  const [now, setNow] = useState(() => Date.now());

  useEffect(() => {
    if (state.startedAt === null) return;
    const id = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(id);
  }, [state.startedAt]);

  function save(next: Saved) {
    sessionStorage.setItem(key, JSON.stringify(next));
    setState(next);
    setNow(Date.now());
  }

  const elapsed = state.before + (state.startedAt === null ? 0 : Math.max(0, now - state.startedAt));
  return {
    running: state.startedAt !== null,
    firstStarted: state.first === undefined ? undefined : new Date(state.first).toISOString(),
    seconds: Math.min(LONGEST, Math.floor(elapsed / 1000)),
    toggle: () =>
      save(
        state.startedAt === null
          ? { ...state, startedAt: Date.now(), first: state.first ?? Date.now() }
          : { ...state, before: state.before + Date.now() - state.startedAt, startedAt: null },
      ),
    reset: () => save({ before: 0, startedAt: null }),
  };
}

/** Seconds as 5:07 or 1:05:07. */
export function clock(seconds: number): string {
  const two = (value: number) => String(value).padStart(2, '0');
  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor(seconds / 60) % 60;
  return hours ? `${hours}:${two(minutes)}:${two(seconds % 60)}` : `${minutes}:${two(seconds % 60)}`;
}
