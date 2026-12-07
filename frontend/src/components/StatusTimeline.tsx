import { Check, X } from 'lucide-react';
import type { RepairStatus, Tracking } from '../api/types';
import { LIFECYCLE, dateTime } from '../lib/format';

/** Six-stage progress bar plus the full audit trail. */
export function StatusTimeline({ status, tracking }: { status: RepairStatus; tracking: Tracking[] }) {
  const cancelled = status === 'CANCELLED';
  const reached = new Set(tracking.map((t) => t.toStatus));
  const currentIndex = LIFECYCLE.findIndex((s) => s.status === status);
  return (
    <div>
      <ol className={`stepper ${cancelled ? 'stepper-cancelled' : ''}`}>
        {LIFECYCLE.map((s, i) => {
          const done = cancelled ? reached.has(s.status) : i <= currentIndex;
          return (
            <li key={s.status} className={`${done ? 'done' : ''} ${i === currentIndex ? 'current' : ''}`}>
              <span className="step-dot">{done ? <Check size={14} /> : i + 1}</span>
              <span className="step-label">{s.label}</span>
            </li>
          );
        })}
      </ol>
      {cancelled && <p className="alert alert-warning"><X size={14} /> This repair was cancelled.</p>}
      <ul className="timeline">
        {[...tracking].reverse().map((t, i) => (
          <li key={i}>
            <div className="timeline-title">{t.label}</div>
            {t.note && <div className="timeline-note">{t.note}</div>}
            <div className="timeline-meta">{t.changedBy} · {dateTime(t.createdAt)}</div>
          </li>
        ))}
      </ul>
    </div>
  );
}
