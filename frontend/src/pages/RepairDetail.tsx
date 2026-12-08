import { useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, get, post } from '../api/client';
import type {
  Assignment, CompatiblePart, CostEstimate, Estimate, Recommendation, RepairDetail as Detail, RepairVsReplace,
} from '../api/types';
import { useApi } from '../api/useApi';
import { CostBreakdown } from '../components/CostBreakdown';
import { CostComparisonTable } from '../components/CostComparisonTable';
import { DiagnosisList } from '../components/DiagnosisList';
import { MapView, type MapPoint } from '../components/MapView';
import { RecommendationCard } from '../components/RecommendationCard';
import { RepairReplaceCard } from '../components/RepairReplaceCard';
import { StatusTimeline } from '../components/StatusTimeline';
import { Badge, Card, Empty, ErrorBox, Field, Spinner, Stars, StatusBadge } from '../components/ui';
import { date, dateTime, humanize, inr } from '../lib/format';

/** Module 5: one repair request through its six stages, with the actions each role may take next. */
export function RepairDetail() {
  const { id } = useParams();
  const repair = useApi(() => get<Detail>(`/api/repairs/${id}`), [id]);
  const status = repair.data?.summary.status;
  const parts = useApi(() => get<CompatiblePart[]>(`/api/repairs/${id}/compatible-parts`), [id]);
  const rvr = useApi(() => get<RepairVsReplace>(`/api/repairs/${id}/repair-vs-replace`), [id, status]);
  const canAssign = !!repair.data?.allowedActions.includes('ASSIGN');
  const recs = useApi(() => (canAssign ? get<Recommendation[]>(`/api/repairs/${id}/recommendations`) : Promise.resolve([])), [id, canAssign, status]);
  const [actionError, setActionError] = useState<string>();
  const [busy, setBusy] = useState(false);

  if (repair.loading && !repair.data) return <Spinner />;
  if (repair.error || !repair.data) return <ErrorBox message={repair.error} />;
  const r = repair.data;
  const can = (a: string) => r.allowedActions.includes(a as never);
  const base = `/api/repairs/${r.summary.id}`;

  const act = async (fn: () => Promise<unknown>) => {
    setActionError(undefined);
    setBusy(true);
    try { await fn(); await repair.reload(); } catch (e) { setActionError((e as Error).message); } finally { setBusy(false); }
  };
  const withNote = (path: string, question: string) => {
    const note = prompt(question);
    if (note === null) return;
    void act(() => post(path, note ? { note } : {}));
  };
  const assign = (rec: Recommendation) => {
    if (!confirm(`Assign ${rec.technician.businessName}? Estimated cost ${inr(rec.estimatedCost)}.`)) return;
    void act(() => post(`${base}/assign`, { technicianId: rec.technician.id }));
  };
  const pending = r.quotations.find((q) => q.status === 'PENDING');

  return (
    <div className="stack">
      <div className="page-head row between wrap">
        <div>
          <h1>#{r.summary.id} {r.summary.title}</h1>
          <p className="muted">{r.summary.deviceName} · {r.summary.customerName} · submitted {date(r.summary.createdAt)}
            {r.summary.technicianName && <> · technician <strong>{r.summary.technicianName}</strong></>}</p>
        </div>
        <div className="row gap wrap">
          <StatusBadge status={r.summary.status} label={r.summary.statusLabel} />
          {can('START_INSPECTION') && <button className="btn btn-primary" disabled={busy} onClick={() => withNote(`${base}/inspect`, 'Note for the customer (optional)')}>Start inspection</button>}
          {can('DECLINE') && <button className="btn btn-secondary" disabled={busy} onClick={() => withNote(`${base}/decline`, 'Why are you declining? (optional)')}>Decline job</button>}
          {can('COMPLETE') && <button className="btn btn-primary" disabled={busy} onClick={() => withNote(`${base}/complete`, 'What was done? (optional)')}>Mark completed</button>}
          {can('CANCEL') && <button className="btn btn-danger" disabled={busy} onClick={() => confirm('Cancel this repair request?') && withNote(`${base}/cancel`, 'Reason (optional)')}>Cancel</button>}
        </div>
      </div>
      <ErrorBox message={actionError} />

      <Card title="Repair progress"><StatusTimeline status={r.summary.status} tracking={r.tracking} /></Card>

      {pending && (can('APPROVE_QUOTATION') || can('REJECT_QUOTATION')) && (
        <Card title="Quotation waiting for your approval" className="card-highlight">
          <QuotationView q={pending} />
          {r.costComparison && <CostComparisonTable comparison={r.costComparison} />}
          <div className="row gap mt">
            <button className="btn btn-primary" disabled={busy} onClick={() => confirm(`Approve ${inr(pending.totalCost)} and start the repair?`) && act(() => post(`${base}/quotation/approve`))}>Approve & start repair</button>
            <button className="btn btn-secondary" disabled={busy} onClick={() => withNote(`${base}/quotation/reject`, 'Why are you rejecting it? (optional)')}>Reject</button>
          </div>
        </Card>
      )}

      {can('SEND_QUOTATION') && (
        <QuotationForm repairId={r.summary.id} parts={parts.data ?? []} estimate={r.costEstimate} onDone={repair.reload} />
      )}

      {canAssign && (
        <Card title="Recommended technicians">
          <p className="muted small">Ranked by rating, expertise in this repair, estimated charges, availability, experience and distance.</p>
          {recs.loading ? <Spinner /> : !recs.data?.length ? <Empty>No technicians match this repair right now.</Empty> : (
            <div className="grid-2 align-start">
              <div className="stack-sm">{recs.data.map((rec) => <RecommendationCard key={rec.technician.id} rec={rec} onAssign={assign} busy={busy} />)}</div>
              <MapView height={380} points={[
                ...(r.latitude && r.longitude ? [{ id: 'c', lat: r.latitude, lng: r.longitude, label: 'Repair location', kind: 'customer' } as MapPoint] : []),
                ...recs.data.filter((x) => x.technician.latitude).map((x) => ({ id: x.technician.id, lat: x.technician.latitude!, lng: x.technician.longitude!, label: `#${x.rank} ${x.technician.businessName}` })),
              ]} />
            </div>
          )}
        </Card>
      )}

      <div className="grid-2 align-start">
        <Card title="Problem & diagnosis">
          <p>{r.description}</p>
          {r.symptoms.length > 0 && <div className="chips">{r.symptoms.map((s) => <Badge key={s}>{humanize(s)}</Badge>)}</div>}
          <h3 className="mt">Likely problems</h3>
          <DiagnosisList findings={r.diagnosis} />
          {r.images.length > 0 && (
            <div className="gallery">{r.images.map((img) => <a key={img} href={`/api/files/${img}`} target="_blank" rel="noreferrer"><img src={`/api/files/${img}`} alt="Device damage" /></a>)}</div>
          )}
          {can('UPLOAD_IMAGES') && <ImageUpload repairId={r.summary.id} onDone={repair.reload} />}
        </Card>
        <div className="stack">
          <Card title="Cost estimate">
            {r.costEstimate ? <CostBreakdown estimate={r.costEstimate} /> : <Empty>No estimate stored for this request.</Empty>}
            {r.costComparison && !pending && <><h3 className="mt">Estimate vs quotation</h3><CostComparisonTable comparison={r.costComparison} /></>}
          </Card>
          <Card title="Repair or replace?">{rvr.data ? <RepairReplaceCard data={rvr.data} /> : rvr.loading ? <Spinner /> : <ErrorBox message={rvr.error} />}</Card>
        </div>
      </div>

      {r.quotations.length > 0 && (
        <Card title={`Quotations (${r.quotations.length})`}>
          <div className="stack-sm">{r.quotations.map((q) => <QuotationView key={q.id} q={q} />)}</div>
        </Card>
      )}

      {r.assignments.length > 0 && <Card title="Technician assignments"><AssignmentTable rows={r.assignments} /></Card>}

      <Card title="Compatible spare parts">
        {parts.loading ? <Spinner /> : !parts.data?.length ? <Empty>No compatible parts listed for this repair category.</Empty> : (
          <div className="table-wrap"><table>
            <thead><tr><th>Part</th><th>Match</th><th>Quality</th><th>Price</th><th>Availability</th><th>Warranty</th></tr></thead>
            <tbody>{parts.data.map((p) => (
              <tr key={p.part.id}><td>{p.part.name}<div className="muted small">{p.reasons.join(' · ')}</div></td>
                <td><Badge tone={p.matchType === 'VERIFIED' ? 'success' : p.matchType === 'LISTED' ? 'info' : 'warning'}>{humanize(p.matchType)} {p.matchScore}</Badge></td>
                <td>{p.part.quality}</td><td>{inr(p.part.price)}</td><td><AvailabilityBadge value={p.availability} stock={p.part.stock} /></td><td>{p.part.warrantyMonths} mo</td></tr>
            ))}</tbody>
          </table></div>
        )}
      </Card>

      {r.review && <Card title="Review"><Stars value={r.review.rating} /> <p>{r.review.comment}</p></Card>}
      {can('REVIEW') && <ReviewForm repairId={r.summary.id} onDone={repair.reload} />}
    </div>
  );
}

