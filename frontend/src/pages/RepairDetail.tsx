import { BadgeCheck, Trophy } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, get, post } from '../api/client';
import type { CompatiblePart, Estimate, Recommendation, RepairDetail as Detail, RepairVsReplace } from '../api/types';
import { useApi } from '../api/useApi';
import { useAuth } from '../auth/AuthContext';
import { MapView, type MapPoint } from '../components/MapView';
import { RepairReplaceCard } from '../components/RepairReplaceCard';
import { StatusTimeline } from '../components/StatusTimeline';
import { Badge, Card, Empty, ErrorBox, Field, ScoreBar, Spinner, Stars, StatusBadge } from '../components/ui';
import { date, humanize, inr } from '../lib/format';

export function RepairDetail() {
  const { id } = useParams();
  const { user } = useAuth();
  const repair = useApi(() => get<Detail>(`/api/repairs/${id}`), [id]);
  const parts = useApi(() => get<CompatiblePart[]>(`/api/repairs/${id}/compatible-parts`), [id]);
  const rvr = useApi(() => get<RepairVsReplace>(`/api/repairs/${id}/repair-vs-replace`), [id, repair.data?.estimates.length, repair.data?.summary.status]);
  const showRecs = user?.role !== 'TECHNICIAN';
  const recs = useApi(() => (showRecs ? get<Recommendation[]>(`/api/repairs/${id}/recommendations`) : Promise.resolve([])), [id, showRecs, repair.data?.estimates.length]);
  const [actionError, setActionError] = useState<string>();

  if (repair.loading && !repair.data) return <Spinner />;
  if (repair.error || !repair.data) return <ErrorBox message={repair.error} />;
  const r = repair.data;
  const can = (a: string) => r.allowedActions.includes(a as never);

  const act = async (fn: () => Promise<unknown>) => {
    setActionError(undefined);
    try { await fn(); await repair.reload(); } catch (e) { setActionError((e as Error).message); }
  };
  const withNote = (path: string, prompt_: string) => act(async () => {
    const note = prompt(prompt_) ?? undefined;
    await post(path, note ? { note } : {});
  });

  return (
    <div className="stack">
      <div className="page-head row between">
        <div>
          <h1>#{r.summary.id} {r.summary.title}</h1>
          <p className="muted">{r.summary.deviceName} · {r.summary.customerName} · submitted {date(r.summary.createdAt)}</p>
        </div>
        <div className="row gap">
          <StatusBadge status={r.summary.status} label={r.summary.statusLabel} />
          {can('START') && <button className="btn btn-primary" onClick={() => withNote(`/api/repairs/${r.summary.id}/start`, 'Note for the customer (optional)')}>Start repair</button>}
          {can('COMPLETE') && <button className="btn btn-primary" onClick={() => withNote(`/api/repairs/${r.summary.id}/complete`, 'What was done? (optional)')}>Mark completed</button>}
          {can('CANCEL') && <button className="btn btn-danger" onClick={() => confirm('Cancel this repair request?') && withNote(`/api/repairs/${r.summary.id}/cancel`, 'Reason (optional)')}>Cancel</button>}
        </div>
      </div>
      <ErrorBox message={actionError} />

      <Card title="Repair progress"><StatusTimeline status={r.summary.status} tracking={r.tracking} /></Card>

      <div className="grid-2 align-start">
        <Card title="Problem & diagnosis">
          <p>{r.description}</p>
          {r.symptoms.length > 0 && <div className="chips">{r.symptoms.map((s) => <Badge key={s}>{humanize(s)}</Badge>)}</div>}
          <h3 className="mt">Rule-based diagnosis</h3>
          {r.diagnosis.map((f) => (
            <div key={f.category} className="finding">
              <ScoreBar label={f.label} value={f.confidence / 100} />
              <div className="muted small">{f.evidence.join(' · ')}</div>
            </div>
          ))}
          {r.images.length > 0 && (
            <div className="gallery">{r.images.map((img) => <a key={img} href={`/api/files/${img}`} target="_blank" rel="noreferrer"><img src={`/api/files/${img}`} alt="Device damage" /></a>)}</div>
          )}
          {can('UPLOAD_IMAGES') && <ImageUpload repairId={r.summary.id} onDone={repair.reload} />}
        </Card>
        <Card title="Repair or replace?">{rvr.data ? <RepairReplaceCard data={rvr.data} /> : rvr.loading ? <Spinner /> : <ErrorBox message={rvr.error} />}</Card>
      </div>

      <Card title={`Quotations (${r.estimates.length})`}>
        {r.estimates.length === 0 ? <Empty>No quotations yet. Matching technicians have been notified automatically.</Empty>
          : <EstimateTable estimates={r.estimates} canAccept={can('ACCEPT_ESTIMATE')} canWithdraw={can('WITHDRAW_QUOTE')} techId={user?.technicianId}
            onAccept={(e) => act(() => post(`/api/repairs/${r.summary.id}/estimates/${e.id}/accept`))}
            onWithdraw={(e) => act(() => post(`/api/technician/estimates/${e.id}/withdraw`))} />}
      </Card>

      {can('QUOTE') && <QuoteForm repairId={r.summary.id} parts={parts.data ?? []} onDone={repair.reload} />}

      {showRecs && !r.summary.technicianId && (
        <Card title="Recommended technicians">
          {recs.loading ? <Spinner /> : !recs.data?.length ? <Empty>No technicians available.</Empty> : (
            <div className="grid-2 align-start">
              <div className="stack-sm">{recs.data.map((rec) => <RecommendationCard key={rec.technician.id} rec={rec} />)}</div>
              <MapView height={380} points={[
                ...(r.latitude && r.longitude ? [{ id: 'c', lat: r.latitude, lng: r.longitude, label: 'Your location', kind: 'customer' } as MapPoint] : []),
                ...recs.data.filter((x) => x.technician.latitude).map((x) => ({ id: x.technician.id, lat: x.technician.latitude!, lng: x.technician.longitude!, label: `#${x.rank} ${x.technician.businessName}` })),
              ]} />
            </div>
          )}
        </Card>
      )}

      <Card title="Compatible spare parts">
        {parts.loading ? <Spinner /> : !parts.data?.length ? <Empty>No compatible parts listed for this repair category.</Empty> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Part</th><th>Match</th><th>Quality</th><th>Price</th><th>Stock</th><th>Warranty</th></tr></thead>
            <tbody>{parts.data.map((p) => (
              <tr key={p.part.id}><td>{p.part.name}<div className="muted small">{p.reasons.join(' · ')}</div></td>
                <td><Badge tone={p.matchType === 'VERIFIED' ? 'success' : p.matchType === 'LISTED' ? 'info' : 'warning'}>{humanize(p.matchType)} {p.matchScore}</Badge></td>
                <td>{p.part.quality}</td><td>{inr(p.part.price)}</td><td>{p.part.stock}</td><td>{p.part.warrantyMonths} mo</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>

      {r.review && <Card title="Your review"><Stars value={r.review.rating} /> <p>{r.review.comment}</p></Card>}
      {can('REVIEW') && <ReviewForm repairId={r.summary.id} onDone={repair.reload} />}
    </div>
  );
}

function EstimateTable({ estimates, canAccept, canWithdraw, techId, onAccept, onWithdraw }: {
  estimates: Estimate[]; canAccept: boolean; canWithdraw: boolean; techId?: number | null;
  onAccept: (e: Estimate) => void; onWithdraw: (e: Estimate) => void;
}) {
  const live = estimates.filter((e) => e.status === 'PENDING' || e.status === 'ACCEPTED');
  const cheapest = Math.min(...live.map((e) => e.totalCost));
  const fastest = Math.min(...live.map((e) => e.estimatedDays));
  const longest = Math.max(...live.map((e) => e.warrantyDays));
  return (
    <div className="table-wrap"><table>
      <thead><tr><th>Technician</th><th>Part</th><th>Labour</th><th>Parts</th><th>Total</th><th>Days</th><th>Warranty</th><th>Status</th><th /></tr></thead>
      <tbody>{estimates.map((e) => {
        const isLive = e.status === 'PENDING' || e.status === 'ACCEPTED';
        return (
          <tr key={e.id} className={e.status === 'ACCEPTED' ? 'row-accepted' : !isLive ? 'row-muted' : ''}>
            <td><Link to={`/technicians/${e.technicianId}`}>{e.businessName}</Link><div className="small"><Stars value={e.technicianRating} /></div>{e.notes && <div className="muted small">{e.notes}</div>}</td>
            <td>{e.partName ?? '—'}</td>
            <td>{inr(e.labourCost)}</td>
            <td>{inr(e.partsCost)}</td>
            <td><strong>{inr(e.totalCost)}</strong>{isLive && e.totalCost === cheapest && live.length > 1 && <Badge tone="success"><Trophy size={11} /> Lowest</Badge>}</td>
            <td>{e.estimatedDays}{isLive && e.estimatedDays === fastest && live.length > 1 && <Badge tone="info">Fastest</Badge>}</td>
            <td>{e.warrantyDays} d{isLive && e.warrantyDays === longest && live.length > 1 && <Badge tone="info">Longest</Badge>}</td>
            <td><Badge tone={e.status === 'ACCEPTED' ? 'success' : e.status === 'PENDING' ? 'warning' : 'muted'}>{humanize(e.status)}</Badge><div className="muted small">valid till {date(e.validUntil)}</div></td>
            <td>
              {canAccept && e.status === 'PENDING' && <button className="btn btn-primary btn-sm" onClick={() => confirm(`Accept ${inr(e.totalCost)} from ${e.businessName}?`) && onAccept(e)}>Accept</button>}
              {canWithdraw && e.status === 'PENDING' && e.technicianId === techId && <button className="btn btn-secondary btn-sm" onClick={() => onWithdraw(e)}>Withdraw</button>}
            </td>
          </tr>
        );
      })}</tbody>
    </table></div>
  );
}

function RecommendationCard({ rec }: { rec: Recommendation }) {
  const t = rec.technician;
  return (
    <div className="rec">
      <div className="row between">
        <Link to={`/technicians/${t.id}`}><strong>#{rec.rank} {t.businessName}</strong> {t.verified && <BadgeCheck size={14} className="verified" />}</Link>
        <span className="score">{Math.round(rec.score)}</span>
      </div>
      <div className="muted small">
        <Stars value={t.avgRating} count={t.ratingCount} /> · {t.yearsExperience} yrs
        {rec.distanceKm != null && <> · {rec.distanceKm} km</>} · {rec.quoted ? 'Quoted' : 'Est.'} {inr(rec.costBasis)}
      </div>
      {Object.entries(rec.breakdown).map(([k, v]) => <ScoreBar key={k} label={humanize(k)} value={v} />)}
    </div>
  );
}

function QuoteForm({ repairId, parts, onDone }: { repairId: number; parts: CompatiblePart[]; onDone: () => void }) {
  const [labour, setLabour] = useState('500');
  const [partId, setPartId] = useState('');
  const [partsCost, setPartsCost] = useState('');
  const [days, setDays] = useState('2');
  const [warranty, setWarranty] = useState('90');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string>();
  const part = parts.find((p) => p.part.id === Number(partId))?.part;
  const total = Number(labour || 0) + Number(partsCost || part?.price || 0);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    try {
      await post(`/api/repairs/${repairId}/estimates`, {
        labourCost: Number(labour), partId: partId ? Number(partId) : undefined,
        partsCost: partsCost ? Number(partsCost) : undefined, estimatedDays: Number(days), warrantyDays: Number(warranty), notes,
      });
      onDone();
    } catch (err) { setError((err as Error).message); }
  };
  return (
    <Card title="Submit your quotation">
      <form className="stack" onSubmit={submit}>
        <ErrorBox message={error} />
        <div className="grid-3">
          <Field label="Labour (₹)"><input type="number" min={0} required value={labour} onChange={(e) => setLabour(e.target.value)} /></Field>
          <Field label="Spare part">
            <select value={partId} onChange={(e) => setPartId(e.target.value)}>
              <option value="">No part / own part</option>
              {parts.map((p) => <option key={p.part.id} value={p.part.id}>{p.part.name} ({inr(p.part.price)})</option>)}
            </select>
          </Field>
          <Field label="Parts cost (₹)" hint={part ? `Defaults to ${inr(part.price)}` : 'Leave empty if none'}><input type="number" min={0} value={partsCost} onChange={(e) => setPartsCost(e.target.value)} /></Field>
          <Field label="Days to complete"><input type="number" min={1} max={60} required value={days} onChange={(e) => setDays(e.target.value)} /></Field>
          <Field label="Warranty (days)"><input type="number" min={0} max={730} required value={warranty} onChange={(e) => setWarranty(e.target.value)} /></Field>
          <Field label="Total"><input readOnly value={inr(total)} /></Field>
        </div>
        <Field label="Notes for the customer"><textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} /></Field>
        <button className="btn btn-primary">Send quotation</button>
      </form>
    </Card>
  );
}

function ReviewForm({ repairId, onDone }: { repairId: number; onDone: () => void }) {
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [error, setError] = useState<string>();
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    try { await post(`/api/repairs/${repairId}/review`, { rating, comment }); onDone(); } catch (err) { setError((err as Error).message); }
  };
  return (
    <Card title="Rate this repair">
      <form className="stack" onSubmit={submit}>
        <ErrorBox message={error} />
        <div className="rating-input">{[1, 2, 3, 4, 5].map((n) => (
          <button type="button" key={n} className={n <= rating ? 'on' : ''} onClick={() => setRating(n)} aria-label={`${n} stars`}>★</button>))}
        </div>
        <Field label="Comment"><textarea rows={3} value={comment} onChange={(e) => setComment(e.target.value)} /></Field>
        <button className="btn btn-primary">Submit review</button>
      </form>
    </Card>
  );
}

function ImageUpload({ repairId, onDone }: { repairId: number; onDone: () => void }) {
  const [error, setError] = useState<string>();
  const upload = async (files: FileList | null) => {
    if (!files?.length) return;
    const form = new FormData();
    Array.from(files).forEach((f) => form.append('files', f));
    try { await api(`/api/repairs/${repairId}/images`, { method: 'POST', body: form }); onDone(); } catch (e) { setError((e as Error).message); }
  };
  return (
    <div className="mt">
      <Field label="Add photos"><input type="file" multiple accept="image/jpeg,image/png,image/webp" onChange={(e) => upload(e.target.files)} /></Field>
      <ErrorBox message={error} />
    </div>
  );
}
