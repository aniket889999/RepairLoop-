import { useEffect, useState } from 'react';
import { get, qs } from '../api/client';
import type { DeviceCategory, DeviceModel, EnumOption } from '../api/types';
import { Field } from './ui';

/** Category -> brand -> model cascading selector backed by the catalog API. */
export function DeviceModelPicker({ value, onChange }:
  { value?: DeviceModel; onChange: (m?: DeviceModel) => void }) {
  const [categories, setCategories] = useState<EnumOption[]>([]);
  const [category, setCategory] = useState<DeviceCategory | ''>(value?.category ?? '');
  const [brands, setBrands] = useState<string[]>([]);
  const [brand, setBrand] = useState(value?.brand ?? '');
  const [models, setModels] = useState<DeviceModel[]>([]);

  useEffect(() => { void get<EnumOption[]>('/api/catalog/device-categories').then(setCategories); }, []);
  useEffect(() => {
    setBrands([]);
    if (category) void get<string[]>(`/api/catalog/brands${qs({ category })}`).then(setBrands);
  }, [category]);
  useEffect(() => {
    setModels([]);
    if (category && brand) void get<DeviceModel[]>(`/api/catalog/models${qs({ category, brand })}`).then(setModels);
  }, [category, brand]);

  return (
    <div className="grid-3">
      <Field label="Device category">
        <select value={category} onChange={(e) => { setCategory(e.target.value as DeviceCategory); setBrand(''); onChange(undefined); }}>
          <option value="">Select…</option>
          {categories.map((c) => <option key={c.code} value={c.code}>{c.label}</option>)}
        </select>
      </Field>
      <Field label="Brand">
        <select value={brand} disabled={!category} onChange={(e) => { setBrand(e.target.value); onChange(undefined); }}>
          <option value="">Select…</option>
          {brands.map((b) => <option key={b}>{b}</option>)}
        </select>
      </Field>
      <Field label="Model">
        <select value={value?.id ?? ''} disabled={!brand}
          onChange={(e) => onChange(models.find((m) => m.id === Number(e.target.value)))}>
          <option value="">Select…</option>
          {models.map((m) => <option key={m.id} value={m.id}>{m.modelName}{m.releaseYear ? ` (${m.releaseYear})` : ''}</option>)}
        </select>
      </Field>
    </div>
  );
}
