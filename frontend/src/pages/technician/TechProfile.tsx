import { useEffect, useState, type FormEvent } from 'react';
import { get, put } from '../../api/client';
import type { EnumOption, Technician } from '../../api/types';
import { LocationPicker } from '../../components/LocationPicker';
import { Card, ErrorBox, Field, Spinner } from '../../components/ui';

export function TechProfile() {
  const [t, setT] = useState<Technician>();
  const [skillsOpt, setSkillsOpt] = useState<EnumOption[]>([]);
  const [deviceOpt, setDeviceOpt] = useState<EnumOption[]>([]);
  const [msg, setMsg] = useState<string>();
  const [error, setError] = useState<string>();

  useEffect(() => {
    void get<Technician>('/api/technician/me').then(setT);
    void get<EnumOption[]>('/api/catalog/repair-categories').then(setSkillsOpt);
    void get<EnumOption[]>('/api/catalog/device-categories').then(setDeviceOpt);
  }, []);
  if (!t) return <Spinner />;

  const upd = (patch: Partial<Technician>) => setT({ ...t, ...patch });
  const toggle = <K extends 'skills' | 'deviceCategories'>(key: K, code: string) => {
    const list = t[key] as string[];
    upd({ [key]: list.includes(code) ? list.filter((c) => c !== code) : [...list, code] } as Partial<Technician>);
  };
  const save = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    try {
      setT(await put<Technician>('/api/technician/me', t));
      setMsg('Profile saved');
      setTimeout(() => setMsg(undefined), 2500);
    } catch (err) { setError((err as Error).message); }
  };

  return (
    <Card title="My technician profile">
      <form className="stack" onSubmit={save}>
        <ErrorBox message={error} />
        {msg && <div className="alert alert-success">{msg}</div>}
        <div className="grid-2">
          <Field label="Business name"><input required value={t.businessName} onChange={(e) => upd({ businessName: e.target.value })} /></Field>
          <Field label="City / area"><input value={t.city ?? ''} onChange={(e) => upd({ city: e.target.value })} /></Field>
          <Field label="Years of experience"><input type="number" min={0} max={60} value={t.yearsExperience} onChange={(e) => upd({ yearsExperience: Number(e.target.value) })} /></Field>
          <Field label="Labour rate (₹/hour)"><input type="number" min={0} value={t.labourRate} onChange={(e) => upd({ labourRate: Number(e.target.value) })} /></Field>
          <Field label="Maximum active jobs"><input type="number" min={1} max={50} value={t.maxActiveJobs} onChange={(e) => upd({ maxActiveJobs: Number(e.target.value) })} /></Field>
          <Field label="Availability">
            <label className="check"><input type="checkbox" checked={t.available} onChange={(e) => upd({ available: e.target.checked })} /> Accepting new jobs</label>
          </Field>
        </div>
        <Field label="About"><textarea rows={3} value={t.bio ?? ''} onChange={(e) => upd({ bio: e.target.value })} /></Field>
        <Field label="Devices you repair"><div className="chips">{deviceOpt.map((o) => (
          <button type="button" key={o.code} className={`chip ${t.deviceCategories.includes(o.code as never) ? 'on' : ''}`} onClick={() => toggle('deviceCategories', o.code)}>{o.label}</button>))}</div></Field>
        <Field label="Skills"><div className="chips">{skillsOpt.map((o) => (
          <button type="button" key={o.code} className={`chip ${t.skills.includes(o.code) ? 'on' : ''}`} onClick={() => toggle('skills', o.code)}>{o.label}</button>))}</div></Field>
        <Field label="Workshop location">
          <LocationPicker value={t.latitude != null && t.longitude != null ? { lat: t.latitude, lng: t.longitude } : undefined}
            onChange={(v) => upd({ latitude: v?.lat, longitude: v?.lng })} />
        </Field>
        <button className="btn btn-primary">Save profile</button>
      </form>
    </Card>
  );
}
