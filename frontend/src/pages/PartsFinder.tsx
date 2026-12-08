import { CheckCircle2, GitCompare, ShieldCheck, X } from 'lucide-react';
import { useEffect, useState } from 'react';
import { get, post, qs } from '../api/client';
import type { CompareResponse, DeviceModel, EnumOption, PartFinderResult, PartQuality } from '../api/types';
import { DeviceModelPicker } from '../components/DeviceModelPicker';
import { Badge, Card, Empty, ErrorBox, Field, Spinner } from '../components/ui';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { SPEC_KEY, inr } from '../lib/format';
import { useAppDispatch, useAppSelector } from '../store';
import { MAX_COMPARE, clearCompare, modelChosen, togglePart } from '../store/compareSlice';
import { AvailabilityBadge } from './RepairDetail';

const MATCH_TONE = { VERIFIED: 'success', LISTED: 'info', SPEC_MATCH: 'warning' } as const;
const MATCH_LABEL = { VERIFIED: 'Verified fit', LISTED: 'Listed fit', SPEC_MATCH: 'Spec match' };

interface Filters { category: string; q: string; quality: '' | PartQuality; inStockOnly: boolean; maxPrice: string; sort: string }
const NO_FILTERS: Filters = { category: '', q: '', quality: '', inStockOnly: false, maxPrice: '', sort: 'BEST_MATCH' };

