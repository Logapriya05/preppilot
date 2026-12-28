import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { AiHelp } from './AiHelp';
import { ResultForm } from './ResultForm';
import { MISTAKES, outcomeLabel, useQuestionAttempts } from './results';
import { clock } from './timer';
import { DIFFICULTY, PRIORITY, type QuestionDetail, useQuestion } from './catalog';

/** The most the server records for one attempt. */
const MOST_HINTS = 20;

function Hints({ hints, shown, onShow }: { hints: string[]; shown: number; onShow: () => void }) {
  if (hints.length === 0) return null;
  return (
    <section className="hints">
      <h2>Hints</h2>
      {shown > 0 && <ol>{hints.slice(0, shown).map((hint) => <li key={hint}>{hint}</li>)}</ol>}
      {shown < hints.length ? (
        <button className="button quiet" onClick={onShow}>
          {shown === 0 ? 'Show the first hint' : `Show hint ${shown + 1} of ${hints.length}`}
        </button>
      ) : (
        <p>That was the last hint.</p>
      )}
    </section>
  );
}

function Attempts({ questionId }: { questionId: string }) {
  const attempts = useQuestionAttempts(questionId);
  return (
    <Loaded query={attempts}>
      {(list) =>
        list.length > 0 && (
          <section className="attempts">
            <h2>Your attempts</h2>
            <ul>
              {list.map((attempt) => (
                <li key={attempt.id}>
                  <b>{outcomeLabel(attempt.outcome)}</b>
                  <span>{new Date(attempt.attemptedAt).toLocaleDateString('en-GB', { dateStyle: 'medium' })}</span>
                  <span>{attempt.elapsedSeconds ? clock(attempt.elapsedSeconds) : 'Not timed'}</span>
                  {(attempt.mistake || attempt.note) && (
                    <p>{[attempt.mistake && MISTAKES[attempt.mistake], attempt.note].filter(Boolean).join('. ')}</p>
                  )}
                </li>
              ))}
            </ul>
          </section>
        )
      }
    </Loaded>
  );
}

function linkText(external: boolean, url: string) {
  const onLeetCode = url.startsWith('https://leetcode.com/');
  if (external) return onLeetCode ? 'Solve it on LeetCode' : 'Open the original question';
  return onLeetCode ? 'Practise a similar problem on LeetCode' : 'Practise a similar problem';
}

function Question({ question }: { question: QuestionDetail }) {
  const { content } = question;
  const [hints, setHints] = useState(0);
  const [aiHints, setAiHints] = useState(0);
  const [solutionSeen, setSolutionSeen] = useState(false);
  return (
    <article className="question">
      <h1>{content.title}</h1>
      <p className="facts">
        <b className={`level ${content.difficulty.toLowerCase()}`}>{DIFFICULTY[content.difficulty]}</b>
        <span>About {content.estimatedMinutes} minutes</span>
        <span>{content.pattern}</span>
        <span>{PRIORITY[content.priority]}</span>
      </p>
      <p className="statement">{content.statement}</p>
      {content.inputLimits && (
        <>
          <h2>Limits</h2>
          <p className="statement">{content.inputLimits}</p>
        </>
      )}
      {content.prerequisiteQuestionId && (
        <p>This one builds on <Link to={`/questions/${content.prerequisiteQuestionId}`}>an earlier question</Link>.</p>
      )}
      {content.sourceUrl && (
        <p>
          <a href={content.sourceUrl} target="_blank" rel="noreferrer">
            {linkText(content.sourceType === 'EXTERNAL', content.sourceUrl)}
          </a>
        </p>
      )}
      <Hints hints={content.hints} shown={hints} onShow={() => setHints(hints + 1)} />
      {content.editorialUrl && (
        <p>
          <a href={content.editorialUrl} target="_blank" rel="noreferrer" onClick={() => setSolutionSeen(true)}>
            Read a full explanation
          </a>{' '}
          (counts as seeing the solution)
        </p>
      )}
      <AiHelp
        questionId={question.id} pattern={content.pattern} hintsSeen={hints}
        onHint={() => setAiHints((count) => count + 1)} onSolution={() => setSolutionSeen(true)}
      />
      <ResultForm questionId={question.id} hintsUsed={Math.min(hints + aiHints, MOST_HINTS)} solutionSeen={solutionSeen} />
      <Attempts questionId={question.id} />
      <small>{content.attribution}</small>
    </article>
  );
}

export function QuestionPage() {
  const { id = '' } = useParams();
  const question = useQuestion(id);
  return (
    <>
      <Link className="back" to="/questions">All questions</Link>
      <Loaded query={question}>{(data) => <Question key={data.id} question={data} />}</Loaded>
    </>
  );
}
