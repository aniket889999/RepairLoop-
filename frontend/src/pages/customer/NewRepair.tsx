import { useEffect, useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ApiError, api, get, post, qs } from '../../api/client';
import type { Device, DiagnosisFinding, RepairDetail, Symptom } from '../../api/types';
import { LocationPicker, type LatLng } from '../../components/LocationPicker';
import { Badge, Card, Empty, ErrorBox, Field, ScoreBar, Spinner } from '../../components/ui';

/** Modules 1 + 2: submit a repair request with live rule-based diagnosis. */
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
  const [diagnosis, setDiagnosis] = useState<DiagnosisFinding[]>([]);
  const [error, setError] = useState<string>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  const device = useMemo(() => devices?.find((d) => d.id === deviceId), [devices, deviceId]);

  useEffect(() => { void get<Device[]>('/api/devices').then(setDevices); }, []);
  useEffect(() => {
    setSelected([]);
    if (device) void get<Symptom[]>(`/api/catalog/symptoms${qs({ category: device.model.category })}`).then(setSymptoms);
  }, [device]);
  useEffect(() => {
    if (!device || (!selected.length && description.trim().length < 4)) { setDiagnosis([]); return; }
    const t = setTimeout(() => {
      void post<DiagnosisFinding[]>('/api/diagnosis/preview', { deviceModelId: device.model.id, symptoms: selected, description })
        .then(setDiagnosis).catch(() => {});
    }, 350);
    return () => clearTimeout(t);
  }, [device, selected, description]);

  const toggle = (code: string) => setSelected((s) => (s.includes(code) ? s.filter((c) => c !== code) : [...s, code]));

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    setFieldErrors({});
    try {
      const created = await post<RepairDetail>('/api/repairs', {
        deviceId, title, description, symptoms: selected, latitude: location?.lat, longitude: location?.lng,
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
    } finally {
      setBusy(false);
    }
  };

  if (!devices) return <Spinner />;
  if (!devices.length) return <Empty>Add a device first on the <Link to="/devices">My devices</Link> page.</Empty>;

  return (
    <div className="stack">
      <div className="page-head"><h1>New repair request</h1></div>
      <div className="grid-2 align-start">
        <Card>
          <form onSubmit={submit} className="stack">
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
            <button className="btn btn-primary" disabled={busy || !deviceId}>{busy ? 'Submitting…' : 'Submit repair request'}</button>
          </form>
        </Card>
        <Card title="Live diagnosis">
          {!diagnosis.length ? <p className="muted">Select symptoms or describe the problem to see the likely repair category.</p> : (
            <div className="stack-sm">
              {diagnosis.map((f) => (
                <div key={f.category} className="finding">
                  <div className="row between"><strong>{f.label}</strong>{f.partBased && <Badge tone="info">Needs a part</Badge>}</div>
                  <ScoreBar label="Confidence" value={f.confidence / 100} />
                  <ul className="reasons">{f.evidence.map((e) => <li key={e}>{e}</li>)}</ul>
                </div>
              ))}
              <p className="muted small">Rule-based suggestion from structured symptoms, not an image-based AI diagnosis. A technician confirms it.</p>
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
