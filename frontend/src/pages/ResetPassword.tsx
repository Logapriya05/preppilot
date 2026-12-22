import { type FormEvent, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { fieldError } from '../api/client';
import { useResetPassword } from '../auth/account';
import { AuthLayout } from '../components/AuthLayout';
import { Field } from '../components/Field';

export function ResetPassword() {
  const [token] = useState(() => window.location.hash.slice(1));
  const reset = useResetPassword();

  // Take the token out of the address bar and the browser history.
  useEffect(() => window.history.replaceState(window.history.state, '', window.location.pathname), []);

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    reset.mutate({ token, password: String(new FormData(event.currentTarget).get('password')) });
  }

  if (reset.isSuccess) {
    return (
      <AuthLayout title="Password changed">
        <p role="status">You’ve been signed out everywhere. Use your new password to sign in.</p>
        <p><Link className="button" to="/login">Sign in</Link></p>
      </AuthLayout>
    );
  }
  if (!token) {
    return (
      <AuthLayout title="This link is incomplete">
        <p>Open the link from your email again, or <Link to="/forgot-password">ask for a new one</Link>.</p>
      </AuthLayout>
    );
  }
  return (
    <AuthLayout title="Choose a new password">
      <form onSubmit={submit}>
        {reset.error && <p className="alert" role="alert">{reset.error.message}</p>}
        <Field id="password" label="New password" type="password" autoComplete="new-password" minLength={10} maxLength={72} required hint="At least 10 characters." error={fieldError(reset.error, 'password')} />
        <button className="button" disabled={reset.isPending}>{reset.isPending ? 'Saving…' : 'Change password'}</button>
      </form>
      <p><Link to="/forgot-password">Ask for a new link</Link></p>
    </AuthLayout>
  );
}
