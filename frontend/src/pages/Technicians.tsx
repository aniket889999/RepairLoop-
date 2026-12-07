import { BadgeCheck } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { get, qs } from '../api/client';
import type { DeviceCategory, Technician } from '../api/types';
import { useApi } from '../api/useApi';
import { MapView } from '../components/MapView';
import { Card, Empty, ErrorBox, Field, Spinner, Stars } from '../components/ui';
import { DEVICE_LABELS, inr } from '../lib/format';

export function Technicians() {
  const [deviceCategory, setDeviceCategory] = useState<DeviceCategory | ''>('');
  const { data, loading, error } = useApi(() => get<Technician[]>(`/api/technicians${qs({ deviceCategory })}`), [deviceCategory]);
  const points = (data ?? []).filter((t) => t.latitude && t.longitude)
    .map((t) => ({ id: t.id, lat: t.latitude!, lng: t.longitude!, label: t.businessName }));
  return (
    <div className="stack">
      <div className="page-head"><h1>Repair technicians</h1></div>
      <Card>
        <Field label="Device type">
          <select value={deviceCategory} onChange={(e) => setDeviceCategory(e.target.value as DeviceCategory)}>
            <option value="">All devices</option>
            {Object.entries(DEVICE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
          </select>
        </Field>
      </Card>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : data && data.length === 0 ? <Empty>No technicians found.</Empty> : (
        <div className="grid-2 align-start">
          <div className="stack-sm">
            {data?.map((t) => (
              <Link to={`/technicians/${t.id}`} key={t.id} className="list-item">
                <div className="row between">
                  <strong>{t.businessName} {t.verified && <BadgeCheck size={16} className="verified" />}</strong>
                  <Stars value={t.avgRating} count={t.ratingCount} />
                </div>
                <div className="muted small">{t.name} · {t.city} · {t.yearsExperience} yrs · {inr(t.labourRate)}/hr · {t.completedJobs} jobs</div>
                <div className="small">{t.deviceCategories.map((d) => DEVICE_LABELS[d]).join(', ')}</div>
              </Link>
            ))}
          </div>
          <MapView points={points} height={480} />
        </div>
      )}
    </div>
  );
}
