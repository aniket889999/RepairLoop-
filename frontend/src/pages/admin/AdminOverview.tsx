import { get } from '../../api/client';
import type { Stats } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Card, ErrorBox, Spinner, Stat } from '../../components/ui';
import { LIFECYCLE, humanize, inr } from '../../lib/format';

function Bars({ data, labels }: { data: Record<string, number>; labels?: (k: string) => string }) {
  const max = Math.max(1, ...Object.values(data));
  return (
    <div className="bars">
      {Object.entries(data).map(([k, v]) => (
        <div key={k} className="bar-row">
          <span className="bar-label">{labels ? labels(k) : humanize(k)}</span>
          <span className="bar-track"><span className="bar-fill" style={{ width: `${(v / max) * 100}%` }} /></span>
          <span className="bar-value">{v}</span>
        </div>
      ))}
    </div>
  );
}

export function AdminOverview() {
  const { data: s, loading, error } = useApi(() => get<Stats>('/api/admin/stats'));
  if (loading) return <Spinner />;
  if (!s) return <ErrorBox message={error} />;
  const statusLabel = (k: string) => LIFECYCLE.find((x) => x.status === k)?.label ?? humanize(k);
  return (
    <div className="stack">
      <div className="page-head"><h1>Platform overview</h1></div>
      <div className="stats">
        <Stat label="Customers" value={s.customers} />
        <Stat label="Technicians" value={s.technicians} />
        <Stat label="Repair requests" value={s.totalRepairs} />
        <Stat label="Completed" value={s.completedRepairs} />
        <Stat label="Avg. accepted quote" value={inr(s.averageRepairCost)} />
      </div>
      <div className="stats">
        <Stat label="Customer savings vs new" value={inr(s.estimatedCustomerSavings)} />
        <Stat label="E-waste avoided" value={`${s.ewasteAvoidedKg} kg`} />
        <Stat label="CO₂e avoided (approx.)" value={`${s.co2AvoidedKg} kg`} />
        <Stat label="Device models / parts" value={`${s.deviceModels} / ${s.parts}`} />
        <Stat label="Low-stock parts" value={s.lowStockParts} hint="fewer than 3 in stock" />
      </div>
      <div className="grid-2 align-start">
        <Card title="Repairs by status"><Bars data={s.repairsByStatus} labels={statusLabel} /></Card>
        <Card title="Repairs by diagnosed category"><Bars data={s.repairsByCategory} /></Card>
      </div>
    </div>
  );
}
