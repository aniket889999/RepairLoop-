import { BadgeCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import type { Recommendation } from '../api/types';
import { humanize, inr } from '../lib/format';
import { ScoreBar, Stars } from './ui';

/**
 * One ranked technician with the reasons behind the ranking.
 * The parent owns the assign action and passes it down as `onAssign` (child → parent callback).
 */
export function RecommendationCard({ rec, onAssign, busy }: {
  rec: Recommendation; onAssign?: (rec: Recommendation) => void; busy?: boolean;
}) {
  const t = rec.technician;
  return (
    <div className="rec">
      <div className="row between">
        <Link to={`/technicians/${t.id}`}><strong>#{rec.rank} {t.businessName}</strong> {t.verified && <BadgeCheck size={14} className="verified" />}</Link>
        <span className="score" title="Match score out of 100">{Math.round(rec.score)}</span>
      </div>
      <div className="muted small">
        <Stars value={t.avgRating} count={t.ratingCount} /> · {t.yearsExperience} yrs · {t.completedJobs} jobs
        {rec.distanceKm != null && <> · {rec.distanceKm} km</>} · est. <strong>{inr(rec.estimatedCost)}</strong>
      </div>
      <ul className="reasons">{rec.reasons.map((x) => <li key={x}>{x}</li>)}</ul>
      <details>
        <summary className="small">Score breakdown</summary>
        {Object.entries(rec.breakdown).map(([k, v]) => <ScoreBar key={k} label={humanize(k)} value={v} />)}
      </details>
      {onAssign && (
        <button className="btn btn-primary btn-sm mt" disabled={busy || !t.available} onClick={() => onAssign(rec)}>
          {t.available ? `Assign ${t.businessName}` : 'Not taking jobs'}
        </button>
      )}
    </div>
  );
}