/** Module 3: spare-parts finder. Only parts compatible with the chosen model are shown. */
export function PartsFinder() {
  const dispatch = useAppDispatch();
  const selected = useAppSelector((s) => s.compare.partIds);
  const [model, setModel] = useState<DeviceModel>();
  const [filters, setFilters] = useState<Filters>(NO_FILTERS);
  const [categories, setCategories] = useState<EnumOption[]>([]);
  const [result, setResult] = useState<PartFinderResult>();
  const [comparison, setComparison] = useState<CompareResponse>();
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();
  const q = useDebouncedValue(filters.q, 300);
  const maxPrice = useDebouncedValue(filters.maxPrice, 300);

  useEffect(() => { void get<EnumOption[]>('/api/catalog/repair-categories').then(setCategories); }, []);
  useEffect(() => { dispatch(modelChosen(model?.id ?? null)); setComparison(undefined); }, [model, dispatch]);
  useEffect(() => {
    if (!model) { setResult(undefined); return; }
    setLoading(true);
    setError(undefined);
    get<PartFinderResult>(`/api/parts/finder${qs({
      deviceModelId: model.id, category: filters.category, q, quality: filters.quality,
      inStockOnly: filters.inStockOnly ? 'true' : undefined, maxPrice, sort: filters.sort,
    })}`).then(setResult).catch((e) => setError(e.message)).finally(() => setLoading(false));
  }, [model, filters.category, filters.quality, filters.inStockOnly, filters.sort, q, maxPrice]);

  const set = <K extends keyof Filters>(k: K, v: Filters[K]) => setFilters((f) => ({ ...f, [k]: v }));
  const compare = async () =>
    setComparison(await post<CompareResponse>('/api/parts/compare', { partIds: selected, deviceModelId: model?.id }));

  return (
    <div className="stack">
      <div className="page-head"><h1>Compatible spare parts</h1><p className="muted">Choose your device; only parts that fit it are listed, with the reason each one matches.</p></div>
      <Card>
        <DeviceModelPicker value={model} onChange={setModel} />
        {model && (
          <div className="filters">
            <Field label="Search"><input value={filters.q} onChange={(e) => set('q', e.target.value)} placeholder="Name, part number or brand" /></Field>
            <Field label="Part type">
              <select value={filters.category} onChange={(e) => set('category', e.target.value)}>
                <option value="">All part types</option>
                {categories.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
              </select>
            </Field>
            <Field label="Quality">
              <select value={filters.quality} onChange={(e) => set('quality', e.target.value as Filters['quality'])}>
                <option value="">Any quality</option><option value="OEM">OEM</option><option value="COMPATIBLE">Compatible</option><option value="REFURBISHED">Refurbished</option>
              </select>
            </Field>
            <Field label="Max price (₹)"><input type="number" min={0} value={filters.maxPrice} onChange={(e) => set('maxPrice', e.target.value)} /></Field>
            <Field label="Sort by">
              <select value={filters.sort} onChange={(e) => set('sort', e.target.value)}>
                <option value="BEST_MATCH">Best match</option><option value="PRICE_ASC">Price: low to high</option>
                <option value="PRICE_DESC">Price: high to low</option><option value="WARRANTY">Longest warranty</option>
              </select>
            </Field>
            <label className="check"><input type="checkbox" checked={filters.inStockOnly} onChange={(e) => set('inStockOnly', e.target.checked)} /> In stock only</label>
            <button className="btn btn-link btn-sm" onClick={() => setFilters(NO_FILTERS)}>Reset filters</button>
          </div>
        )}
      </Card>
      <ErrorBox message={error} />
      {loading && !result && <Spinner />}

      {result && result.priceComparison.length > 0 && (
        <Card title="Price comparison by part type">
          <div className="table-wrap"><table className="table-responsive">
            <thead><tr><th>Part type</th><th>Options</th><th>Lowest</th><th>Average</th><th>Highest</th></tr></thead>
            <tbody>{result.priceComparison.map((s) => (
              <tr key={s.category}><td data-label="Part type">{s.label}</td><td data-label="Options">{s.options}</td>
                <td data-label="Lowest"><strong>{inr(s.min)}</strong></td><td data-label="Average">{inr(s.average)}</td><td data-label="Highest">{inr(s.max)}</td></tr>
            ))}</tbody>
          </table></div>
        </Card>
      )}

      {result && result.parts.length === 0 && (
        <Empty>{result.totalCompatible ? 'No compatible part matches these filters.' : 'No compatible parts listed for this device yet.'}</Empty>
      )}
      {result && result.parts.length > 0 && (
        <Card title={`${result.parts.length} of ${result.totalCompatible} compatible parts for ${result.deviceModelName}`}
          actions={<div className="row gap">
            {selected.length > 0 && <button className="btn btn-link btn-sm" onClick={() => { dispatch(clearCompare()); setComparison(undefined); }}><X size={14} /> Clear</button>}
            <button className="btn btn-primary btn-sm" disabled={selected.length < 2} onClick={compare}><GitCompare size={14} /> Compare ({selected.length}/{MAX_COMPARE})</button>
          </div>}>
          <div className="part-grid">
            {result.parts.map((r) => {
              const cheapest = result.priceComparison.find((s) => s.category === r.part.category)?.cheapestPartId === r.part.id;
              return (
                <div key={r.part.id} className={`part-card ${selected.includes(r.part.id) ? 'selected' : ''}`}>
                  <div className="row between wrap">
                    <Badge tone={MATCH_TONE[r.matchType]}>{r.matchType === 'VERIFIED' ? <ShieldCheck size={12} /> : <CheckCircle2 size={12} />} {MATCH_LABEL[r.matchType]} · {r.matchScore}</Badge>
                    <Badge>{r.part.quality}</Badge>
                  </div>
                  <h3>{r.part.name}</h3>
                  <div className="muted small">{r.part.partNumber} · {r.part.brand} · {r.part.categoryLabel}</div>
                  <div className="price">{inr(r.part.price)} {cheapest && <Badge tone="success">Lowest price</Badge>}</div>
                  <div className="row gap wrap small"><AvailabilityBadge value={r.availability} stock={r.part.stock} /> {r.part.warrantyMonths} mo warranty · {r.part.supplierName}</div>
                  <ul className="reasons">{r.reasons.map((x) => <li key={x}>{x}</li>)}</ul>
                  <label className="check"><input type="checkbox" checked={selected.includes(r.part.id)}
                    disabled={!selected.includes(r.part.id) && selected.length >= MAX_COMPARE}
                    onChange={() => dispatch(togglePart(r.part.id))} /> Compare</label>
                </div>
              );
            })}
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
