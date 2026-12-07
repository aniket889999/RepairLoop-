import { Pencil, Trash2 } from 'lucide-react';
import { useEffect, useState, type FormEvent } from 'react';
import { del, get, post, put, qs } from '../../api/client';
import type { CompatibilityRecord, DeviceModel, DiagnosisRule, EnumOption, Part } from '../../api/types';
import { useApi } from '../../api/useApi';
import { Badge, Card, ErrorBox, Field, Spinner } from '../../components/ui';
import { DEVICE_LABELS, humanize, inr } from '../../lib/format';

const TABS = ['Device models', 'Spare parts', 'Compatibility', 'Diagnosis rules'] as const;

/** Module 7: catalogue management (device models, parts, compatibility records, diagnosis rules). */
export function AdminCatalog() {
  const [tab, setTab] = useState<(typeof TABS)[number]>('Device models');
  const [repairCats, setRepairCats] = useState<EnumOption[]>([]);
  useEffect(() => { void get<EnumOption[]>('/api/catalog/repair-categories').then(setRepairCats); }, []);
  return (
    <div className="stack">
      <div className="page-head"><h1>Catalogue</h1></div>
      <div className="segmented">{TABS.map((t) => <button key={t} className={tab === t ? 'active' : ''} onClick={() => setTab(t)}>{t}</button>)}</div>
      {tab === 'Device models' && <ModelsTab />}
      {tab === 'Spare parts' && <PartsTab repairCats={repairCats} />}
      {tab === 'Compatibility' && <CompatibilityTab />}
      {tab === 'Diagnosis rules' && <RulesTab repairCats={repairCats} />}
    </div>
  );
}

const specsToText = (s: Record<string, string> = {}) => Object.entries(s).map(([k, v]) => `${k}=${v}`).join('\n');
const textToSpecs = (t: string) => Object.fromEntries(t.split('\n').map((l) => l.trim()).filter((l) => l.includes('='))
  .map((l) => [l.slice(0, l.indexOf('=')).trim(), l.slice(l.indexOf('=') + 1).trim()]));

function useSave(reload: () => Promise<void>) {
  const [error, setError] = useState<string>();
  const run = async (fn: () => Promise<unknown>) => {
    setError(undefined);
    try { await fn(); await reload(); return true; } catch (e) { setError((e as Error).message); return false; }
  };
  return { error, run };
}

function ModelsTab() {
  const { data, loading, reload } = useApi(() => get<DeviceModel[]>('/api/catalog/models'));
  const empty = { category: 'LAPTOP', brand: '', modelName: '', releaseYear: '', replacementCost: '', specs: '' };
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState<number>();
  const { error, run } = useSave(reload);
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const body = { ...form, releaseYear: form.releaseYear ? Number(form.releaseYear) : null, replacementCost: Number(form.replacementCost), specs: textToSpecs(form.specs) };
    if (await run(() => (editId ? put(`/api/admin/device-models/${editId}`, body) : post('/api/admin/device-models', body)))) { setForm(empty); setEditId(undefined); }
  };
  return (
    <div className="grid-2 align-start">
      <Card title={editId ? 'Edit device model' : 'Add device model'}>
        <form className="stack" onSubmit={submit}>
          <ErrorBox message={error} />
          <div className="grid-2">
            <Field label="Category"><select value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })}>{Object.entries(DEVICE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
            <Field label="Brand"><input required value={form.brand} onChange={(e) => setForm({ ...form, brand: e.target.value })} /></Field>
            <Field label="Model name"><input required value={form.modelName} onChange={(e) => setForm({ ...form, modelName: e.target.value })} /></Field>
            <Field label="Release year"><input type="number" value={form.releaseYear} onChange={(e) => setForm({ ...form, releaseYear: e.target.value })} /></Field>
            <Field label="Replacement cost (₹)"><input type="number" required min={1} value={form.replacementCost} onChange={(e) => setForm({ ...form, replacementCost: e.target.value })} /></Field>
          </div>
          <Field label="Fitment specs" hint="One key=value per line, e.g. battery_connector=L22B4PC0"><textarea rows={5} value={form.specs} onChange={(e) => setForm({ ...form, specs: e.target.value })} /></Field>
          <div className="row gap"><button className="btn btn-primary">{editId ? 'Save' : 'Add'}</button>{editId && <button type="button" className="btn btn-secondary" onClick={() => { setEditId(undefined); setForm(empty); }}>Cancel</button>}</div>
        </form>
      </Card>
      <Card title={`Device models (${data?.length ?? 0})`}>
        {loading ? <Spinner /> : <div className="table-wrap scroll"><table>
          <thead><tr><th>Model</th><th>Category</th><th>New price</th><th /></tr></thead>
          <tbody>{data?.map((m) => (
            <tr key={m.id}><td>{m.brand} {m.modelName}<div className="muted small">{Object.keys(m.specs).length} specs</div></td><td>{DEVICE_LABELS[m.category]}</td><td>{inr(m.replacementCost)}</td>
              <td className="nowrap">
                <button className="icon-btn" aria-label="Edit" onClick={() => { setEditId(m.id); setForm({ category: m.category, brand: m.brand, modelName: m.modelName, releaseYear: String(m.releaseYear ?? ''), replacementCost: String(m.replacementCost), specs: specsToText(m.specs) }); }}><Pencil size={14} /></button>
                <button className="icon-btn" aria-label="Delete" onClick={() => confirm('Delete this model?') && run(() => del(`/api/admin/device-models/${m.id}`))}><Trash2 size={14} /></button>
              </td></tr>
          ))}</tbody>
        </table></div>}
      </Card>
    </div>
  );
}

