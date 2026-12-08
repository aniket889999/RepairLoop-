import { Leaf, Recycle, Smartphone, TrendingUp } from 'lucide-react';
import { get } from '../api/client';
import type { Impact as ImpactData } from '../api/types';
import { useApi } from '../api/useApi';
import { Card, Empty, ErrorBox, Spinner, Stat } from '../components/ui';
import { inr, pct } from '../lib/format';

/** Horizontal CSS bar chart; values are shown as text too so the chart is readable without colour. */
function Bars({ rows, unit = '' }: { rows: { label: string; value: number }[]; unit?: string }) {
  const max = Math.max(1, ...rows.map((r) => r.value));
  return (
    <div className="bars">
      {rows.map((r) => (
        <div key={r.label} className="bar-row">
          <span className="bar-label">{r.label}</span>
          <span className="bar-track"><span className="bar-fill" style={{ width: `${(r.value / max) * 100}%` }} /></span>
          <span className="bar-value">{r.value}{unit}</span>
        </div>
      ))}
    </div>
  );
}

/** Optional module: e-waste impact, computed from completed repairs in the database. */
export function Impact() {
  const { data, loading, error } = useApi(() => get<ImpactData>('/api/impact'));
  if (loading) return <Spinner />;
  if (error || !data) return <ErrorBox message={error} />;
  return (
    <div className="stack">
      <div className="page-head">
        <h1>E-waste impact</h1>
        <p className="muted">Every figure below is counted from repair records on RepairLoop. Weights and CO₂ figures are estimates; see the assumptions at the bottom.</p>
      </div>
      {data.assumptions.some((a) => a.startsWith('Sample data')) && (
        <div className="alert alert-warning">Sample data: these totals include the demo repairs this instance was started with.</div>
      )}
      <div className="stats">
        <Stat label="Devices repaired" value={<><Smartphone size={18} /> {data.devicesRepaired}</>} />
        <Stat label="Saved from replacement" value={<><Recycle size={18} /> {data.devicesSaved}</>} hint="Repair cost was below the replacement cost" />
        <Stat label="E-waste avoided" value={<><Leaf size={18} /> {data.ewasteAvoidedKg} kg</>} hint="Estimated" />
        <Stat label="CO₂ avoided" value={`${data.co2AvoidedKg} kg`} hint="Estimated" />
        <Stat label="Success rate" value={<><TrendingUp size={18} /> {pct(data.successRate)}</>} hint={`${data.cancelledRepairs} cancelled`} />
        <Stat label="Customer savings" value={inr(data.customerSavings)} hint={`Avg repair ${inr(data.averageRepairCost)}`} />
      </div>
      {data.devicesRepaired === 0 ? <Empty>No completed repairs yet. The dashboard fills in as repairs are completed.</Empty> : (
        <div className="grid-2 align-start">
          <Card title="Repairs by device type">
            <Bars rows={data.byCategory.map((c) => ({ label: c.label, value: c.repaired }))} />
            <h3 className="mt">E-waste avoided (kg, estimated)</h3>
            <Bars rows={data.byCategory.map((c) => ({ label: c.label, value: c.ewasteKg }))} unit=" kg" />
          </Card>
          <Card title="Completed repairs, last six months">
            <Bars rows={data.lastSixMonths.map((m) => ({ label: m.month, value: m.repaired }))} />
            <p className="muted small mt">{data.activeRepairs} repair(s) are in progress right now.</p>
          </Card>
        </div>
      )}
      <Card title="How these numbers are calculated">
        <ul className="small">{data.assumptions.map((a) => <li key={a}>{a}</li>)}</ul>
      </Card>
    </div>
  );
}
