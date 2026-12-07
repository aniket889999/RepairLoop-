import { CheckCircle2, GitCompare, ShieldCheck } from 'lucide-react';
import { useEffect, useState } from 'react';
import { get, post, qs } from '../api/client';
import type { CompareResponse, CompatiblePart, DeviceModel, EnumOption } from '../api/types';
import { DeviceModelPicker } from '../components/DeviceModelPicker';
import { Badge, Card, Empty, ErrorBox, Field, Spinner } from '../components/ui';
import { SPEC_KEY, inr } from '../lib/format';

const MATCH_TONE = { VERIFIED: 'success', LISTED: 'info', SPEC_MATCH: 'warning' } as const;
const MATCH_LABEL = { VERIFIED: 'Verified fit', LISTED: 'Listed fit', SPEC_MATCH: 'Spec match' };

/** Module 3: compatible spare-parts finder with side-by-side comparison. */
export function PartsFinder() {
  const [model, setModel] = useState<DeviceModel>();
  const [category, setCategory] = useState('');
  const [categories, setCategories] = useState<EnumOption[]>([]);
  const [results, setResults] = useState<CompatiblePart[]>();
  const [selected, setSelected] = useState<number[]>([]);
  const [comparison, setComparison] = useState<CompareResponse>();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();

  useEffect(() => { void get<EnumOption[]>('/api/catalog/repair-categories').then(setCategories); }, []);
  useEffect(() => {
    setResults(undefined);
    setSelected([]);
    setComparison(undefined);
    if (!model) return;
    setLoading(true);
    get<CompatiblePart[]>(`/api/parts/compatible${qs({ deviceModelId: model.id, category })}`)
      .then(setResults).catch((e) => setError(e.message)).finally(() => setLoading(false));
  }, [model, category]);

  const toggle = (id: number) =>
    setSelected((s) => (s.includes(id) ? s.filter((x) => x !== id) : s.length < 4 ? [...s, id] : s));
  const compare = async () =>
    setComparison(await post<CompareResponse>('/api/parts/compare', { partIds: selected, deviceModelId: model?.id }));

  return (
    <div className="stack">
      <div className="page-head"><h1>Compatible spare parts</h1><p className="muted">Choose your device to see parts that fit it, with the reason each one matches.</p></div>
      <Card>
        <DeviceModelPicker value={model} onChange={setModel} />
        <Field label="Part type">
          <select value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="">All part types</option>
            {categories.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
          </select>
        </Field>
      </Card>
      <ErrorBox message={error} />
      {loading && <Spinner />}
      {results && results.length === 0 && <Empty>No compatible parts found for this device and part type yet.</Empty>}
      {results && results.length > 0 && (
        <Card title={`${results.length} compatible part${results.length > 1 ? 's' : ''} for ${model?.brand} ${model?.modelName}`}
          actions={<button className="btn btn-primary btn-sm" disabled={selected.length < 2} onClick={compare}><GitCompare size={14} /> Compare ({selected.length})</button>}>
          <div className="part-grid">
            {results.map((r) => (
              <div key={r.part.id} className={`part-card ${selected.includes(r.part.id) ? 'selected' : ''}`}>
                <div className="row between">
                  <Badge tone={MATCH_TONE[r.matchType]}>{r.matchType === 'VERIFIED' ? <ShieldCheck size={12} /> : <CheckCircle2 size={12} />} {MATCH_LABEL[r.matchType]} · {r.matchScore}</Badge>
                  <Badge>{r.part.quality}</Badge>
                </div>
                <h3>{r.part.name}</h3>
                <div className="muted small">{r.part.partNumber} · {r.part.brand} · {r.part.categoryLabel}</div>
                <div className="price">{inr(r.part.price)}</div>
                <div className="small">{r.inStock ? `${r.part.stock} in stock` : 'Out of stock'} · {r.part.warrantyMonths} mo warranty · {r.part.supplierName}</div>
                <ul className="reasons">{r.reasons.map((x) => <li key={x}>{x}</li>)}</ul>
                <label className="check"><input type="checkbox" checked={selected.includes(r.part.id)} onChange={() => toggle(r.part.id)} /> Compare</label>
              </div>
            ))}
          </div>
        </Card>
      )}
      {comparison && (
        <Card title="Comparison">
          <div className="table-wrap">
            <table>
              <thead><tr><th />{comparison.parts.map((p) => <th key={p.id}>{p.name}</th>)}</tr></thead>
              <tbody>
                <tr><th>Price</th>{comparison.parts.map((p) => <td key={p.id}>{inr(p.price)} {p.id === comparison.cheapestPartId && <Badge tone="success">Cheapest</Badge>}</td>)}</tr>
                <tr><th>Quality</th>{comparison.parts.map((p) => <td key={p.id}>{p.quality}</td>)}</tr>
                <tr><th>Warranty</th>{comparison.parts.map((p) => <td key={p.id}>{p.warrantyMonths} months {p.id === comparison.longestWarrantyPartId && <Badge tone="info">Longest</Badge>}</td>)}</tr>
                <tr><th>Stock</th>{comparison.parts.map((p) => <td key={p.id}>{p.stock}</td>)}</tr>
                <tr><th>Fit</th>{comparison.parts.map((p) => { const f = comparison.fitment[p.id]; return <td key={p.id}>{f ? `${MATCH_LABEL[f.matchType]} (${f.matchScore})` : 'Not compatible'}</td>; })}</tr>
                {comparison.specKeys.map((k) => (
                  <tr key={k}><th>{SPEC_KEY(k)}</th>{comparison.parts.map((p) => <td key={p.id}>{p.specs[k] ?? '—'}</td>)}</tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}
    </div>
  );
}
