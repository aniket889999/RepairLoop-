import { Plus } from 'lucide-react';
import { Link } from 'react-router-dom';
import { get } from '../../api/client';
import type { RepairSummary } from '../../api/types';
import { useApi } from '../../api/useApi';
import { useAuth } from '../../auth/AuthContext';
import { Card, Empty, ErrorBox, Spinner, Stat, StatusBadge } from '../../components/ui';
import { date, inr } from '../../lib/format';

/** Module 1: customer dashboard with active repairs and repair history. */
export function CustomerDashboard() {
  const { user } = useAuth();
  const { data, loading, error } = useApi(() => get<RepairSummary[]>('/api/repairs/mine'));
  const active = data?.filter((r) => r.status !== 'COMPLETED' && r.status !== 'CANCELLED') ?? [];
  const history = data?.filter((r) => r.status === 'COMPLETED' || r.status === 'CANCELLED') ?? [];
  const spent = history.reduce((s, r) => s + (r.status === 'COMPLETED' ? r.acceptedTotal ?? 0 : 0), 0);
  const awaiting = active.filter((r) => r.status === 'ESTIMATE_PROVIDED').length;

  return (
    <div className="stack">
      <div className="page-head row between">
        <div><h1>Hello, {user?.fullName.split(' ')[0]}</h1><p className="muted">Track your repairs and compare quotations.</p></div>
        <Link to="/repairs/new" className="btn btn-primary"><Plus size={16} /> New repair request</Link>
      </div>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : (
        <>
          <div className="stats">
            <Stat label="Active repairs" value={active.length} />
            <Stat label="Quotations to review" value={awaiting} hint={awaiting ? 'Compare and accept one' : undefined} />
            <Stat label="Completed repairs" value={history.filter((r) => r.status === 'COMPLETED').length} />
            <Stat label="Spent on repairs" value={inr(spent)} />
          </div>
          <Card title="Active repairs">
            {active.length === 0 ? <Empty>No active repairs. <Link to="/repairs/new">Submit one</Link>.</Empty> : <RepairTable rows={active} />}
          </Card>
          <Card title="Repair history">
            {history.length === 0 ? <Empty>Your completed repairs will appear here.</Empty> : <RepairTable rows={history} />}
          </Card>
        </>
      )}
    </div>
  );
}

export function RepairTable({ rows, showCustomer = false }: { rows: RepairSummary[]; showCustomer?: boolean }) {
  return (
    <div className="table-wrap">
      <table>
        <thead><tr><th>Repair</th><th>Device</th>{showCustomer && <th>Customer</th>}<th>Status</th><th>Quotes</th><th>Technician</th><th>Cost</th><th>Updated</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.id}>
              <td><Link to={`/repairs/${r.id}`}>#{r.id} {r.title}</Link></td>
              <td>{r.deviceName}</td>
              {showCustomer && <td>{r.customerName}</td>}
              <td><StatusBadge status={r.status} label={r.statusLabel} /></td>
              <td>{r.estimateCount}</td>
              <td>{r.technicianName ?? '—'}</td>
              <td>{inr(r.acceptedTotal)}</td>
              <td>{date(r.updatedAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