export function AvailabilityBadge({ value, stock }: { value: CompatiblePart['availability']; stock: number }) {
  if (value === 'OUT_OF_STOCK') return <Badge tone="muted">Out of stock</Badge>;
  if (value === 'LOW_STOCK') return <Badge tone="warning">Only {stock} left</Badge>;
  return <Badge tone="success">In stock ({stock})</Badge>;
}

function QuotationView({ q }: { q: Estimate }) {
  const tone = q.status === 'ACCEPTED' ? 'success' : q.status === 'PENDING' ? 'warning' : 'muted';
  return (
    <div className="quote">
      <div className="row between wrap">
        <div><Link to={`/technicians/${q.technicianId}`}><strong>{q.businessName}</strong></Link> <Stars value={q.technicianRating} /></div>
        <Badge tone={tone}>{humanize(q.status)}</Badge>
      </div>
      {q.inspectionFindings && <p className="small"><strong>Inspection found:</strong> {q.inspectionFindings}</p>}
      <div className="table-wrap"><table className="cost-table">
        <tbody>
          <tr><th>Parts{q.partName && <div className="muted small">{q.partName}</div>}</th><td>{inr(q.partsCost)}</td></tr>
          <tr><th>Labour</th><td>{inr(q.labourCost)}</td></tr>
          <tr><th>Additional charges{q.additionalChargesNote && <div className="muted small">{q.additionalChargesNote}</div>}</th><td>{inr(q.additionalCharges)}</td></tr>
          <tr className="row-total"><th>Total</th><td><strong>{inr(q.totalCost)}</strong></td></tr>
        </tbody>
      </table></div>
      <div className="muted small">{q.estimatedDays} day(s) · {q.warrantyDays} days warranty · sent {dateTime(q.createdAt)}{q.notes && <> · {q.notes}</>}</div>
    </div>
  );
}

