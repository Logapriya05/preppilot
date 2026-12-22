import { Link } from 'react-router-dom';

export function NotFound() {
  return (
    <main className="notice">
      <h1>This page doesn’t exist</h1>
      <Link className="button" to="/">
        Go to the start page
      </Link>
    </main>
  );
}
