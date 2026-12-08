import { Plus } from 'lucide-react';
import { Link } from 'react-router-dom';
import { get } from '../../api/client';
import type { RepairStatus, RepairSummary } from '../../api/types';
import { useApi } from '../../api/useApi';
import { useAuth } from '../../auth/AuthContext';
import { Card, Empty, ErrorBox, Spinner, Stat, StatusBadge } from '../../components/ui';
import { date, inr } from '../../lib/format';

/** What the customer should expect or do next at each stage. */
const CUSTOMER_NEXT: Partial<Record<RepairStatus, string>> = {
  SUBMITTED: 'Choose a technician',
  TECHNICIAN_ASSIGNED: 'Waiting for the technician to start',
  INSPECTION: 'Technician is inspecting',
  QUOTATION_PROVIDED: 'Approve or reject the quotation',
  IN_PROGRESS: 'Repair under way',
};

/** Module 1: customer dashboard with active repairs and repair history. */
export function CustomerDashboard() {
  const { user } = useAuth();
  const { data, loading, error } = useApi(() => get<RepairSummary[]>('/api/repairs/mine'));
  const active = data?.filter((r) => r.status !== 'COMPLETED' && r.status !== 'CANCELLED') ?? [];
  const history = data?.filter((r) => r.status === 'COMPLETED' || r.status === 'CANCELLED') ?? [];
  const spent = history.reduce((s, r) => s + (r.status === 'COMPLETED' ? r.acceptedTotal ?? 0 : 0), 0);
  const awaiting = active.filter((r) => r.status === 'QUOTATION_PROVIDED').length;
  const needTech = active.filter((r) => r.status === 'SUBMITTED').length;

  return (
    <div className="stack">
      <div className="page-head row between">
        <div><h1>Hello, {user?.fullName.split(' ')[0]}</h1><p className="muted">Track every repair through its six stages.</p></div>
        <Link to="/repairs/new" className="btn btn-primary"><Plus size={16} /> New repair request</Link>
      </div>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : (
        <>
          <div className="stats">
            <Stat label="Active repairs" value={active.length} />
            <Stat label="Quotations to approve" value={awaiting} hint={awaiting ? 'Compare with the estimate' : undefined} />
            <Stat label="Waiting for a technician" value={needTech} hint={needTech ? 'Pick one from the recommendations' : undefined} />
            <Stat label="Completed repairs" value={history.filter((r) => r.status === 'COMPLETED').length} />
            <Stat label="Spent on repairs" value={inr(spent)} />
          </div>
          <Card title="Active repairs">
            {active.length === 0 ? <Empty>No active repairs. <Link to="/repairs/new">Submit one</Link>.</Empty> : <RepairTable rows={active} nextStep={CUSTOMER_NEXT} />}
          </Card>
          <Card title="Repair history">
            {history.length === 0 ? <Empty>Your completed repairs will appear here.</Empty> : <RepairTable rows={history} />}
          </Card>
        </>
      )}
    </div>
  );
}

export function RepairTable({ rows, showCustomer = false, nextStep }: {
  rows: RepairSummary[]; showCustomer?: boolean; nextStep?: Partial<Record<RepairStatus, string>>;
}) {
  return (
    <div className="table-wrap">
      <table className="table-responsive">
        <thead><tr><th>Repair</th><th>Device</th>{showCustomer && <th>Customer</th>}<th>Status</th><th>Technician</th><th>Estimate</th><th>Quotation</th><th>Updated</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.id}>
              <td data-label="Repair"><Link to={`/repairs/${r.id}`}>#{r.id} {r.title}</Link></td>
              <td data-label="Device">{r.deviceName}</td>
              {showCustomer && <td data-label="Customer">{r.customerName}</td>}
              <td data-label="Status"><StatusBadge status={r.status} label={r.statusLabel} />
                {nextStep?.[r.status] && <div className="muted small">{nextStep[r.status]}</div>}</td>
              <td data-label="Technician">{r.technicianName ?? '—'}</td>
              <td data-label="Estimate">{inr(r.estimatedTotal)}</td>
              <td data-label="Quotation">{r.acceptedTotal != null ? <strong>{inr(r.acceptedTotal)}</strong> : inr(r.quotedTotal)}</td>
              <td data-label="Updated">{date(r.updatedAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
