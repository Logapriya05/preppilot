import { useQuery } from '@tanstack/react-query';
import { type FormEvent, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api/client';
import { Answers } from '../components/Answers';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY, type Difficulty } from '../questions/catalog';
import { type Recall, RECALLS, useMoveRevision, useRecallItem } from '../questions/results';
import { longDate } from '../setup/format';

interface Review {
  id: string;
  questionId: string;
  questionTitle: string;
  difficulty: Difficulty;
  reviewMinutes: number;
  dueOn: string;
  result: Recall | null;
  closedAt: string | null;
}

const useQueue = () =>
  useQuery({
    queryKey: ['revision', 'due'],
    queryFn: () => api<{ today: string; items: Review[] }>('GET', '/revision/due'),
  });

const useHistory = () =>
  useQuery({ queryKey: ['revision', 'history'], queryFn: () => api<Review[]>('GET', '/revision/history') });

function MoveForm({ review, today, onClose }: { review: Review; today: string; onClose: () => void }) {
  const move = useMoveRevision();
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    move.mutate(
      { id: review.id, dueOn: form.get('dueOn') as string, reason: form.get('reason') as string },
      { onSuccess: onClose },
    );
  }
  return (
    <form onSubmit={submit}>
      <div className="field">
        <label htmlFor={`day-${review.id}`}>New day</label>
        <input id={`day-${review.id}`} name="dueOn" type="date" min={today} defaultValue={review.dueOn} required />
      </div>
      <div className="field">
        <label htmlFor={`why-${review.id}`}>Reason</label>
        <input id={`why-${review.id}`} name="reason" maxLength={200} required />
      </div>
      <button className="button" disabled={move.isPending}>Move</button>
      {move.error && <p className="alert" role="alert">{move.error.message}</p>}
    </form>
  );
}

function ReviewRow({ review, today }: { review: Review; today: string }) {
  const recall = useRecallItem();
  const [moving, setMoving] = useState(false);
  const due = review.dueOn <= today;
  return (
    <li>
      <div>
        <h3><Link to={`/questions/${review.questionId}`}>{review.questionTitle}</Link></h3>
        <p>
          {DIFFICULTY[review.difficulty]}, {review.reviewMinutes} min,{' '}
          {review.dueOn === today ? 'due today' : `${due ? 'was due' : 'due'} ${longDate(review.dueOn)}`}
        </p>
      </div>
      {due && (
        <Answers
          question="How well did you remember it?" options={RECALLS} disabled={recall.isPending}
          onAnswer={(value) => recall.mutate({ id: review.id, recall: value })}
        />
      )}
      <button className="link" aria-expanded={moving} onClick={() => setMoving(!moving)}>
        {moving ? 'Keep this day' : 'Move'}
      </button>
      {moving && <MoveForm review={review} today={today} onClose={() => setMoving(false)} />}
      {recall.error && <p className="alert" role="alert">{recall.error.message}</p>}
    </li>
  );
}

function Queue({ today, items }: { today: string; items: Review[] }) {
  const due = items.filter((review) => review.dueOn <= today);
  const later = items.filter((review) => review.dueOn > today);
  return (
    <>
      <section className="day">
        <h2>Due now</h2>
        {due.length > 0 ? (
          <ul className="reviews">{due.map((review) => <ReviewRow key={review.id} review={review} today={today} />)}</ul>
        ) : (
          <p>
            {items.length > 0
              ? 'Nothing to revise today.'
              : 'Your queue is empty. Record a result on any question and it will come back here.'}
          </p>
        )}
      </section>
      {later.length > 0 && (
        <section className="day">
          <h2>Coming up</h2>
          <ul className="reviews">{later.map((review) => <ReviewRow key={review.id} review={review} today={today} />)}</ul>
        </section>
      )}
    </>
  );
}

function History({ items }: { items: Review[] }) {
  if (items.length === 0) return null;
  return (
    <section className="day">
      <h2>Done</h2>
      <ul className="reviews">
        {items.map((review) => (
          <li key={review.id}>
            <h3><Link to={`/questions/${review.questionId}`}>{review.questionTitle}</Link></h3>
            <p>
              {RECALLS.find((option) => option.value === review.result)?.label},{' '}
              {review.closedAt && new Date(review.closedAt).toLocaleDateString('en-GB', { dateStyle: 'medium' })}
            </p>
          </li>
        ))}
      </ul>
    </section>
  );
}

export function RevisionPage() {
  const queue = useQueue();
  const history = useHistory();
  return (
    <>
      <h1>Revision</h1>
      <p className="lead">Try to recall the approach before you open the question. Good recall means a longer wait.</p>
      <Loaded query={queue}>{(data) => <Queue {...data} />}</Loaded>
      <Loaded query={history}>{(data) => <History items={data} />}</Loaded>
    </>
  );
}
