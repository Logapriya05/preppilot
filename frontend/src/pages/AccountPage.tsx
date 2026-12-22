import { type FormEvent, useState } from 'react';
import { fieldError } from '../api/client';
import { useAccount, useDeleteAccount, useRename } from '../auth/account';
import { Field } from '../components/Field';

function DeleteAccount() {
  const [asking, setAsking] = useState(false);
  const remove = useDeleteAccount();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    remove.mutate(String(new FormData(event.currentTarget).get('password')));
  }

  return (
    <section className="danger">
      <h2>Delete your account</h2>
      <p>This erases your account, goal, hours and preferences right away. It can’t be undone.</p>
      {asking ? (
        <form className="setup" onSubmit={submit}>
          {remove.error && <p className="alert" role="alert">{remove.error.message}</p>}
          <Field id="password" label="Enter your password to confirm" type="password" autoComplete="current-password" autoFocus required />
          <div className="actions">
            <button className="button" disabled={remove.isPending}>{remove.isPending ? 'Deleting…' : 'Delete everything'}</button>
            <button type="button" className="link" onClick={() => setAsking(false)}>Keep my account</button>
          </div>
        </form>
      ) : (
        <button className="button quiet" onClick={() => setAsking(true)}>Delete account</button>
      )}
    </section>
  );
}

export function AccountPage() {
  const account = useAccount();
  const rename = useRename();

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    rename.mutate(String(new FormData(event.currentTarget).get('displayName')));
  }

  return (
    <>
      <h1>Your account</h1>
      <p className="lead">Signed in as {account.data?.email}</p>
      <form className="setup" onSubmit={submit}>
        {rename.error && <p className="alert" role="alert">{rename.error.message}</p>}
        <Field id="displayName" label="Name" autoComplete="name" maxLength={80} required defaultValue={account.data?.displayName} error={fieldError(rename.error, 'displayName')} />
        <div className="actions">
          <button className="button" disabled={rename.isPending}>{rename.isPending ? 'Saving…' : 'Save name'}</button>
          {rename.isSuccess && <span role="status">Saved</span>}
        </div>
      </form>
      <DeleteAccount />
    </>
  );
}
