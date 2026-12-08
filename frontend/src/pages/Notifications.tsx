import { Link } from 'react-router-dom';
import { get, post } from '../api/client';
import type { Notification } from '../api/types';
import { useApi } from '../api/useApi';
import { Card, Empty, ErrorBox, Spinner } from '../components/ui';
import { dateTime } from '../lib/format';
import { useAppDispatch } from '../store';
import { markedRead } from '../store/notificationsSlice';

export function Notifications() {
  const { data, loading, error, reload } = useApi(() => get<Notification[]>('/api/notifications'));
  const dispatch = useAppDispatch();
  const readAll = async () => { await post('/api/notifications/read-all'); dispatch(markedRead(undefined)); await reload(); };
  const open = (n: Notification) => {
    if (!n.read) { void post(`/api/notifications/${n.id}/read`); dispatch(markedRead(1)); }
  };
  return (
    <Card title="Notifications" actions={<button className="btn btn-secondary btn-sm" onClick={readAll}>Mark all as read</button>}>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : !data?.length ? <Empty>You have no notifications.</Empty> : (
        <ul className="notifications">
          {data.map((n) => (
            <li key={n.id} className={n.read ? '' : 'unread'}>
              <Link to={n.link ?? '#'} onClick={() => open(n)}>
                <strong>{n.title}</strong>
                <span>{n.message}</span>
                <small className="muted">{dateTime(n.createdAt)}</small>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}