function PartsTab({ repairCats }: { repairCats: EnumOption[] }) {
  const { data, loading, reload } = useApi(() => get<Part[]>('/api/parts/search'));
  const empty = { name: '', partNumber: '', category: 'SCREEN', deviceCategory: 'LAPTOP', brand: '', quality: 'COMPATIBLE', price: '', stock: '0', supplierName: '', warrantyMonths: '3', description: '', specs: '' };
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState<number>();
  const { error, run } = useSave(reload);
  const f = (k: keyof typeof empty) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const body = { ...form, price: Number(form.price), stock: Number(form.stock), warrantyMonths: Number(form.warrantyMonths), specs: textToSpecs(form.specs) };
    if (await run(() => (editId ? put(`/api/admin/parts/${editId}`, body) : post('/api/admin/parts', body)))) { setForm(empty); setEditId(undefined); }
  };
  return (
    <div className="grid-2 align-start">
      <Card title={editId ? 'Edit part' : 'Add part'}>
        <form className="stack" onSubmit={submit}>
          <ErrorBox message={error} />
          <div className="grid-2">
            <Field label="Name"><input required value={form.name} onChange={f('name')} /></Field>
            <Field label="Part number"><input required value={form.partNumber} onChange={f('partNumber')} /></Field>
            <Field label="Part type"><select value={form.category} onChange={f('category')}>{repairCats.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}</select></Field>
            <Field label="For device type"><select value={form.deviceCategory} onChange={f('deviceCategory')}>{Object.entries(DEVICE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
            <Field label="Brand"><input value={form.brand} onChange={f('brand')} /></Field>
            <Field label="Quality"><select value={form.quality} onChange={f('quality')}>{['OEM', 'COMPATIBLE', 'REFURBISHED'].map((q) => <option key={q}>{q}</option>)}</select></Field>
            <Field label="Price (₹)"><input type="number" min={1} required value={form.price} onChange={f('price')} /></Field>
            <Field label="Stock"><input type="number" min={0} value={form.stock} onChange={f('stock')} /></Field>
            <Field label="Supplier"><input value={form.supplierName} onChange={f('supplierName')} /></Field>
            <Field label="Warranty (months)"><input type="number" min={0} value={form.warrantyMonths} onChange={f('warrantyMonths')} /></Field>
          </div>
          <Field label="Specs" hint="key=value per line. Prefix fitment requirements with fit:, e.g. fit:display_panel=15.6-FHD-144-eDP40"><textarea rows={4} value={form.specs} onChange={f('specs')} /></Field>
          <div className="row gap"><button className="btn btn-primary">{editId ? 'Save' : 'Add'}</button>{editId && <button type="button" className="btn btn-secondary" onClick={() => { setEditId(undefined); setForm(empty); }}>Cancel</button>}</div>
        </form>
      </Card>
      <Card title={`Spare parts (${data?.length ?? 0})`}>
        {loading ? <Spinner /> : <div className="table-wrap scroll"><table>
          <thead><tr><th>Part</th><th>Type</th><th>Price</th><th>Stock</th><th /></tr></thead>
          <tbody>{data?.map((p) => (
            <tr key={p.id}><td>{p.name}<div className="muted small">{p.partNumber} · {p.quality}</div></td><td>{p.categoryLabel}</td><td>{inr(p.price)}</td>
              <td>{p.stock < 3 ? <Badge tone="warning">{p.stock}</Badge> : p.stock}</td>
              <td className="nowrap">
                <button className="icon-btn" aria-label="Edit" onClick={() => { setEditId(p.id); setForm({ name: p.name, partNumber: p.partNumber, category: p.category, deviceCategory: p.deviceCategory, brand: p.brand ?? '', quality: p.quality, price: String(p.price), stock: String(p.stock), supplierName: p.supplierName ?? '', warrantyMonths: String(p.warrantyMonths), description: p.description ?? '', specs: specsToText(p.specs) }); }}><Pencil size={14} /></button>
                <button className="icon-btn" aria-label="Delete" onClick={() => confirm('Delete this part?') && run(() => del(`/api/admin/parts/${p.id}`))}><Trash2 size={14} /></button>
              </td></tr>
          ))}</tbody>
        </table></div>}
      </Card>
    </div>
  );
}

function CompatibilityTab() {
  const models = useApi(() => get<DeviceModel[]>('/api/catalog/models'));
  const [modelId, setModelId] = useState('');
  const records = useApi(() => get<CompatibilityRecord[]>(`/api/admin/compatibility${qs({ deviceModelId: modelId })}`), [modelId]);
  const model = models.data?.find((m) => m.id === Number(modelId));
  const parts = useApi(() => (model ? get<Part[]>(`/api/parts/search${qs({ deviceCategory: model.category })}`) : Promise.resolve([] as Part[])), [model?.id]);
  const [partId, setPartId] = useState('');
  const [verified, setVerified] = useState(true);
  const [notes, setNotes] = useState('');
  const { error, run } = useSave(records.reload);
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (await run(() => post('/api/admin/compatibility', { deviceModelId: Number(modelId), partId: Number(partId), verified, notes }))) { setPartId(''); setNotes(''); }
  };
  return (
    <div className="grid-2 align-start">
      <Card title="Link a part to a device model">
        <form className="stack" onSubmit={submit}>
          <ErrorBox message={error} />
          <Field label="Device model"><select required value={modelId} onChange={(e) => setModelId(e.target.value)}><option value="">All models…</option>{models.data?.map((m) => <option key={m.id} value={m.id}>{m.brand} {m.modelName}</option>)}</select></Field>
          <Field label="Part"><select required value={partId} onChange={(e) => setPartId(e.target.value)} disabled={!model}><option value="">Select…</option>{parts.data?.map((p) => <option key={p.id} value={p.id}>{p.name} ({p.partNumber})</option>)}</select></Field>
          <label className="check"><input type="checkbox" checked={verified} onChange={(e) => setVerified(e.target.checked)} /> Verified fit</label>
          <Field label="Notes"><input value={notes} onChange={(e) => setNotes(e.target.value)} /></Field>
          <button className="btn btn-primary" disabled={!model || !partId}>Save record</button>
          <p className="muted small">Records are also verified automatically when a repair using the part is completed.</p>
        </form>
      </Card>
      <Card title={`Compatibility records (${records.data?.length ?? 0})`}>
        {records.loading ? <Spinner /> : <div className="table-wrap scroll"><table>
          <thead><tr><th>Device model</th><th>Part</th><th>Status</th><th /></tr></thead>
          <tbody>{records.data?.map((c) => (
            <tr key={c.id}><td>{c.deviceModelName}</td><td>{c.partName}<div className="muted small">{c.notes}</div></td>
              <td>{c.verified ? <Badge tone="success">Verified</Badge> : <Badge tone="info">Listed</Badge>}</td>
              <td><button className="icon-btn" aria-label="Delete" onClick={() => confirm('Delete this record?') && run(() => del(`/api/admin/compatibility/${c.id}`))}><Trash2 size={14} /></button></td></tr>
          ))}</tbody>
        </table></div>}
      </Card>
    </div>
  );
}

