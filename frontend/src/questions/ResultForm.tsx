import { type FormEvent, useState } from 'react';
import { Choice } from '../components/Choice';
import { ConfidenceOptions } from '../components/ConfidenceOptions';
import { useAiMistake, useAiStatus } from './ai';
import { type Mistake, MISTAKES, type Outcome, OUTCOMES, useRecordAttempt } from './results';
import { clock, useTimer } from './timer';

interface Props {
  questionId: string;
  hintsUsed: number;
  solutionSeen: boolean;
}

/** Help that was used rules out the outcomes that claim less help. */
function possible(outcome: Outcome, hintsUsed: number, solutionSeen: boolean) {
  if (outcome === 'INDEPENDENT') return hintsUsed === 0 && !solutionSeen;
  return outcome !== 'HINT_ASSISTED' || !solutionSeen;
}

export function ResultForm({ questionId, hintsUsed, solutionSeen }: Props) {
  const timer = useTimer(questionId);
  const record = useRecordAttempt();
  const [requestId, setRequestId] = useState(() => crypto.randomUUID());
  const aiOn = useAiStatus().data?.available;
  const sort = useAiMistake();
  const [mistake, setMistake] = useState('');
  const [note, setNote] = useState('');
  const [chosen, setChosen] = useState<Outcome | ''>('');
  const options = OUTCOMES.filter((option) => possible(option.value, hintsUsed, solutionSeen));
  const outcome = options.some((option) => option.value === chosen) ? chosen : '';

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!outcome) return;
    const form = new FormData(event.currentTarget);
    const text = (name: string) => (form.get(name) as string | null)?.trim() || undefined;
    record.mutate(
      {
        requestId, questionId, outcome, hintsUsed, solutionSeen,
        startedAt: timer.firstStarted,
        elapsedSeconds: timer.seconds || undefined,
        confidence: Number(text('confidence')) || undefined,
        mistake: (mistake as Mistake) || undefined,
        note: note.trim() || undefined,
      },
      {
        onSuccess: () => {
          setRequestId(crypto.randomUUID());
          setChosen('');
          setMistake('');
          setNote('');
          sort.reset();
          timer.reset();
        },
      },
    );
  }

  return (
    <section className="result">
      <div className="timer">
        <strong role="timer">{clock(timer.seconds)}</strong>
        <button className="button quiet" onClick={timer.toggle}>
          {timer.running ? 'Pause' : timer.seconds > 0 ? 'Carry on' : 'Start the timer'}
        </button>
        {timer.seconds > 0 && !timer.running && <button className="link" onClick={timer.reset}>Reset</button>}
      </div>
      {/* The key clears the uncontrolled fields after a result is saved. */}
      <form key={requestId} className="setup" onSubmit={submit}>
        <Choice
          name="outcome" legend="How did it go?" value="" options={options}
          onChange={(value) => setChosen(value as Outcome)}
        />
        {outcome && (
          <>
            <div className="pair">
              <div className="field">
                <label htmlFor="confidence">How sure do you feel? (optional)</label>
                <select id="confidence" name="confidence" defaultValue="">
                  <option value="">No answer</option>
                  <ConfidenceOptions />
                </select>
              </div>
              <div className="field">
                <label htmlFor="mistake">What went wrong? (optional)</label>
                <select id="mistake" value={mistake} onChange={(event) => setMistake(event.target.value)}>
                  <option value="">Nothing</option>
                  {Object.entries(MISTAKES).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
                </select>
              </div>
            </div>
            <div className="field">
              <label htmlFor="note">Note to yourself (optional)</label>
              <textarea id="note" rows={3} maxLength={1000} value={note} onChange={(event) => setNote(event.target.value)} />
              {aiOn && note.trim() && (
                <button
                  type="button" className="link" disabled={sort.isPending}
                  onClick={() => sort.mutate(note.trim(), { onSuccess: (answer) => setMistake(answer.mistake) })}
                >
                  {sort.isPending ? 'Thinking…' : 'Let the AI pick what went wrong'}
                </button>
              )}
              {sort.error && <p className="alert" role="alert">{sort.error.message}</p>}
              {sort.data && (
                <p role="status">
                  The AI picked “{MISTAKES[sort.data.mistake]}”: {sort.data.reason} Change it above if that’s wrong.
                </p>
              )}
            </div>
          </>
        )}
        {record.error && <p className="alert" role="alert">{record.error.message}</p>}
        <button className="button" disabled={!outcome || record.isPending}>
          {record.isPending ? 'Saving…' : 'Save result'}
        </button>
      </form>
      {record.isSuccess && !outcome && <p className="notice" role="status">Saved. Its next revision is in your queue.</p>}
    </section>
  );
}
