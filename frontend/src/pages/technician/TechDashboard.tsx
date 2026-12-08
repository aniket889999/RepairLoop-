import { Link } from 'react-router-dom';
import { get } from '../../api/client';
import type { Estimate, RepairStatus, RepairSummary, Technician } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Badge, Card, Empty, ErrorBox, Spinner, Stars, Stat } from '../../components/ui';
import { date, humanize, inr } from '../../lib/format';
import { RepairTable } from '../customer/CustomerDashboard';

/** What the technician should do next at each stage of an assigned job. */
const NEXT_STEP: Partial<Record<RepairStatus, string>> = {
  TECHNICIAN_ASSIGNED: 'Accept by starting the inspection, or decline',
  INSPECTION: 'Inspect the device and send the final quotation',
  QUOTATION_PROVIDED: 'Waiting for the customer to approve your quotation',
  IN_PROGRESS: 'Repair the device and mark it completed',
};

export function TechDashboard() {
  const me = useApi(() => get<Technician>('/api/technician/me'));
  const assigned = useApi(() => get<RepairSummary[]>('/api/technician/jobs/assigned'));
  const quotes = useApi(() => get<Estimate[]>('/api/technician/quotations'));
  if (me.loading) return <Spinner />;
  const t = me.data;
  const jobs = assigned.data ?? [];
  const current = jobs.filter((r) => r.technicianId === t?.id && NEXT_STEP[r.status]);
  const past = jobs.filter((r) => !current.includes(r));
  const count = (s: RepairStatus) => current.filter((r) => r.status === s).length;
  const accepted = quotes.data?.filter((q) => q.status === 'ACCEPTED').length ?? 0;

  return (
    <div className="stack">
      <div className="page-head row between wrap">
        <div><h1>{t?.businessName}</h1><p className="muted">{t?.available ? 'Accepting new jobs' : 'Marked unavailable'} · <Link to="/technician/profile">Edit profile</Link></p></div>
        {t && !t.verified && <Badge tone="warning">Awaiting admin verification</Badge>}
      </div>
      <ErrorBox message={me.error ?? assigned.error} />
      <div className="stats">
        <Stat label="Rating" value={t ? <Stars value={t.avgRating} count={t.ratingCount} /> : '—'} />
        <Stat label="Active jobs" value={`${current.length} / ${t?.maxActiveJobs ?? 0}`} />
        <Stat label="New assignments" value={count('TECHNICIAN_ASSIGNED')} />
        <Stat label="To quote" value={count('INSPECTION')} />
        <Stat label="In repair" value={count('IN_PROGRESS')} />
        <Stat label="Completed jobs" value={t?.completedJobs ?? 0} />
      </div>
      <Card title="Current jobs">
        {assigned.loading ? <Spinner /> : !current.length ? <Empty>No jobs assigned to you right now. Customers assign you from their recommendations.</Empty> : (
          <div className="stack-sm">
            {current.map((j) => (
              <Link key={j.id} to={`/repairs/${j.id}`} className="list-item">
                <div className="row between wrap">
                  <strong>#{j.id} {j.title}</strong>
                  <Badge tone={j.status === 'TECHNICIAN_ASSIGNED' || j.status === 'INSPECTION' ? 'warning' : 'info'}>{j.statusLabel}</Badge>
                </div>
                <div className="muted small">{j.deviceName} · {humanize(j.primaryCategory)} · {j.customerName} · estimate {inr(j.estimatedTotal)} · {date(j.updatedAt)}</div>
                <div className="small"><strong>Next:</strong> {NEXT_STEP[j.status]}</div>
              </Link>
            ))}
          </div>
        )}
      </Card>
      <Card title="Job history">
        {!past.length ? <Empty>Completed and released jobs appear here.</Empty> : <RepairTable rows={past} showCustomer />}
      </Card>
      <Card title={`My quotations${quotes.data?.length ? ` · ${Math.round((accepted / quotes.data.length) * 100)}% approved` : ''}`}>
        {!quotes.data?.length ? <Empty>You have not sent any quotations.</Empty> : (
          <div className="table-wrap"><table className="table-responsive">
            <thead><tr><th>Repair</th><th>Parts</th><th>Labour</th><th>Additional</th><th>Total</th><th>Status</th><th>Sent</th></tr></thead>
            <tbody>{quotes.data.map((q) => (
              <tr key={q.id}><td data-label="Repair"><Link to={`/repairs/${q.repairRequestId}`}>#{q.repairRequestId} {q.repairTitle}</Link></td>
                <td data-label="Parts">{inr(q.partsCost)}</td><td data-label="Labour">{inr(q.labourCost)}</td><td data-label="Additional">{inr(q.additionalCharges)}</td>
                <td data-label="Total"><strong>{inr(q.totalCost)}</strong></td>
                <td data-label="Status"><Badge tone={q.status === 'ACCEPTED' ? 'success' : q.status === 'PENDING' ? 'warning' : 'muted'}>{humanize(q.status)}</Badge></td>
                <td data-label="Sent">{date(q.createdAt)}</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
    </div>
  );
}
