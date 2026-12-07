import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { post } from '../api/client';
import { Card, ErrorBox, Field } from '../components/ui';

export function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState<string>();
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      const r = await post<{ message: string }>('/api/auth/forgot-password', { email });
      setSent(r.message);
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="narrow">
      <Card title="Reset your password">
        {sent ? (
          <div className="stack">
            <div className="alert alert-success">{sent} The link expires in 30 minutes.</div>
            <Link to="/login">Back to sign in</Link>
          </div>
        ) : (
          <form onSubmit={submit} className="stack">
            <p className="muted">Enter your account email and we will send you a link to choose a new password.</p>
            <ErrorBox message={error} />
            <Field label="Email"><input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" /></Field>
            <button className="btn btn-primary" disabled={busy}>{busy ? 'Sending…' : 'Send reset link'}</button>
            <Link to="/login">Back to sign in</Link>
          </form>
        )}
      </Card>
    </div>
  );
}