function RulesTab({ repairCats }: { repairCats: EnumOption[] }) {
  const { data, loading, reload } = useApi(() => get<DiagnosisRule[]>('/api/admin/diagnosis-rules'));
  const empty: DiagnosisRule = { deviceCategory: 'LAPTOP', symptomCode: '', symptomLabel: '', repairCategory: 'SCREEN', weight: 5, keywords: '' };
  const [form, setForm] = useState<DiagnosisRule>(empty);
  const { error, run } = useSave(reload);
  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const body = { ...form, symptomCode: form.symptomCode.toUpperCase().replace(/[^A-Z0-9]+/g, '_') };
    if (await run(() => (form.id ? put(`/api/admin/diagnosis-rules/${form.id}`, body) : post('/api/admin/diagnosis-rules', body)))) setForm(empty);
  };
  return (
    <div className="grid-2 align-start">
      <Card title={form.id ? 'Edit rule' : 'Add diagnosis rule'}>
        <form className="stack" onSubmit={submit}>
          <ErrorBox message={error} />
          <div className="grid-2">
            <Field label="Device type"><select value={form.deviceCategory ?? ''} onChange={(e) => setForm({ ...form, deviceCategory: (e.target.value || null) as DiagnosisRule['deviceCategory'] })}><option value="">All devices</option>{Object.entries(DEVICE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}</select></Field>
            <Field label="Symptom code"><input required value={form.symptomCode} onChange={(e) => setForm({ ...form, symptomCode: e.target.value })} placeholder="SCREEN_FLICKER" /></Field>
            <Field label="Symptom label"><input required value={form.symptomLabel} onChange={(e) => setForm({ ...form, symptomLabel: e.target.value })} /></Field>
            <Field label="Points to"><select value={form.repairCategory} onChange={(e) => setForm({ ...form, repairCategory: e.target.value })}>{repairCats.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}</select></Field>
            <Field label="Weight (1-10)"><input type="number" min={1} max={10} value={form.weight} onChange={(e) => setForm({ ...form, weight: Number(e.target.value) })} /></Field>
            <Field label="Keywords" hint="Comma separated"><input value={form.keywords ?? ''} onChange={(e) => setForm({ ...form, keywords: e.target.value })} /></Field>
          </div>
          <div className="row gap"><button className="btn btn-primary">{form.id ? 'Save' : 'Add rule'}</button>{form.id && <button type="button" className="btn btn-secondary" onClick={() => setForm(empty)}>Cancel</button>}</div>
        </form>
      </Card>
      <Card title={`Rules (${data?.length ?? 0})`}>
        {loading ? <Spinner /> : <div className="table-wrap scroll"><table>
          <thead><tr><th>Symptom</th><th>Device</th><th>Category</th><th>Weight</th><th /></tr></thead>
          <tbody>{data?.map((r) => (
            <tr key={r.id}><td>{r.symptomLabel}<div className="muted small">{r.symptomCode}</div></td><td>{r.deviceCategory ? DEVICE_LABELS[r.deviceCategory] : 'All'}</td>
              <td>{humanize(r.repairCategory)}</td><td>{r.weight}</td>
              <td className="nowrap"><button className="icon-btn" aria-label="Edit" onClick={() => setForm(r)}><Pencil size={14} /></button>
                <button className="icon-btn" aria-label="Delete" onClick={() => confirm('Delete this rule?') && run(() => del(`/api/admin/diagnosis-rules/${r.id}`))}><Trash2 size={14} /></button></td></tr>
          ))}</tbody>
        </table></div>}
      </Card>
    </div>
  );
}
