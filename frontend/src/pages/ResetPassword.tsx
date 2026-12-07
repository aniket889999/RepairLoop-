import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError, post } from '../api/client';
import { Card, ErrorBox, Field } from '../components/ui';

export function ResetPassword() {
  const [params] = useSearchParams();
  const token = params.get('token') ?? '';
  const navigate = useNavigate();
  const [password, setPassword] = useState('');
  const [confirm, setConfirm] = useState('');
  const [error, setError] = useState<string>();
  const [fieldError, setFieldError] = useState<string>();
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (password !== confirm) {
      setFieldError('The passwords do not match');
      return;
    }
    setBusy(true);
    setError(undefined);
    setFieldError(undefined);
    try {
      await post('/api/auth/reset-password', { token, newPassword: password });
      navigate('/login', { replace: true, state: { notice: 'Password reset. Sign in with your new password.' } });
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof ApiError) setFieldError(err.fieldErrors.newPassword);
    } finally {
      setBusy(false);
    }
  };

  if (!token) {
    return (
      <div className="narrow">
        <Card title="Reset your password">
          <ErrorBox message="This reset link is incomplete. Open the link from your email again, or request a new one." />
          <Link to="/forgot-password">Request a new link</Link>
        </Card>
      </div>
    );
  }

  return (
    <div className="narrow">
      <Card title="Choose a new password">
        <form onSubmit={submit} className="stack">
          <ErrorBox message={error} />
          <Field label="New password" hint="8 to 72 characters" error={fieldError}>
            <input type="password" required minLength={8} maxLength={72} value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
          </Field>
          <Field label="Confirm new password">
            <input type="password" required value={confirm} onChange={(e) => setConfirm(e.target.value)} autoComplete="new-password" />
          </Field>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Saving…' : 'Set new password'}</button>
          <Link to="/forgot-password">Request a new link</Link>
        </form>
      </Card>
    </div>
  );
}
