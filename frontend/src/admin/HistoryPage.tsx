import { useState } from 'react';
import { Loaded } from '../components/Loaded';
import { ACTIONS, useHistory } from './admin';

export function HistoryPage() {
  const [page, setPage] = useState(0);
  const history = useHistory(page);
  return (
    <>
      <h1>History</h1>
      <p className="lead">Who changed what. Accounts show as IDs, never as names or email addresses.</p>
      <Loaded query={history}>
        {({ items, totalPages }) => (
          <>
            <div className="scroll" tabIndex={0} role="region" aria-label="Changes, newest first">
              <table className="table wordy">
                <thead>
                  <tr>
                    <th scope="col">When</th>
                    <th scope="col">What</th>
                    <th scope="col">Which one</th>
                    <th scope="col">By</th>
                  </tr>
                </thead>
                <tbody>
                  {items.map((event, index) => (
                    <tr key={index}>
                      <th scope="row">{new Date(event.at).toLocaleString('en-GB', { dateStyle: 'medium', timeStyle: 'short' })}</th>
                      <td>{ACTIONS[event.action]}</td>
                      <td>{event.subject}</td>
                      <td>{event.actorId ?? 'A deleted account'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="actions">
              <button className="button quiet" disabled={page === 0} onClick={() => setPage(page - 1)}>Newer</button>
              <span>Page {page + 1} of {Math.max(1, totalPages)}</span>
              <button className="button quiet" disabled={page + 1 >= totalPages} onClick={() => setPage(page + 1)}>Older</button>
            </div>
          </>
        )}
      </Loaded>
    </>
  );
}
