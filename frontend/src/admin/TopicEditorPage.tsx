import type { FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { Choice } from '../components/Choice';
import { Field, TextArea } from '../components/Field';
import { Loaded } from '../components/Loaded';
import { type AdminTopic, entryError, useAdminTopics, useSaveTopic } from './admin';
import { NameAndId } from './NameAndId';
import { TopicChecks } from './TopicChecks';

function TopicForm({ topics, saved }: { topics: AdminTopic[]; saved?: AdminTopic }) {
  const save = useSaveTopic(saved);
  const navigate = useNavigate();
  const others = topics.filter((topic) => topic.id !== saved?.id);
  const error = (field: string) => entryError(save.error, field);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name) ?? '').trim();
    save.mutate(
      {
        id: text('id'),
        topic: {
          name: text('name'),
          description: text('description'),
          parentId: text('parentId') || null,
          learnMinutes: Number(text('learnMinutes')),
          position: Number(text('position')),
          active: text('active') === 'yes',
          prerequisites: form.getAll('prerequisites').map(String),
        },
      },
      { onSuccess: ({ name }) => void navigate('/admin/topics', { state: { saved: `Saved “${name}”.` } }) },
    );
  }

  return (
    <form className="setup" onSubmit={submit}>
      {saved ? (
        <Field id="name" label="Name" required maxLength={80} defaultValue={saved.name} error={error('name')} />
      ) : (
        <NameAndId name="name" label="Name" maxLength={80} maxIdLength={60} error={save.error} />
      )}
      <TextArea id="description" label="Description" required maxLength={500} rows={3} defaultValue={saved?.description} error={error('description')} />
      <div className="pair">
        <Field id="learnMinutes" label="Minutes to learn it" type="number" required min={5} max={240} defaultValue={saved?.learnMinutes ?? 60} error={error('learnMinutes')} />
        <Field
          id="position" label="Place in the list" type="number" required min={0} error={error('position')}
          defaultValue={saved?.position ?? Math.max(0, ...topics.map((topic) => topic.position)) + 1} hint="Lower numbers come first."
        />
      </div>
      <div className="field">
        <label htmlFor="parentId">Part of a larger topic (optional)</label>
        <select id="parentId" name="parentId" defaultValue={saved?.parentId ?? ''}>
          <option value="">No</option>
          {others.map((topic) => <option key={topic.id} value={topic.id}>{topic.name}</option>)}
        </select>
      </div>
      <TopicChecks
        name="prerequisites" legend="Study these first" hint="Plans place this topic after the ones you tick."
        topics={others} chosen={saved?.prerequisites ?? []} error={error('prerequisites')}
      />
      <Choice
        name="active" legend="Use this topic?" value={saved && !saved.active ? 'no' : 'yes'}
        options={[
          { value: 'yes', label: 'On', note: 'Everyone sees it, and new plans use it' },
          { value: 'no', label: 'Off', note: 'Hidden from lists and new plans' },
        ]}
      />
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <div className="actions">
        <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save topic'}</button>
        <Link to="/admin/topics">Cancel</Link>
      </div>
    </form>
  );
}

export function TopicEditorPage() {
  const { id } = useParams();
  const topics = useAdminTopics();
  return (
    <>
      <h1>{id ? 'Edit topic' : 'Add a topic'}</h1>
      <Loaded query={topics}>
        {(list) => {
          const saved = list.find((topic) => topic.id === id);
          return id && !saved ? <p>That topic does not exist.</p> : <TopicForm key={id} topics={list} saved={saved} />;
        }}
      </Loaded>
    </>
  );
}
