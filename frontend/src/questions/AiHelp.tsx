import { useState } from 'react';
import { Answers } from '../components/Answers';
import { LEVELS, useAiComplexity, useAiExplanation, useAiHint, useAiStatus } from './ai';

/** Matches the server's limit. */
const LONGEST_CODE = 6000;

interface Props {
  questionId: string;
  pattern: string;
  hintsSeen: number;
  onHint: () => void;
  onSolution: () => void;
}

/** Optional help from the AI. The page works the same without it, so nothing shows when it is off. */
export function AiHelp({ questionId, pattern, hintsSeen, onHint, onSolution }: Props) {
  const status = useAiStatus();
  const hint = useAiHint();
  const explanation = useAiExplanation();
  const complexity = useAiComplexity();
  const [code, setCode] = useState('');
  const [hints, setHints] = useState<string[]>([]);
  const [solution, setSolution] = useState('');

  if (!status.data?.available) return null;

  const busy = hint.isPending || explanation.isPending || complexity.isPending;
  const error = hint.error ?? explanation.error ?? complexity.error;
  const clearErrors = () => [hint, explanation, complexity].forEach((call) => call.isError && call.reset());

  function askHint(fullSolution: boolean) {
    clearErrors();
    hint.mutate(
      { questionId, hintsSeen, earlierHints: hints.slice(-10), code: code.trim() || undefined, fullSolution },
      {
        onSuccess: ({ text }) => {
          if (fullSolution) {
            setSolution(text);
            onSolution();
          } else {
            setHints((earlier) => [...earlier, text]);
            onHint();
          }
        },
      },
    );
  }

  return (
    <section className="ai">
      <h2>AI help</h2>
      <p className="ai-note">
        An AI writes these answers and they can be wrong. It gets this question and any code you add here, so leave out
        anything private. It never changes your plan.
      </p>

      <Answers
        question={`Explain “${pattern}”`} options={LEVELS} disabled={busy}
        onAnswer={(level) => {
          clearErrors();
          explanation.mutate({ questionId, level });
        }}
      />
      {explanation.data && (
        <div className="ai-answer" role="status">
          <p>{explanation.data.summary}</p>
          <h3>How it works</h3>
          <p>{explanation.data.howItWorks}</p>
          <h3>Example</h3>
          <p>{explanation.data.example}</p>
          <h3>Common mistake</h3>
          <p>{explanation.data.commonMistake}</p>
        </div>
      )}

      <div className="field">
        <label htmlFor="ai-code">Your code so far (optional for a hint)</label>
        <textarea
          id="ai-code" className="code" rows={6} maxLength={LONGEST_CODE} spellCheck={false} value={code}
          onChange={(event) => setCode(event.target.value)}
        />
      </div>
      <div className="ai-buttons">
        <button className="button" disabled={busy} onClick={() => askHint(false)}>Give me a hint</button>
        <button
          className="button quiet" disabled={busy || !code.trim()}
          onClick={() => {
            clearErrors();
            complexity.mutate({ questionId, code: code.trim() });
          }}
        >
          Check my complexity
        </button>
        {!solution && (
          <button className="link" disabled={busy} onClick={() => askHint(true)}>Show the full solution</button>
        )}
      </div>

      {busy && <p role="status">Thinking. This can take half a minute.</p>}
      {error && <p className="alert" role="alert">{error.message}</p>}
      {hints.length > 0 && (
        <div className="ai-answer" role="status">
          <h3>Hints from the AI</h3>
          <ol>{hints.map((text, index) => <li key={index}>{text}</li>)}</ol>
        </div>
      )}
      {complexity.data && (
        <div className="ai-answer" role="status">
          <h3>Time {complexity.data.time}, space {complexity.data.space}</h3>
          <p>{complexity.data.reason}</p>
          <p>{complexity.data.improvement}</p>
        </div>
      )}
      {solution && (
        <div className="ai-answer" role="status">
          <h3>Full solution from the AI</h3>
          <pre>{solution}</pre>
        </div>
      )}
    </section>
  );
}
