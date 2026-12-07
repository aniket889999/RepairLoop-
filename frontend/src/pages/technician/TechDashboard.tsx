import { Link } from 'react-router-dom';
import { get } from '../../api/client';
import type { Estimate, OpenJob, RepairSummary, Technician } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Badge, Card, Empty, ErrorBox, Spinner, Stars, Stat } from '../../components/ui';
import { date, humanize, inr } from '../../lib/format';
import { RepairTable } from '../customer/CustomerDashboard';

export function TechDashboard() {
  const me = useApi(() => get<Technician>('/api/technician/me'));
  const open = useApi(() => get<OpenJob[]>('/api/technician/jobs/open'));
  const assigned = useApi(() => get<RepairSummary[]>('/api/technician/jobs/assigned'));
  const quotes = useApi(() => get<Estimate[]>('/api/technician/estimates'));
  if (me.loading) return <Spinner />;
  const t = me.data;
  const active = assigned.data?.filter((r) => r.status === 'ESTIMATE_APPROVED' || r.status === 'IN_PROGRESS') ?? [];
  const pending = quotes.data?.filter((q) => q.status === 'PENDING') ?? [];
  const accepted = quotes.data?.filter((q) => q.status === 'ACCEPTED').length ?? 0;

  return (
    <div className="stack">
      <div className="page-head row between">
        <div><h1>{t?.businessName}</h1><p className="muted">{t?.available ? 'Accepting new jobs' : 'Marked unavailable'} · <Link to="/technician/profile">Edit profile</Link></p></div>
        {t && !t.verified && <Badge tone="warning">Awaiting admin verification</Badge>}
      </div>
      <ErrorBox message={me.error ?? open.error} />
      <div className="stats">
        <Stat label="Rating" value={t ? <Stars value={t.avgRating} count={t.ratingCount} /> : '—'} />
        <Stat label="Active jobs" value={`${active.length} / ${t?.maxActiveJobs ?? 0}`} />
        <Stat label="Pending quotations" value={pending.length} />
        <Stat label="Win rate" value={quotes.data?.length ? `${Math.round((accepted / quotes.data.length) * 100)}%` : '—'} />
        <Stat label="Completed jobs" value={t?.completedJobs ?? 0} />
      </div>
      <Card title="Open jobs matched to you">
        {open.loading ? <Spinner /> : !open.data?.length ? <Empty>No open jobs match your device categories right now.</Empty> : (
          <div className="stack-sm">
            {open.data.map((j) => (
              <Link key={j.repair.id} to={`/repairs/${j.repair.id}`} className="list-item">
                <div className="row between">
                  <strong>#{j.repair.id} {j.repair.title}</strong>
                  <span className="row gap">
                    {j.alreadyQuoted && <Badge tone="info">Quoted</Badge>}
                    <Badge tone={j.matchScore >= 70 ? 'success' : 'neutral'}>Skill match {Math.round(j.matchScore)}</Badge>
                  </span>
                </div>
                <div className="muted small">{j.repair.deviceName} · {humanize(j.repair.primaryCategory)} · {j.repair.estimateCount} quote(s){j.distanceKm != null && ` · ${j.distanceKm} km away`} · {date(j.repair.createdAt)}</div>
                <div className="small">{j.description}</div>
              </Link>
            ))}
          </div>
        )}
      </Card>
      <Card title="My assigned repairs">
        {assigned.loading ? <Spinner /> : !assigned.data?.length ? <Empty>No assigned repairs yet.</Empty> : <RepairTable rows={assigned.data} showCustomer />}
      </Card>
      <Card title="My quotations">
        {!quotes.data?.length ? <Empty>You have not sent any quotations.</Empty> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Repair</th><th>Total</th><th>Days</th><th>Status</th><th>Valid until</th></tr></thead>
            <tbody>{quotes.data.map((q) => (
              <tr key={q.id}><td><Link to={`/repairs/${q.repairRequestId}`}>#{q.repairRequestId} {q.repairTitle}</Link></td><td>{inr(q.totalCost)}</td><td>{q.estimatedDays}</td>
                <td><Badge tone={q.status === 'ACCEPTED' ? 'success' : q.status === 'PENDING' ? 'warning' : 'muted'}>{humanize(q.status)}</Badge></td><td>{date(q.validUntil)}</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
    </div>
  );
}
