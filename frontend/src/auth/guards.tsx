import { Navigate, Outlet } from 'react-router-dom';
import { NotFound } from '../pages/NotFound';
import { useAccount } from './account';

function Checking() {
  return (
    <main className="notice" role="status">
      Checking your account…
    </main>
  );
}

export function RequireAccount() {
  const account = useAccount();
  if (account.isPending) return <Checking />;
  if (account.isError) {
    return (
      <main className="notice" role="alert">
        <p>{account.error.message}</p>
        <button className="button" onClick={() => void account.refetch()}>
          Try again
        </button>
      </main>
    );
  }
  return account.data ? <Outlet /> : <Navigate to="/login" replace />;
}

/** Goes inside RequireAccount. The server checks the role again on every request. */
export function RequireAdmin() {
  return useAccount().data?.role === 'ADMIN' ? <Outlet /> : <NotFound />;
}

/** Sends someone who is already signed in straight to their home page. */
export function GuestOnly() {
  const account = useAccount();
  if (account.isPending) return <Checking />;
  return account.data ? <Navigate to="/home" replace /> : <Outlet />;
}
