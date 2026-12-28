import { useDeferredValue, useState } from 'react';
import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { DIFFICULTY, type Difficulty, PRIORITY, type Priority, type Topic, useQuestions, useTopics } from './catalog';

function Library({ topics }: { topics: Topic[] }) {
  const [topic, setTopic] = useState('');
  const [difficulty, setDifficulty] = useState('');
  const [priority, setPriority] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const questions = useQuestions({ topic, difficulty, priority, search: useDeferredValue(search.trim()), page });
  const names = new Map(topics.map((item) => [item.id, item.name]));

  return (
    <>
      <div className="filters four">
        <div className="field">
          <label htmlFor="search">Search titles</label>
          <input id="search" type="search" maxLength={100} value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} />
        </div>
        <div className="field">
          <label htmlFor="topic">Topic</label>
          <select id="topic" value={topic} onChange={(e) => { setTopic(e.target.value); setPage(0); }}>
            <option value="">All topics</option>
            {topics.map((item) => <option key={item.id} value={item.id}>{item.name}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="difficulty">Difficulty</label>
          <select id="difficulty" value={difficulty} onChange={(e) => { setDifficulty(e.target.value); setPage(0); }}>
            <option value="">Any</option>
            {(Object.keys(DIFFICULTY) as Difficulty[]).map((key) => <option key={key} value={key}>{DIFFICULTY[key]}</option>)}
          </select>
        </div>
        <div className="field">
          <label htmlFor="priority">Priority</label>
          <select id="priority" value={priority} onChange={(e) => { setPriority(e.target.value); setPage(0); }}>
            <option value="">Any</option>
            {(Object.keys(PRIORITY) as Priority[]).map((key) => <option key={key} value={key}>{PRIORITY[key]}</option>)}
          </select>
        </div>
      </div>
      <Loaded query={questions}>
        {(result) =>
          result.items.length === 0 ? (
            <p>No questions match. Try a different topic or a shorter search.</p>
          ) : (
            <>
              <ul className="rows">
                {result.items.map((question) => (
                  <li key={question.id}>
                    <div>
                      <h2><Link to={`/questions/${question.id}`}>{question.title}</Link></h2>
                      <span>{question.topicIds.map((id) => names.get(id) ?? id).join(', ')}</span>
                    </div>
                    <span>{PRIORITY[question.priority]}<br />{question.pattern}</span>
                    <b className={`level ${question.difficulty.toLowerCase()}`}>{DIFFICULTY[question.difficulty]}</b>
                    <span>{question.estimatedMinutes} min</span>
                  </li>
                ))}
              </ul>
              <nav className="pager" aria-label="Pages">
                <button className="link" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
                <span>Page {result.page + 1} of {result.totalPages}, {result.totalItems} {result.totalItems === 1 ? 'question' : 'questions'}</span>
                <button className="link" disabled={page + 1 >= result.totalPages} onClick={() => setPage(page + 1)}>Next</button>
              </nav>
            </>
          )
        }
      </Loaded>
    </>
  );
}

export function QuestionsPage() {
  const topics = useTopics();
  return (
    <>
      <h1>Questions</h1>
      <Loaded query={topics}>{(data) => <Library topics={data} />}</Loaded>
    </>
  );
}
