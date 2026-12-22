import type { AdminTopic } from './admin';

interface Props {
  name: string;
  legend: string;
  hint: string;
  topics: AdminTopic[];
  chosen: string[];
  error?: string;
}

export function TopicChecks({ name, legend, hint, topics, chosen, error }: Props) {
  return (
    <fieldset className="checks" aria-describedby={`${name}-note`}>
      <legend>{legend}</legend>
      <p id={`${name}-note`} className={error ? 'error' : undefined}>{error ?? hint}</p>
      <div>
        {topics.map((topic) => (
          <label key={topic.id}>
            <input type="checkbox" name={name} value={topic.id} defaultChecked={chosen.includes(topic.id)} />
            {topic.name}
          </label>
        ))}
      </div>
    </fieldset>
  );
}
