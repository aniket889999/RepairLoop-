import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { ApiError, get } from '../api/client';
import type { EnumOption, Role } from '../api/types';
import { homeFor, useAuth } from '../auth/AuthContext';
import { LocationPicker, type LatLng } from '../components/LocationPicker';
import { Card, ErrorBox, Field } from '../components/ui';

export function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [role, setRole] = useState<Role>('CUSTOMER');
  const [form, setForm] = useState({ fullName: '', email: '', password: '', phone: '', businessName: '', city: '', yearsExperience: 1, labourRate: 500 });
  const [skills, setSkills] = useState<string[]>([]);
  const [deviceCats, setDeviceCats] = useState<string[]>([]);
  const [location, setLocation] = useState<LatLng>();
  const [repairCats, setRepairCats] = useState<EnumOption[]>([]);
  const [deviceOptions, setDeviceOptions] = useState<EnumOption[]>([]);
  const [error, setError] = useState<string>();
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    void get<EnumOption[]>('/api/catalog/repair-categories').then(setRepairCats);
    void get<EnumOption[]>('/api/catalog/device-categories').then(setDeviceOptions);
  }, []);

  const set = (k: keyof typeof form) => (e: { target: { value: string } }) => setForm({ ...form, [k]: e.target.value });
  const toggle = (list: string[], setList: (v: string[]) => void, code: string) =>
    setList(list.includes(code) ? list.filter((c) => c !== code) : [...list, code]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(undefined);
    setFieldErrors({});
    try {
      const payload: Record<string, unknown> = { fullName: form.fullName, email: form.email, password: form.password, phone: form.phone, role };
      if (role === 'TECHNICIAN') {
        Object.assign(payload, {
          businessName: form.businessName, city: form.city, yearsExperience: Number(form.yearsExperience),
          labourRate: Number(form.labourRate), skills, deviceCategories: deviceCats,
          latitude: location?.lat, longitude: location?.lng,
        });
      }
      const user = await register(payload);
      navigate(homeFor(user.role));
    } catch (err) {
      setError((err as Error).message);
      if (err instanceof ApiError) setFieldErrors(err.fieldErrors);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="narrow wide">
      <Card title="Create your account">
        <form onSubmit={submit} className="stack">
          <div className="segmented">
            {(['CUSTOMER', 'TECHNICIAN'] as Role[]).map((r) => (
              <button type="button" key={r} className={role === r ? 'active' : ''} onClick={() => setRole(r)}>
                {r === 'CUSTOMER' ? 'I need a repair' : 'I am a repair technician'}
              </button>
            ))}
          </div>
          <ErrorBox message={error} />
          <div className="grid-2">
            <Field label="Full name" error={fieldErrors.fullName}><input required value={form.fullName} onChange={set('fullName')} /></Field>
            <Field label="Phone" error={fieldErrors.phone}><input value={form.phone} onChange={set('phone')} placeholder="Optional" /></Field>
            <Field label="Email" error={fieldErrors.email}><input type="email" required value={form.email} onChange={set('email')} /></Field>
            <Field label="Password" error={fieldErrors.password} hint="At least 8 characters"><input type="password" required minLength={8} value={form.password} onChange={set('password')} /></Field>
          </div>
          {role === 'TECHNICIAN' && (
            <>
              <div className="grid-2">
                <Field label="Business name"><input value={form.businessName} onChange={set('businessName')} /></Field>
                <Field label="City / area"><input value={form.city} onChange={set('city')} /></Field>
                <Field label="Years of experience"><input type="number" min={0} max={60} value={form.yearsExperience} onChange={set('yearsExperience')} /></Field>
                <Field label="Labour rate (₹ per hour)"><input type="number" min={0} value={form.labourRate} onChange={set('labourRate')} /></Field>
              </div>
              <Field label="Devices you repair">
                <div className="chips">{deviceOptions.map((o) => (
                  <button type="button" key={o.code} className={`chip ${deviceCats.includes(o.code) ? 'on' : ''}`} onClick={() => toggle(deviceCats, setDeviceCats, o.code)}>{o.label}</button>))}
                </div>
              </Field>
              <Field label="Repair skills">
                <div className="chips">{repairCats.map((o) => (
                  <button type="button" key={o.code} className={`chip ${skills.includes(o.code) ? 'on' : ''}`} onClick={() => toggle(skills, setSkills, o.code)}>{o.label}</button>))}
                </div>
              </Field>
              <Field label="Workshop location"><LocationPicker value={location} onChange={setLocation} /></Field>
            </>
          )}
          <button className="btn btn-primary" disabled={busy}>{busy ? 'Creating account…' : 'Create account'}</button>
          <p className="muted">Already registered? <Link to="/login">Sign in</Link></p>
        </form>
      </Card>
    </div>
  );
}
