import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError, api, get, post, qs } from '../../api/client';
import type { CompatiblePart, Device, RepairDetail, Symptom } from '../../api/types';
import { CostBreakdown } from '../../components/CostBreakdown';
import { DiagnosisList } from '../../components/DiagnosisList';
import { LocationPicker, type LatLng } from '../../components/LocationPicker';
import { Card, Empty, ErrorBox, Field, Spinner } from '../../components/ui';
import { useRepairPreview } from '../../hooks/useRepairPreview';
import { inr } from '../../lib/format';

/** Modules 1 + 2: submit a repair request with live diagnosis and a cost estimate shown before confirming. */
export function NewRepair() {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const [devices, setDevices] = useState<Device[]>();
  const [deviceId, setDeviceId] = useState<number | ''>(params.get('device') ? Number(params.get('device')) : '');
  const [symptoms, setSymptoms] = useState<Symptom[]>([]);
  const [selected, setSelected] = useState<string[]>([]);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [files, setFiles] = useState<File[]>([]);
  const [location, setLocation] = useState<LatLng>();
  const [partId, setPartId] = useState<number>();
  const [parts, setParts] = useState<CompatiblePart[]>([]);
  const [autoAssign, setAutoAssign] = useState(false);
  const [reviewing, setReviewing] = useState(false);
  const [error, setError] = useState<string>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  const device = useMemo(() => devices?.find((d) => d.id === deviceId), [devices, deviceId]);

  useEffect(() => { void get<Device[]>('/api/devices').then(setDevices); }, []);
  useEffect(() => {
    setSelected([]);
    if (device) void get<Symptom[]>(`/api/catalog/symptoms${qs({ category: device.model.category })}`).then(setSymptoms);
  }, [device]);
  const previewInput = useMemo(() => ({ deviceModelId: device?.model.id, symptoms: selected, description, partId }),
    [device, selected, description, partId]);
  const { diagnosis, estimate, loading: previewing } = useRepairPreview(previewInput);
  const topCategory = diagnosis[0]?.partBased ? diagnosis[0].category : undefined;

  // Compatible parts for the most likely problem, so the customer can pick a part grade before confirming
  useEffect(() => {
    setParts([]);
    setPartId(undefined);
    if (!device || !topCategory) return;
    void get<CompatiblePart[]>(`/api/parts/compatible${qs({ deviceModelId: device.model.id, category: topCategory })}`)
      .then((list) => setParts(list.filter((p) => p.inStock))).catch(() => {});
  }, [device, topCategory]);

  const toggle = (code: string) => setSelected((s) => (s.includes(code) ? s.filter((c) => c !== code) : [...s, code]));

  const review = (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    if (!selected.length && description.trim().length < 15) {
      setError('Select at least one symptom or describe the problem in a sentence, so we can estimate the cost.');
      return;
    }
    if (!estimate) {
      setError('The estimate is still being calculated. Try again in a moment.');
      return;
    }
    setReviewing(true);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const submit = async () => {
    setBusy(true);
    setError(undefined);
    setFieldErrors({});
    try {
      const created = await post<RepairDetail>('/api/repairs', {
        deviceId, title, description, symptoms: selected, latitude: location?.lat, longitude: location?.lng,
        partId, autoAssign,
      });
      if (files.length) {
        const form = new FormData();
        files.forEach((f) => form.append('files', f));
        await api(`/api/repairs/${created.summary.id}/images`, { method: 'POST', body: form });
      }
      navigate(`/repairs/${created.summary.id}`);
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof ApiError) setFieldErrors(err.fieldErrors);
      setReviewing(false);
    } finally {
      setBusy(false);
    }
  };

  if (!devices) return <Spinner />;
  if (!devices.length) return <Empty>Add a device first on the <Link to="/devices">My devices</Link> page.</Empty>;

  if (reviewing && device) {
    return (
      <div className="stack">
        <div className="page-head"><h1>Review and confirm</h1><p className="muted">Check the estimate before you send the request.</p></div>
        <div className="grid-2 align-start">
          <Card title={title}>
            <p className="muted small">{device.model.brand} {device.model.modelName}</p>
            <p>{description}</p>
            <h3 className="mt">Likely problems</h3>
            <DiagnosisList findings={diagnosis} />
          </Card>
          <Card title="Estimated cost">
            {estimate ? <CostBreakdown estimate={estimate} /> : <Spinner />}
            <label className="check mt"><input type="checkbox" checked={autoAssign} onChange={(e) => setAutoAssign(e.target.checked)} /> Assign the best-ranked available technician for me</label>
            <p className="muted small">{autoAssign ? 'The top recommendation is assigned straight away.' : 'You will choose a technician from the ranked recommendations next.'}</p>
            <ErrorBox message={error} />
            <div className="row gap mt">
              <button className="btn btn-primary" disabled={busy} onClick={submit}>{busy ? 'Submitting…' : 'Confirm and submit'}</button>
              <button className="btn btn-secondary" disabled={busy} onClick={() => setReviewing(false)}>Back to edit</button>
            </div>
          </Card>
        </div>
      </div>
    );
  }

  return (
    <div className="stack">
      <div className="page-head"><h1>New repair request</h1></div>
      <div className="grid-2 align-start">
        <Card>
          <form onSubmit={review} className="stack">
            <ErrorBox message={error} />
            <Field label="Device" error={fieldErrors.deviceId}>
              <select required value={deviceId} onChange={(e) => setDeviceId(e.target.value ? Number(e.target.value) : '')}>
                <option value="">Select a device…</option>
                {devices.map((d) => <option key={d.id} value={d.id}>{d.nickname ? `${d.nickname} – ` : ''}{d.model.brand} {d.model.modelName}</option>)}
              </select>
            </Field>
            {device && (
              <Field label="What is wrong? (select all that apply)">
                <div className="chips">
                  {symptoms.map((s) => (
                    <button type="button" key={s.code} className={`chip ${selected.includes(s.code) ? 'on' : ''}`} onClick={() => toggle(s.code)}>{s.label}</button>
                  ))}
                </div>
              </Field>
            )}
            <Field label="Short title" error={fieldErrors.title}><input required maxLength={150} value={title} onChange={(e) => setTitle(e.target.value)} placeholder="e.g. Keyboard keys not working" /></Field>
            <Field label="Describe the problem" error={fieldErrors.description}>
              <textarea required rows={4} maxLength={2000} value={description} onChange={(e) => setDescription(e.target.value)} placeholder="When did it start? What happens exactly?" />
            </Field>
            <Field label="Photos of the damage" hint="Up to 5 JPEG, PNG or WebP images, 5 MB each">
              <input type="file" accept="image/jpeg,image/png,image/webp" multiple onChange={(e) => setFiles(Array.from(e.target.files ?? []).slice(0, 5))} />
            </Field>
            <Field label="Your location"><LocationPicker value={location} onChange={setLocation} /></Field>
            <button className="btn btn-primary" disabled={!deviceId}>Review estimate</button>
          </form>
        </Card>
        <div className="stack">
          <Card title="Live diagnosis">
            <DiagnosisList findings={diagnosis} />
          </Card>
          <Card title="Cost estimate">
            {!estimate ? <p className="muted">{previewing ? 'Calculating…' : 'The estimate appears once the problem is known.'}</p> : (
              <>
                {parts.length > 0 && (
                  <Field label="Part grade" hint="Only parts compatible with your model and in stock">
                    <select value={partId ?? ''} onChange={(e) => setPartId(e.target.value ? Number(e.target.value) : undefined)}>
                      <option value="">Cheapest compatible part</option>
                      {parts.map((p) => <option key={p.part.id} value={p.part.id}>{p.part.name} · {p.part.quality} · {inr(p.part.price)} · {p.part.warrantyMonths} mo warranty</option>)}
                    </select>
                  </Field>
                )}
                <CostBreakdown estimate={estimate} compact />
              </>
            )}
          </Card>
        </div>
      </div>
    </div>
  );
}
