import type { ReactNode } from 'react';
import { Star } from 'lucide-react';
import type { RepairStatus } from '../api/types';
import { statusTone } from '../lib/format';

export function Card({ title, actions, children, className = '' }:
  { title?: ReactNode; actions?: ReactNode; children: ReactNode; className?: string }) {
  return (
    <section className={`card ${className}`}>
      {(title || actions) && (
        <header className="card-header">
          {title && <h2>{title}</h2>}
          {actions && <div className="card-actions">{actions}</div>}
        </header>
      )}
      {children}
    </section>
  );
}

export function Badge({ tone = 'neutral', children }: { tone?: string; children: ReactNode }) {
  return <span className={`badge badge-${tone}`}>{children}</span>;
}

export function StatusBadge({ status, label }: { status: RepairStatus; label: string }) {
  return <Badge tone={statusTone(status)}>{label}</Badge>;
}

export function Spinner({ label = 'Loading…' }: { label?: string }) {
  return <div className="spinner" role="status"><span className="spinner-dot" />{label}</div>;
}

export function ErrorBox({ message }: { message?: string }) {
  return message ? <div className="alert alert-error" role="alert">{message}</div> : null;
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>;
}

export function Stars({ value, count }: { value: number; count?: number }) {
  return (
    <span className="stars" title={`${value.toFixed(1)} out of 5`}>
      <Star size={14} fill="currentColor" /> {value > 0 ? value.toFixed(1) : 'New'}
      {count !== undefined && <span className="muted"> ({count})</span>}
    </span>
  );
}

export function ScoreBar({ label, value }: { label: string; value: number }) {
  return (
    <div className="scorebar">
      <span className="scorebar-label">{label}</span>
      <span className="scorebar-track"><span className="scorebar-fill" style={{ width: `${Math.round(value * 100)}%` }} /></span>
      <span className="scorebar-value">{Math.round(value * 100)}</span>
    </div>
  );
}

export function Stat({ label, value, hint }: { label: string; value: ReactNode; hint?: string }) {
  return (
    <div className="stat">
      <div className="stat-value">{value}</div>
      <div className="stat-label">{label}</div>
      {hint && <div className="stat-hint">{hint}</div>}
    </div>
  );
}

export function Field({ label, error, children, hint }:
  { label: string; error?: string; hint?: string; children: ReactNode }) {
  return (
    <label className={`field ${error ? 'field-error' : ''}`}>
      <span className="field-label">{label}</span>
      {children}
      {hint && !error && <span className="field-hint">{hint}</span>}
      {error && <span className="field-message">{error}</span>}
    </label>
  );
}
