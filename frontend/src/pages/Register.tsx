import type { FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { ApiError } from '../api/client';
import { useRegister } from '../auth/account';
import { AuthLayout } from '../components/AuthLayout';
import { Field } from '../components/Field';

export function Register() {
  const register = useRegister();
  const fieldErrors = register.error instanceof ApiError ? register.error.fieldErrors : [];
  const errorFor = (field: string) => fieldErrors.find((e) => e.field === field)?.message;

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    register.mutate({
      displayName: String(form.get('displayName')),
      email: String(form.get('email')),
      password: String(form.get('password')),
    });
  }

  return (
    <AuthLayout title="Create your account">
      <form onSubmit={submit}>
        {register.error && <p className="alert" role="alert">{register.error.message}</p>}
        <Field id="displayName" label="Name" autoComplete="name" maxLength={80} required error={errorFor('displayName')} />
        <Field id="email" label="Email" type="email" autoComplete="email" required error={errorFor('email')} />
        <Field
          id="password" label="Password" type="password" autoComplete="new-password"
          minLength={10} maxLength={72} required hint="At least 10 characters." error={errorFor('password')}
        />
        <button className="button" disabled={register.isPending}>
          {register.isPending ? 'Creating your account…' : 'Create account'}
        </button>
      </form>
      <p>
        Already have an account? <Link to="/login">Sign in</Link>
      </p>
    </AuthLayout>
  );
}
