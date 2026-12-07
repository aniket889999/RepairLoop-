import { Trash2 } from 'lucide-react';
import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { del, get, post } from '../../api/client';
import type { Device, DeviceModel } from '../../api/types';
import { useApi } from '../../api/useApi';
import { DeviceModelPicker } from '../../components/DeviceModelPicker';
import { Card, Empty, ErrorBox, Field, Spinner } from '../../components/ui';
import { DEVICE_LABELS, inr } from '../../lib/format';

export function Devices() {
  const { data, loading, error, reload } = useApi(() => get<Device[]>('/api/devices'));
  const [model, setModel] = useState<DeviceModel>();
  const [nickname, setNickname] = useState('');
  const [serial, setSerial] = useState('');
  const [year, setYear] = useState('');
  const [formError, setFormError] = useState<string>();

  const add = async (e: FormEvent) => {
    e.preventDefault();
    if (!model) return;
    setFormError(undefined);
    try {
      await post('/api/devices', { deviceModelId: model.id, nickname, serialNumber: serial, purchaseYear: year ? Number(year) : undefined });
      setModel(undefined); setNickname(''); setSerial(''); setYear('');
      await reload();
    } catch (err) {
      setFormError((err as Error).message);
    }
  };
  const remove = async (id: number) => {
    if (!confirm('Remove this device?')) return;
    try { await del(`/api/devices/${id}`); await reload(); } catch (err) { alert((err as Error).message); }
  };

  return (
    <div className="stack">
      <div className="page-head"><h1>My devices</h1></div>
      <Card title="Add a device">
        <form onSubmit={add} className="stack">
          <DeviceModelPicker value={model} onChange={setModel} />
          <div className="grid-3">
            <Field label="Nickname"><input value={nickname} onChange={(e) => setNickname(e.target.value)} placeholder="e.g. Work laptop" /></Field>
            <Field label="Serial number"><input value={serial} onChange={(e) => setSerial(e.target.value)} placeholder="Optional" /></Field>
            <Field label="Purchase year"><input type="number" min={1990} max={2100} value={year} onChange={(e) => setYear(e.target.value)} /></Field>
          </div>
          <ErrorBox message={formError} />
          <button className="btn btn-primary" disabled={!model}>Add device</button>
        </form>
      </Card>
      <ErrorBox message={error} />
      {loading ? <Spinner /> : !data?.length ? <Empty>No devices yet.</Empty> : (
        <div className="part-grid">
          {data.map((d) => (
            <div key={d.id} className="part-card">
              <div className="muted small">{DEVICE_LABELS[d.model.category]}</div>
              <h3>{d.nickname || `${d.model.brand} ${d.model.modelName}`}</h3>
              <div className="small">{d.model.brand} {d.model.modelName}{d.purchaseYear ? ` · bought ${d.purchaseYear}` : ''}</div>
              <div className="small muted">New price approx. {inr(d.model.replacementCost)}</div>
              <div className="row gap">
                <Link to={`/repairs/new?device=${d.id}`} className="btn btn-primary btn-sm">Request repair</Link>
                <button className="icon-btn" aria-label="Remove device" onClick={() => remove(d.id)}><Trash2 size={16} /></button>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
