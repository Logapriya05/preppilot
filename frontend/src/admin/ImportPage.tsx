import { type FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ApiError, type FieldError } from '../api/client';
import { TextArea } from '../components/Field';
import { useImportQuestions } from './admin';

const MOST_AT_ONCE = 200;

const EXAMPLE = JSON.stringify(
  [{
    id: 'longest-quiet-stretch',
    question: {
      title: 'Longest quiet stretch',
      statement: 'Given a list of noise levels and a limit, return the length of the longest run of levels at or below the limit.',
      difficulty: 'EASY',
      topicIds: ['arrays-strings'],
      pattern: 'Single pass',
      hints: ['Keep the length of the current run.'],
      estimatedMinutes: 20,
      reviewMinutes: 5,
      sourceType: 'ORIGINAL',
      sourceUrl: null,
      attribution: 'PrepPilot',
      licence: 'Own work',
      verifiedOn: '2026-01-31',
      priority: 'EXTRA',
      status: 'DRAFT',
    },
  }],
  null, 2,
);

/** The questions in the text, or what is wrong with it. */
function read(text: string): unknown[] | string {
  let parsed: unknown;
  try {
    parsed = JSON.parse(text);
  } catch (error) {
    return `This is not valid JSON. ${error instanceof Error ? error.message : ''}`;
  }
  if (!Array.isArray(parsed) || parsed.length === 0) return 'Give a list of questions, as in the example.';
  if (parsed.length > MOST_AT_ONCE) return `Import at most ${MOST_AT_ONCE} questions at once. This has ${parsed.length}.`;
  return parsed;
}

/** Turns "questions[1].question.title" into "Question 2, title". */
function place({ field, message }: FieldError): string {
  const [, index, name] = /^questions\[(\d+)\]\.(?:question\.)?(.+)$/.exec(field) ?? [];
  return index ? `Question ${Number(index) + 1}, ${name}: ${message}` : message;
}

export function ImportPage() {
  const send = useImportQuestions();
  const navigate = useNavigate();
  const [text, setText] = useState('');
  const [problem, setProblem] = useState<string>();

  function submit(event: FormEvent) {
    event.preventDefault();
    const questions = read(text);
    if (typeof questions === 'string') {
      setProblem(questions);
      return;
    }
    setProblem(undefined);
    send.mutate(questions, {
      onSuccess: ({ imported }) =>
        void navigate('/admin/questions', { state: { saved: `Added ${imported} ${imported === 1 ? 'question' : 'questions'}.` } }),
    });
  }

  function change(next: string) {
    setText(next);
    setProblem(undefined);
    send.reset();
  }

  const details = send.error instanceof ApiError ? send.error.fieldErrors : [];
  return (
    <>
      <h1>Import questions</h1>
      <form className="setup" onSubmit={submit}>
        <p>Add up to {MOST_AT_ONCE} new questions at once. If one of them has a problem, none are added.</p>
        <details className="example">
          <summary>See the format</summary>
          <pre tabIndex={0}>{EXAMPLE}</pre>
        </details>
        <div className="field">
          <label htmlFor="file">Choose a JSON file</label>
          <input
            id="file" type="file" accept=".json,application/json"
            onChange={(e) => void e.target.files?.[0]?.text().then(change)}
          />
        </div>
        <TextArea id="json" label="Or paste the JSON" className="code" rows={12} required spellCheck={false} value={text} onChange={(e) => change(e.target.value)} error={problem} />
        {send.error && (
          <div className="alert" role="alert">
            <p>{send.error.message}</p>
            {details.length > 0 && <ul>{details.map((detail) => <li key={detail.field + detail.message}>{place(detail)}</li>)}</ul>}
          </div>
        )}
        <button className="button" disabled={send.isPending}>{send.isPending ? 'Adding…' : 'Add the questions'}</button>
      </form>
    </>
  );
}
