import { useAccount, useLogout } from '../auth/account';
import { Logo } from '../components/Logo';

export function Home() {
  const account = useAccount();
  const logout = useLogout();

  return (
    <>
      <header className="bar">
        <Logo to="/home" />
        <button className="link" onClick={() => logout.mutate()} disabled={logout.isPending}>
          Sign out
        </button>
      </header>
      <main className="home">
        {logout.error && <p className="alert" role="alert">{logout.error.message}</p>}
        <h1>Welcome, {account.data?.displayName}</h1>
        <p>Your account is ready. You don’t have a study plan yet.</p>
        <ol className="legs">
          <li className="done">
            <h2>Account</h2>
            <p>Created for {account.data?.email}</p>
          </li>
          <li>
            <h2>Goal and hours</h2>
            <p>Your interview date, free time and level. This step isn’t available yet.</p>
          </li>
          <li>
            <h2>First plan</h2>
            <p>A day-by-day schedule that fits the hours you have.</p>
          </li>
        </ol>
      </main>
    </>
  );
}
