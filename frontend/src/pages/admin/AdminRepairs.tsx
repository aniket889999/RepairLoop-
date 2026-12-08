import { UserPlus } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { get } from '../../api/client';
import type { RepairSummary } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Card, ErrorBox, Spinner } from '../../components/ui';
import { LIFECYCLE, date, humanize, inr } from '../../lib/format';
import { RepairTable } from '../customer/CustomerDashboard';

export function AdminRepairs() {
  const { data, loading, error } = useApi(() => get<RepairSummary[]>('/api/admin/repairs'));
  const [status, setStatus] = useState('');
  const rows = (data ?? []).filter((r) => !status || r.status === status);
  const waiting = (data ?? []).filter((r) => r.status === 'SUBMITTED');
  return (
    <div className="stack">
      {waiting.length > 0 && (
        <Card title={`Waiting for a technician (${waiting.length})`}>
          <div className="stack-sm">
            {waiting.map((r) => (
              <div key={r.id} className="list-item row between wrap">
                <div>
                  <strong>#{r.id} {r.title}</strong>
                  <div className="muted small">{r.deviceName} · {humanize(r.primaryCategory)} · {r.customerName} · estimate {inr(r.estimatedTotal)} · since {date(r.updatedAt)}</div>
                </div>
                <Link className="btn btn-primary btn-sm" to={`/repairs/${r.id}`}><UserPlus size={14} /> Assign technician</Link>
              </div>
            ))}
          </div>
        </Card>
      )}
      <Card title="All repair requests" actions={
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All statuses</option>
          {[...LIFECYCLE, { status: 'CANCELLED', label: 'Cancelled' }].map((s) => <option key={s.status} value={s.status}>{s.label}</option>)}
        </select>}>
        <ErrorBox message={error} />
        {loading ? <Spinner /> : <RepairTable rows={rows} showCustomer />}
      </Card>
    </div>
  );
}
