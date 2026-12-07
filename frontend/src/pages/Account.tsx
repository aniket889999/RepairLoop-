import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Card, ErrorBox, Field } from '../components/ui';
import { date } from '../lib/format';

export function Account() {
  const { user, changePassword, logoutEverywhere } = useAuth();
  const navigate = useNavigate();
  const [current, setCurrent] = useState('');
  const [next, setNext] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string>();
  const [fields, setFields] = useState<Record<string, string>>({});
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  if (!user) return null;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    setFields({});
    setDone(false);
    if (next !== confirm) {
      setFields({ confirm: 'The passwords do not match' });
      return;
    }
    setBusy(true);
    try {
      await changePassword(current, next);
      setCurrent('');
      setNext('');
      setConfirm('');
      setDone(true);
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof ApiError) setFields(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  };

  const signOutEverywhere = async () => {
    if (!confirm_('Sign out on every device, including this one?')) return;
    try {
      await logoutEverywhere();
      navigate('/login');
    } catch (err) {
      setError((err as Error).message);
    }
  };

  return (
    <div className="narrow">
      <h1>Account</h1>
      <Card title="Profile">
        <dl className="kv">
          <dt>Name</dt><dd>{user.fullName}</dd>
          <dt>Email</dt><dd>{user.email}</dd>
          <dt>Role</dt><dd>{user.role.toLowerCase()}</dd>
          <dt>Member since</dt><dd>{date(user.createdAt)}</dd>
        </dl>
      </Card>
      <Card title="Change password">
        <form onSubmit={submit} className="stack">
          <ErrorBox message={error} />
          {done && <div className="alert alert-success">Password changed. Other devices have been signed out.</div>}
          <Field label="Current password" error={fields.currentPassword}>
            <input type="password" required value={current} onChange={(e) => setCurrent(e.target.value)} autoComplete="current-password" />
          </Field>
          <Field label="New password" hint="8 to 72 characters" error={fields.newPassword}>
            <input type="password" required minLength={8} maxLength={72} value={next} onChange={(e) => setNext(e.target.value)} autoComplete="new-password" />
          </Field>
          <Field label="Confirm new password" error={fields.confirm}>
            <input type="password" required value={confirm} onChange={(e) => setConfirm(e.target.value)} autoComplete="new-password" />
          </Field>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : 'Change password'}</button>
        </form>
      </Card>
      <Card title="Sessions">
        <div className="stack">
          <p className="muted">Lost a device or signed in somewhere public? This revokes every sign-in token immediately.</p>
          <button type="button" className="btn btn-secondary" onClick={signOutEverywhere}>Sign out on all devices</button>
        </div>
      </Card>
    </div>
  );
}

const confirm_ = (message: string) => window.confirm(message);