function AssignmentTable({ rows }: { rows: Assignment[] }) {
  const tone = { ACTIVE: 'info', COMPLETED: 'success', DECLINED: 'muted', RELEASED: 'muted', CANCELLED: 'muted' } as const;
  return (
    <div className="table-wrap"><table>
      <thead><tr><th>Technician</th><th>Status</th><th>Match</th><th>Est. cost</th><th>Assigned by</th><th>When</th></tr></thead>
      <tbody>{rows.map((a) => (
        <tr key={a.id}>
          <td><Link to={`/technicians/${a.technicianId}`}>{a.businessName}</Link>{a.note && <div className="muted small">{a.note}</div>}</td>
          <td><Badge tone={tone[a.status]}>{humanize(a.status)}</Badge></td>
          <td>{a.matchScore != null ? Math.round(a.matchScore) : '—'}</td>
          <td>{inr(a.estimatedCost)}</td>
          <td>{a.assignedBy}</td>
          <td className="small">{dateTime(a.createdAt)}{a.endedAt && <> → {dateTime(a.endedAt)}</>}</td>
        </tr>
      ))}</tbody>
    </table></div>
  );
}

/** Stage 4: the technician's final quotation after inspecting the device. */
function QuotationForm({ repairId, parts, estimate, onDone }: {
  repairId: number; parts: CompatiblePart[]; estimate?: CostEstimate | null; onDone: () => void;
}) {
  const [findings, setFindings] = useState('');
  const [partId, setPartId] = useState(estimate?.partId ? String(estimate.partId) : '');
  const [partsCost, setPartsCost] = useState('');
  const [labour, setLabour] = useState(String(estimate?.labourCost ?? 500));
  const [additional, setAdditional] = useState(String(estimate?.additionalCost ?? 0));
  const [additionalNote, setAdditionalNote] = useState('Inspection and consumables');
  const [days, setDays] = useState('2');
  const [warranty, setWarranty] = useState('90');
  const [notes, setNotes] = useState('');
  const [error, setError] = useState<string>();
  const part = parts.find((p) => p.part.id === Number(partId))?.part;
  const partsTotal = partsCost ? Number(partsCost) : part?.price ?? 0;
  const total = partsTotal + Number(labour || 0) + Number(additional || 0);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    try {
      await post(`/api/repairs/${repairId}/quotation`, {
        inspectionFindings: findings, partId: partId ? Number(partId) : undefined,
        partsCost: partsCost ? Number(partsCost) : undefined, labourCost: Number(labour),
        additionalCharges: Number(additional || 0), additionalChargesNote: additionalNote,
        estimatedDays: Number(days), warrantyDays: Number(warranty), notes,
      });
      onDone();
    } catch (err) { setError((err as Error).message); }
  };
  return (
    <Card title="Send the final quotation" className="card-highlight">
      <form className="stack" onSubmit={submit}>
        <ErrorBox message={error} />
        <Field label="What did the inspection find?"><textarea rows={2} required maxLength={1000} value={findings} onChange={(e) => setFindings(e.target.value)} placeholder="e.g. Keyboard membrane damaged by liquid; ribbon cable is fine" /></Field>
        <div className="grid-3">
          <Field label="Spare part">
            <select value={partId} onChange={(e) => setPartId(e.target.value)}>
              <option value="">No part / own part</option>
              {parts.map((p) => <option key={p.part.id} value={p.part.id}>{p.part.name} ({inr(p.part.price)})</option>)}
            </select>
          </Field>
          <Field label="Parts cost (₹)" hint={part ? `Defaults to ${inr(part.price)}` : 'Leave empty if none'}><input type="number" min={0} value={partsCost} onChange={(e) => setPartsCost(e.target.value)} /></Field>
          <Field label="Labour (₹)"><input type="number" min={0} required value={labour} onChange={(e) => setLabour(e.target.value)} /></Field>
          <Field label="Additional charges (₹)"><input type="number" min={0} value={additional} onChange={(e) => setAdditional(e.target.value)} /></Field>
          <Field label="Additional charges for"><input maxLength={300} value={additionalNote} onChange={(e) => setAdditionalNote(e.target.value)} /></Field>
          <Field label="Total"><input readOnly value={inr(total)} /></Field>
          <Field label="Days to complete"><input type="number" min={1} max={60} required value={days} onChange={(e) => setDays(e.target.value)} /></Field>
          <Field label="Warranty (days)"><input type="number" min={0} max={730} required value={warranty} onChange={(e) => setWarranty(e.target.value)} /></Field>
        </div>
        {estimate && <p className="muted small">Platform estimate was {inr(estimate.total)} ({inr(estimate.low)} – {inr(estimate.high)}). The customer sees both side by side.</p>}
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
