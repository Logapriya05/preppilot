import { Link } from 'react-router-dom';
import { Loaded } from '../components/Loaded';
import { useAdminTopics } from './admin';

export function TopicListPage() {
  const topics = useAdminTopics();
  return (
    <>
      <div className="title-row">
        <h1>Manage topics</h1>
        <Link className="button" to="new">Add a topic</Link>
      </div>
      <Loaded query={topics}>
        {(list) => {
          const names = new Map(list.map((topic) => [topic.id, topic.name]));
          return (
            <ul className="rows topics">
              {list.map((topic) => (
                <li key={topic.id}>
                  <h2><Link to={topic.id}>{topic.name}</Link></h2>
                  <span>
                    {topic.prerequisites.length === 0 ? 'Can be studied first' : `After ${topic.prerequisites.map((id) => names.get(id) ?? id).join(', ')}`}
                  </span>
                  <span>{topic.learnMinutes} min</span>
                  <span>{topic.active ? 'On' : 'Off'}</span>
                </li>
              ))}
            </ul>
          );
        }}
      </Loaded>
    </>
  );
}
