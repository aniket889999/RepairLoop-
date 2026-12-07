import { useState } from 'react';
import { get } from '../../api/client';
import type { RepairSummary } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Card, ErrorBox, Spinner } from '../../components/ui';
import { LIFECYCLE } from '../../lib/format';
import { RepairTable } from '../customer/CustomerDashboard';

export function AdminRepairs() {
  const { data, loading, error } = useApi(() => get<RepairSummary[]>('/api/admin/repairs'));
  const [status, setStatus] = useState('');
  const rows = (data ?? []).filter((r) => !status || r.status === status);
  return (
    <Card title="All repair requests" actions={
      <select value={status} onChange={(e) => setStatus(e.target.value)}>
        <option value="">All statuses</option>
        {[...LIFECYCLE, { status: 'CANCELLED', label: 'Cancelled' }].map((s) => <option key={s.status} value={s.status}>{s.label}</option>)}
      </select>}>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : <RepairTable rows={rows} showCustomer />}
    </Card>
  );
}
