import { type FormEvent, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import { Choice } from '../components/Choice';
import { Field, TextArea } from '../components/Field';
import { Loaded } from '../components/Loaded';
import { type Difficulty, PRIORITY, type Priority } from '../questions/catalog';
import { type AdminQuestion, type AdminTopic, entryError, type Status, useAdminQuestion, useAdminTopics, useSaveQuestion, utcToday } from './admin';
import { NameAndId } from './NameAndId';
import { TopicChecks } from './TopicChecks';

const MOST_HINTS = 6;

function QuestionForm({ topics, saved }: { topics: AdminTopic[]; saved?: AdminQuestion }) {
  const save = useSaveQuestion(saved);
  const navigate = useNavigate();
  const { search } = useLocation();
  const content = saved?.content;
  const [mainTopic, setMainTopic] = useState(content?.topicIds[0] ?? '');
  const [hintCount, setHintCount] = useState(Math.max(1, content?.hints.length ?? 0));
  const [sourceType, setSourceType] = useState<string>(content?.sourceType ?? 'ORIGINAL');
  const [priority, setPriority] = useState<string>(content?.priority ?? 'EXTRA');
  const [sourceUrl, setSourceUrl] = useState(content?.sourceUrl ?? '');
  const [verifiedOn, setVerifiedOn] = useState(content?.verifiedOn ?? utcToday());
  const error = (field: string) => entryError(save.error, field);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    const text = (name: string) => String(form.get(name) ?? '').trim();
    const status = text('status') as Status;
    save.mutate(
      {
        id: text('id'),
        question: {
          title: text('title'),
          statement: text('statement'),
          difficulty: text('difficulty') as Difficulty,
          topicIds: [mainTopic, ...form.getAll('otherTopics').map(String)],
          pattern: text('pattern'),
          hints: form.getAll('hint').map((hint) => String(hint).trim()).filter(Boolean),
          estimatedMinutes: Number(text('estimatedMinutes')),
          reviewMinutes: Number(text('reviewMinutes')),
          sourceType: sourceType as 'ORIGINAL' | 'EXTERNAL',
          sourceUrl: sourceUrl.trim() || null,
          attribution: text('attribution'),
          licence: text('licence'),
          verifiedOn,
          inputLimits: text('inputLimits') || null,
          editorialUrl: text('editorialUrl') || null,
          prerequisiteQuestionId: text('prerequisiteQuestionId') || null,
          priority: priority as Priority,
          status,
        },
      },
      {
        onSuccess: ({ content: { title } }) =>
          void navigate({ pathname: '/admin/questions', search }, { state: { saved: `Saved “${title}”.` } }),
      },
    );
  }

  return (
    <form className="setup" onSubmit={submit}>
      {saved ? (
        <Field id="title" label="Title" required maxLength={120} defaultValue={content?.title} error={error('title')} />
      ) : (
        <NameAndId name="title" label="Title" maxLength={120} maxIdLength={80} error={save.error} />
      )}
      <TextArea id="statement" label="Statement" required maxLength={4000} rows={8} defaultValue={content?.statement} error={error('statement')} />
      <TextArea id="inputLimits" label="Limits of the input (optional)" maxLength={1000} rows={2} defaultValue={content?.inputLimits ?? ''} error={error('inputLimits')} />
      <Choice
        name="difficulty" legend="Difficulty" value={content?.difficulty ?? 'EASY'}
        options={[{ value: 'EASY', label: 'Easy' }, { value: 'MEDIUM', label: 'Medium' }, { value: 'HARD', label: 'Hard' }]}
      />
      <div className="pair">
        <div className="field">
          <label htmlFor="mainTopic">Main topic</label>
          <select id="mainTopic" required value={mainTopic} onChange={(e) => setMainTopic(e.target.value)}>
            <option value="">Choose a topic</option>
            {topics.map((topic) => <option key={topic.id} value={topic.id}>{topic.name}</option>)}
          </select>
        </div>
        <Field id="pattern" label="Pattern" required maxLength={80} defaultValue={content?.pattern} hint="For example, “Sliding window”." error={error('pattern')} />
      </div>
      <TopicChecks
        name="otherTopics" legend="Other topics it practises" hint="Up to four, or none."
        topics={topics.filter((topic) => topic.id !== mainTopic)} chosen={content?.topicIds ?? []} error={error('topicIds')}
      />
      <fieldset className="hint-fields">
        <legend>Hints</legend>
        <p>Shown one at a time, from vague to specific. Clear a hint to remove it.</p>
        {Array.from({ length: hintCount }, (_, index) => (
          <textarea key={index} name="hint" rows={2} maxLength={500} aria-label={`Hint ${index + 1}`} defaultValue={content?.hints[index]} />
        ))}
        {hintCount < MOST_HINTS && <button type="button" className="link" onClick={() => setHintCount(hintCount + 1)}>Add another hint</button>}
      </fieldset>
      <div className="pair">
        <Field id="estimatedMinutes" label="Minutes to solve" type="number" required min={5} max={240} defaultValue={content?.estimatedMinutes ?? 30} error={error('estimatedMinutes')} />
        <Field id="reviewMinutes" label="Minutes to revise" type="number" required min={1} max={120} defaultValue={content?.reviewMinutes ?? 10} error={error('reviewMinutes')} />
      </div>
      <Choice
        name="priority" legend="How much does it matter?" value={priority} onChange={setPriority}
        options={[
          { value: 'MUST', label: PRIORITY.MUST, note: 'In every plan and in timed tests' },
          { value: 'SHOULD', label: PRIORITY.SHOULD, note: 'In plans that have time for it' },
          { value: 'EXTRA', label: PRIORITY.EXTRA, note: 'Only when someone picks it' },
        ]}
      />
      <Choice
        name="sourceType" legend="Where is it from?" value={sourceType} onChange={setSourceType}
        options={[
          { value: 'ORIGINAL', label: 'Our own', note: 'Written for PrepPilot' },
          { value: 'EXTERNAL', label: 'External', note: 'Describe it in your own words and link to it' },
        ]}
      />
      <Field
        id="sourceUrl" label={sourceType === 'EXTERNAL' ? 'Source address' : 'Similar problem elsewhere (optional)'} type="url" pattern="https://.*"
        title="An address that starts with https://" required={sourceType === 'EXTERNAL'} maxLength={500} placeholder="https://"
        value={sourceUrl} onChange={(e) => setSourceUrl(e.target.value)} error={error('sourceUrl') ?? error('sourceGiven')}
      />
      <div className="pair">
        <Field id="attribution" label="Made by" required maxLength={200} defaultValue={content?.attribution ?? 'PrepPilot'} error={error('attribution')} />
        <Field id="licence" label="Permission to use it" required maxLength={200} defaultValue={content?.licence} hint="For example, “Own work” or “Link only”." error={error('licence')} />
      </div>
      <div className="pair">
        <Field
          id="editorialUrl" label="Address of an explanation (optional)" type="url" pattern="https://.*" title="An address that starts with https://"
          maxLength={500} placeholder="https://" defaultValue={content?.editorialUrl ?? ''} error={error('editorialUrl')}
        />
        <Field
          id="prerequisiteQuestionId" label="Question to do first (optional)" maxLength={80} defaultValue={content?.prerequisiteQuestionId ?? ''}
          hint="Its ID, which is the last part of its address." error={error('prerequisiteQuestionId')}
        />
      </div>
      <div className="source-check">
        <Field
          id="verifiedOn" label="Source last checked" type="date" required max={utcToday()} value={verifiedOn}
          onChange={(e) => setVerifiedOn(e.target.value)} error={error('verifiedOn')}
        />
        <button type="button" className="button quiet" onClick={() => setVerifiedOn(utcToday())}>I checked it today</button>
        {/^https:\/\//.test(sourceUrl) && <a href={sourceUrl} target="_blank" rel="noreferrer">Open the source</a>}
      </div>
      <Choice
        name="status" legend="Who can see it?" value={saved?.status ?? 'DRAFT'}
        options={[
          { value: 'DRAFT', label: 'Draft', note: 'Only admins' },
          { value: 'ACTIVE', label: 'Live', note: 'Everyone, also new plans' },
          { value: 'ARCHIVED', label: 'Archived', note: 'Not used in new plans, but stays in old ones' },
        ]}
      />
      {save.error && <p className="alert" role="alert">{save.error.message}</p>}
      <div className="actions">
        <button className="button" disabled={save.isPending}>{save.isPending ? 'Saving…' : 'Save question'}</button>
        <Link to={{ pathname: '/admin/questions', search }}>Cancel</Link>
      </div>
    </form>
  );
}

function ExistingQuestion({ id, topics }: { id: string; topics: AdminTopic[] }) {
  const question = useAdminQuestion(id);
  return <Loaded query={question}>{(saved) => <QuestionForm topics={topics} saved={saved} />}</Loaded>;
}

export function QuestionEditorPage() {
  const { id } = useParams();
  const topics = useAdminTopics();
  return (
    <>
      <h1>{id ? 'Edit question' : 'Add a question'}</h1>
      <Loaded query={topics}>
        {(list) => (id ? <ExistingQuestion key={id} id={id} topics={list} /> : <QuestionForm topics={list} />)}
      </Loaded>
    </>
  );
}
