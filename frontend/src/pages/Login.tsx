import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { homeFor, useAuth } from '../auth/AuthContext';
import { Card, ErrorBox, Field } from '../components/ui';

const DEMO = [
  ['Customer', 'customer@repairloop.dev', 'Customer@123'],
  ['Technician', 'ravi@repairloop.dev', 'Tech@1234'],
  ['Admin', 'admin@repairloop.dev', 'Admin@123'],
];

export function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    try {
      const user = await login(email, password);
      navigate(homeFor(user.role));
    } catch (err) {
      setError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="narrow">
      <Card title="Sign in">
        <form onSubmit={submit} className="stack">
          <ErrorBox message={error} />
          <Field label="Email"><input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" /></Field>
          <Field label="Password"><input type="password" required value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" /></Field>
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Signing in…' : 'Sign in'}</button>
          <p className="muted">New here? <Link to="/register">Create an account</Link></p>
        </form>
      </Card>
      <Card title="Demo accounts">
        <div className="stack-sm">
          {DEMO.map(([role, mail, pw]) => (
            <button key={mail} type="button" className="btn btn-secondary btn-block" onClick={() => { setEmail(mail); setPassword(pw); }}>
              Use {role} demo ({mail})
            </button>
          ))}
        </div>
      </Card>
    </div>
  );
}
