import { BadgeCheck } from 'lucide-react';
import { Link } from 'react-router-dom';
import { get, patch } from '../../api/client';
import type { Technician, User } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Badge, Card, ErrorBox, Spinner, Stars } from '../../components/ui';
import { date, inr } from '../../lib/format';

export function AdminUsers() {
  const users = useApi(() => get<User[]>('/api/admin/users'));
  const techs = useApi(() => get<Technician[]>('/api/admin/technicians'));
  const toggleUser = async (u: User) => {
    try { await patch(`/api/admin/users/${u.id}`, { enabled: !u.enabled }); await users.reload(); } catch (e) { alert((e as Error).message); }
  };
  const verify = async (t: Technician) => { await patch(`/api/admin/technicians/${t.id}/verify?verified=${!t.verified}`); await techs.reload(); };
  return (
    <div className="stack">
      <Card title="Technicians">
        <ErrorBox message={techs.error} />
        {techs.loading ? <Spinner /> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Business</th><th>City</th><th>Rating</th><th>Jobs</th><th>Rate</th><th>Verified</th><th /></tr></thead>
            <tbody>{techs.data?.map((t) => (
              <tr key={t.id}><td><Link to={`/technicians/${t.id}`}>{t.businessName}</Link><div className="muted small">{t.name}</div></td><td>{t.city}</td>
                <td><Stars value={t.avgRating} count={t.ratingCount} /></td><td>{t.completedJobs}</td><td>{inr(t.labourRate)}</td>
                <td>{t.verified ? <Badge tone="success"><BadgeCheck size={12} /> Verified</Badge> : <Badge tone="warning">Pending</Badge>}</td>
                <td><button className="btn btn-secondary btn-sm" onClick={() => verify(t)}>{t.verified ? 'Revoke' : 'Verify'}</button></td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
      <Card title="All accounts">
        <ErrorBox message={users.error} />
        {users.loading ? <Spinner /> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Joined</th><th>Status</th><th /></tr></thead>
            <tbody>{users.data?.map((u) => (
              <tr key={u.id}><td>{u.fullName}</td><td>{u.email}</td><td><Badge>{u.role}</Badge></td><td>{date(u.createdAt)}</td>
                <td>{u.enabled ? <Badge tone="success">Active</Badge> : <Badge tone="danger">Disabled</Badge>}</td>
                <td>{u.role !== 'ADMIN' && <button className="btn btn-secondary btn-sm" onClick={() => toggleUser(u)}>{u.enabled ? 'Disable' : 'Enable'}</button>}</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>
    </div>
  );
}
