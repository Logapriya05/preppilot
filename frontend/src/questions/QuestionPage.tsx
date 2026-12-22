import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY, type QuestionDetail, useQuestion } from './catalog';

function Hints({ hints }: { hints: string[] }) {
  const [shown, setShown] = useState(0);
  if (hints.length === 0) return null;
  return (
    <section className="hints">
      <h2>Hints</h2>
      {shown > 0 && <ol>{hints.slice(0, shown).map((hint) => <li key={hint}>{hint}</li>)}</ol>}
      {shown < hints.length ? (
        <button className="button quiet" onClick={() => setShown(shown + 1)}>
          {shown === 0 ? 'Show the first hint' : `Show hint ${shown + 1} of ${hints.length}`}
        </button>
      ) : (
        <p>That was the last hint.</p>
      )}
    </section>
  );
}

function Question({ question }: { question: QuestionDetail }) {
  const { content } = question;
  return (
    <article className="question">
      <h1>{content.title}</h1>
      <p className="facts">
        <b className={`level ${content.difficulty.toLowerCase()}`}>{DIFFICULTY[content.difficulty]}</b>
        <span>About {content.estimatedMinutes} minutes</span>
        <span>{content.pattern}</span>
      </p>
      <p className="statement">{content.statement}</p>
      {content.sourceUrl && (
        <p><a href={content.sourceUrl} target="_blank" rel="noreferrer">Open the original question</a></p>
      )}
      <Hints hints={content.hints} />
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
