import { Leaf, Recycle } from 'lucide-react';
import type { RepairVsReplace } from '../api/types';
import { inr } from '../lib/format';
import { Badge } from './ui';

const TONE = { REPAIR: 'success', CONSIDER: 'warning', REPLACE: 'danger' } as const;
const TITLE = { REPAIR: 'Repair recommended', CONSIDER: 'Worth comparing', REPLACE: 'Replacement may be better' };

export function RepairReplaceCard({ data }: { data: RepairVsReplace }) {
  const a = data.analysis;
  const repairWidth = Math.min(100, Math.round(a.repairToReplaceRatio * 100));
  return (
    <div className="rvr">
      <div className="row between">
        <Badge tone={TONE[a.recommendation]}>{TITLE[a.recommendation]}</Badge>
        <span className="muted small">{data.costSource}</span>
      </div>
      <div className="rvr-bars">
        <div className="rvr-bar">
          <span>Repair</span>
          <span className="rvr-track"><span className="rvr-fill rvr-repair" style={{ width: `${Math.max(repairWidth, 2)}%` }} /></span>
          <strong>{inr(a.repairCost)}</strong>
        </div>
        <div className="rvr-bar">
          <span>Replace</span>
          <span className="rvr-track"><span className="rvr-fill rvr-replace" style={{ width: '100%' }} /></span>
          <strong>{inr(a.replacementCost)}</strong>
        </div>
      </div>
      <div className="grid-3 rvr-stats">
        <div><div className="stat-value">{a.saving >= 0 ? inr(a.saving) : `−${inr(-a.saving)}`}</div><div className="stat-label">Potential saving ({Math.round(a.savingPercent)}%)</div></div>
        <div><div className="stat-value">{a.deviceAgeYears ?? '—'} yrs</div><div className="stat-label">Device age (typical life {a.typicalLifespanYears} yrs)</div></div>
        <div><div className="stat-value">{inr(a.estimatedCurrentValue)}</div><div className="stat-label">Estimated current value</div></div>
      </div>
      <p>{a.explanation}</p>
      {a.ewasteAvoidedKg > 0 && (
        <p className="eco"><Recycle size={16} /> About {a.ewasteAvoidedKg} kg of e-waste avoided <Leaf size={16} /> ~{Math.round(a.co2AvoidedKg)} kg CO₂e of new manufacturing avoided</p>
      )}
      <p className="muted small">{a.disclaimer}</p>
    </div>
  );
}
