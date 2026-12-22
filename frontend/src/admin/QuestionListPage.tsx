import { useDeferredValue, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY, type Difficulty } from '../questions/catalog';
import { STATUS, type Status, useAdminQuestions, useAdminTopics } from './admin';

/** A link can break or a page can change, so sources deserve a fresh look about twice a year. */
const RECHECK_DAYS = 180;
const recheckDate = () => new Date(Date.now() - RECHECK_DAYS * 864e5).toISOString().slice(0, 10);

export function QuestionListPage() {
  // The filters live in the address, so they are still there after editing a question.
  const [params, setParams] = useSearchParams();
  const [search, setSearch] = useState(params.get('search') ?? '');
  const topics = useAdminTopics();
  const questions = useAdminQuestions(useDeferredValue(params.toString()));
  const names = new Map(topics.data?.map((topic) => [topic.id, topic.name]));
  const page = Number(params.get('page') ?? 0);

  function change(name: string, value: string) {
    setParams((current) => {
      const next = new URLSearchParams(current);
      if (name !== 'page') next.delete('page');
      if (value) next.set(name, value);
      else next.delete(name);
      return next;
    }, { replace: true });
  }

  return (
    <>
      <div className="title-row">
        <h1>Manage questions</h1>
        <Link className="button" to={{ pathname: 'new', search: params.toString() }}>Add a question</Link>
      </div>
      <div className="filters four">
        <div className="field">
          <label htmlFor="search">Search titles</label>
          <input id="search" type="search" maxLength={100} value={search} onChange={(e) => { setSearch(e.target.value); change('search', e.target.value); }} />
        </div>
        <div className="field">
          <label htmlFor="topic">Topic</label>
          <select id="topic" value={params.get('topic') ?? ''} onChange={(e) => change('topic', e.target.value)}>
            <option value="">All topics</option>
            {topics.data?.map((topic) => <option key={topic.id} value={topic.id}>{topic.name}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="difficulty">Difficulty</label>
          <select id="difficulty" value={params.get('difficulty') ?? ''} onChange={(e) => change('difficulty', e.target.value)}>
            <option value="">Any</option>
            {(Object.keys(DIFFICULTY) as Difficulty[]).map((key) => <option key={key} value={key}>{DIFFICULTY[key]}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="status">Status</label>
          <select id="status" value={params.get('status') ?? ''} onChange={(e) => change('status', e.target.value)}>
            <option value="">Any</option>
            {(Object.keys(STATUS) as Status[]).map((key) => <option key={key} value={key}>{STATUS[key]}</option>)}
          </select>
        </div>
      </div>
      <label className="check">
        <input type="checkbox" checked={params.has('checkedBefore')} onChange={(e) => change('checkedBefore', e.target.checked ? recheckDate() : '')} />
        Only sources not checked for six months
      </label>
      <Loaded query={questions}>
        {(result) =>
          result.items.length === 0 ? (
            <p>No questions match these filters.</p>
          ) : (
            <>
              <ul className="rows">
                {result.items.map((question) => (
                  <li key={question.id}>
                    <div>
                      <h2><Link to={{ pathname: question.id, search: params.toString() }}>{question.title}</Link></h2>
                      <span>{question.topicIds.map((id) => names.get(id) ?? id).join(', ')}</span>
                    </div>
                    <span>{question.sourceType === 'ORIGINAL' ? 'Our own' : 'External'}, checked {new Date(question.verifiedOn).toLocaleDateString('en-GB', { dateStyle: 'medium', timeZone: 'UTC' })}</span>
                    <b className={`level ${question.difficulty.toLowerCase()}`}>{DIFFICULTY[question.difficulty]}</b>
                    <span>{STATUS[question.status]}</span>
                  </li>
                ))}
              </ul>
              <nav className="pager" aria-label="Pages">
                <button className="link" disabled={page === 0} onClick={() => change('page', page > 1 ? String(page - 1) : '')}>Previous</button>
                <span>Page {result.page + 1} of {result.totalPages}, {result.totalItems} {result.totalItems === 1 ? 'question' : 'questions'}</span>
                <button className="link" disabled={page + 1 >= result.totalPages} onClick={() => change('page', String(page + 1))}>Next</button>
              </nav>
            </>
          )
        }
      </Loaded>
    </>
  );
}
