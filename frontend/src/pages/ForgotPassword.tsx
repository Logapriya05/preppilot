import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useForgotPassword } from '../auth/account';
import { AuthLayout } from '../components/AuthLayout';
import { Field } from '../components/Field';

export function ForgotPassword() {
  const forgot = useForgotPassword();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    forgot.mutate(String(new FormData(event.currentTarget).get('email')));
  }

  if (forgot.isSuccess) {
    return (
      <AuthLayout title="Check your email">
        <p role="status">
          If {forgot.variables} has an account, a link to choose a new password is on its way. It works for 30
          minutes.
        </p>
        <p><Link to="/login">Back to sign in</Link></p>
      </AuthLayout>
    );
  }
  return (
    <AuthLayout title="Reset your password">
      <form onSubmit={submit}>
        {forgot.error && <p className="alert" role="alert">{forgot.error.message}</p>}
        <Field id="email" label="Email" type="email" autoComplete="email" required hint="We’ll send you a link to choose a new one." />
        <button className="button" disabled={forgot.isPending}>{forgot.isPending ? 'Sending…' : 'Send the link'}</button>
      </form>
      <p><Link to="/login">Back to sign in</Link></p>
    </AuthLayout>
  );
}
