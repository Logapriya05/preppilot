import { NavLink, Outlet } from 'react-router-dom';
import { useAccount, useLogout } from '../auth/account';
import { Logo } from './Logo';

export function AppLayout() {
  const logout = useLogout();
  const account = useAccount();
  return (
    <>
      <header className="bar app-bar">
        <Logo to="/home" />
        <nav aria-label="Main">
          <NavLink to="/home">Home</NavLink>
          <NavLink to="/plan">Plan</NavLink>
          <NavLink to="/revision">Revision</NavLink>
          <NavLink to="/questions">Questions</NavLink>
          <NavLink to="/tests">Tests</NavLink>
          <NavLink to="/progress">Progress</NavLink>
          <NavLink to="/setup">Setup</NavLink>
          <NavLink to="/account">Account</NavLink>
          {account.data?.role === 'ADMIN' && <NavLink to="/admin">Admin</NavLink>}
          <button className="link" onClick={() => logout.mutate()} disabled={logout.isPending}>
            Sign out
          </button>
        </nav>
      </header>
      <main className="page">
        {logout.error && <p className="alert" role="alert">{logout.error.message}</p>}
        <Outlet />
      </main>
    </>
  );
}
