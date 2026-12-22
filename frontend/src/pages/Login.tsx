import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useLogin } from '../auth/account';
import { AuthLayout } from '../components/AuthLayout';
import { Field } from '../components/Field';

export function Login() {
  const login = useLogin();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    login.mutate({ email: String(form.get('email')), password: String(form.get('password')) });
  }

  return (
    <AuthLayout title="Welcome back">
      <form onSubmit={submit}>
        {login.error && <p className="alert" role="alert">{login.error.message}</p>}
        <Field id="email" label="Email" type="email" autoComplete="email" required />
        <Field id="password" label="Password" type="password" autoComplete="current-password" required />
        <button className="button" disabled={login.isPending}>
          {login.isPending ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
      <p><Link to="/forgot-password">Forgot your password?</Link></p>
      <p>
        New here? <Link to="/register">Create your account</Link>
      </p>
    </AuthLayout>
  );
}
