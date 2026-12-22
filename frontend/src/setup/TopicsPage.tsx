import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { usePlan } from '../plan/plan';
import { type Topic, useTopics } from '../questions/catalog';
import { type Rating, type Ratings, useRatings, useSaveRatings } from './candidate';

const OPTIONS: { value: Rating | ''; label: string }[] = [
  { value: '', label: 'New to me' },
  { value: 'WEAK', label: 'Weak' },
  { value: 'COMFORTABLE', label: 'Comfortable' },
  { value: 'COMPLETED', label: 'Finished' },
];

function RatingsForm({ topics, saved }: { topics: Topic[]; saved: Ratings }) {
  const [ratings, setRatings] = useState(saved);
  const save = useSaveRatings();
  const plan = usePlan();
  const navigate = useNavigate();

  function rate(topic: string, value: string) {
    const others = Object.entries(ratings).filter(([id]) => id !== topic);
    setRatings(Object.fromEntries(value ? [...others, [topic, value as Rating]] : others));
  }

  return (
    <form
      className="setup wide"
      onSubmit={(event) => {
        event.preventDefault();
        save.mutate(ratings, { onSuccess: () => void navigate(plan.data ? '/home' : '/plan/new') });
      }}
    >
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      {topics.map((topic) => (
        <fieldset key={topic.id} className="rating">
          <legend>{topic.name}</legend>
          <p>{topic.description}</p>
          <div>
            {OPTIONS.map((option) => (
              <label key={option.value}>
                <input
                  type="radio" name={topic.id} checked={(ratings[topic.id] ?? '') === option.value}
                  onChange={() => rate(topic.id, option.value)}
                />
                <span>{option.label}</span>
              </label>
            ))}
          </div>
        </fieldset>
      ))}
      <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save topics'}</button>
    </form>
  );
}

export function TopicsPage() {
  const topics = useTopics();
  const ratings = useRatings();
  return (
    <>
      <h1>What do you already know?</h1>
      <p className="lead">
        Weak topics get more practice, comfortable ones get less, and finished ones are left out. This is only a
        starting point.
      </p>
      <p className="hint-line">Not sure? Save this, then <Link to="/tests">take a short test</Link> before you make your plan.</p>
      <Loaded query={topics}>
        {(list) => <Loaded query={ratings}>{(saved) => <RatingsForm topics={list} saved={saved} />}</Loaded>}
      </Loaded>
    </>
  );
}
