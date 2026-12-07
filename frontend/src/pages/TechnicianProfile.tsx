import { BadgeCheck } from 'lucide-react';
import { useParams } from 'react-router-dom';
import { get } from '../api/client';
import type { Review, Technician } from '../api/types';
import { useApi } from '../api/useApi';
import { MapView } from '../components/MapView';
import { Badge, Card, Empty, ErrorBox, Spinner, Stars } from '../components/ui';
import { DEVICE_LABELS, date, humanize, inr } from '../lib/format';

export function TechnicianProfile() {
  const { id } = useParams();
  const { data, loading, error } = useApi(() => get<{ technician: Technician; reviews: Review[] }>(`/api/technicians/${id}`), [id]);
  if (loading) return <Spinner />;
  if (error || !data) return <ErrorBox message={error} />;
  const t = data.technician;
  return (
    <div className="stack">
      <div className="page-head">
        <h1>{t.businessName} {t.verified && <BadgeCheck className="verified" />}</h1>
        <p className="muted">{t.name} · {t.city}</p>
      </div>
      <div className="grid-2 align-start">
        <Card title="Profile">
          <p>{t.bio || 'No description yet.'}</p>
          <dl className="dl">
            <dt>Rating</dt><dd><Stars value={t.avgRating} count={t.ratingCount} /></dd>
            <dt>Experience</dt><dd>{t.yearsExperience} years · {t.completedJobs} completed jobs</dd>
            <dt>Labour rate</dt><dd>{inr(t.labourRate)} per hour</dd>
            <dt>Availability</dt><dd>{t.available ? <Badge tone="success">Accepting jobs</Badge> : <Badge tone="muted">Unavailable</Badge>}</dd>
            <dt>Devices</dt><dd>{t.deviceCategories.map((d) => DEVICE_LABELS[d]).join(', ')}</dd>
            <dt>Skills</dt><dd className="chips">{t.skills.map((s) => <Badge key={s}>{humanize(s)}</Badge>)}</dd>
          </dl>
        </Card>
        {t.latitude && t.longitude && <MapView points={[{ id: t.id, lat: t.latitude, lng: t.longitude, label: t.businessName }]} />}
      </div>
      <Card title={`Reviews (${data.reviews.length})`}>
        {data.reviews.length === 0 ? <Empty>No reviews yet.</Empty> : data.reviews.map((r) => (
          <div key={r.id} className="review"><Stars value={r.rating} /> <strong>{r.customerName}</strong> <span className="muted small">{date(r.createdAt)}</span><p>{r.comment}</p></div>
        ))}
      </Card>
    </div>
  );
}
