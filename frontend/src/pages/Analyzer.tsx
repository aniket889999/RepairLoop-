import { useState, type FormEvent } from 'react';
import { post } from '../api/client';
import type { DeviceModel, RepairVsReplace } from '../api/types';
import { DeviceModelPicker } from '../components/DeviceModelPicker';
import { RepairReplaceCard } from '../components/RepairReplaceCard';
import { Card, ErrorBox, Field } from '../components/ui';

/** Module 6: standalone repair-vs-replace analyser. */
export function Analyzer() {
  const [model, setModel] = useState<DeviceModel>();
  const [repairCost, setRepairCost] = useState('3000');
  const [replacementCost, setReplacementCost] = useState('');
  const [purchaseYear, setPurchaseYear] = useState('');
  const [result, setResult] = useState<RepairVsReplace>();
  const [error, setError] = useState<string>();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setError(undefined);
    try {
      setResult(await post<RepairVsReplace>('/api/analysis/repair-vs-replace', {
        deviceModelId: model?.id, repairCost: Number(repairCost),
        replacementCost: replacementCost ? Number(replacementCost) : undefined,
        purchaseYear: purchaseYear ? Number(purchaseYear) : undefined,
      }));
    } catch (err) {
      setError((err as Error).message);
    }
  };

  return (
    <div className="stack">
      <div className="page-head"><h1>Repair vs replace</h1><p className="muted">Compare a repair quote with the cost of a new device.</p></div>
      <div className="grid-2 align-start">
        <Card title="Your device">
          <form onSubmit={submit} className="stack">
            <DeviceModelPicker value={model} onChange={(m) => { setModel(m); setReplacementCost(m ? String(m.replacementCost) : ''); }} />
            <div className="grid-3">
              <Field label="Repair cost (₹)"><input type="number" min={0} required value={repairCost} onChange={(e) => setRepairCost(e.target.value)} /></Field>
              <Field label="Replacement cost (₹)" hint="Pre-filled from catalogue"><input type="number" min={1} required value={replacementCost} onChange={(e) => setReplacementCost(e.target.value)} /></Field>
              <Field label="Purchase year"><input type="number" min={1990} max={2100} value={purchaseYear} onChange={(e) => setPurchaseYear(e.target.value)} placeholder={model?.releaseYear ? String(model.releaseYear) : ''} /></Field>
            </div>
            <ErrorBox message={error} />
            <button className="btn btn-primary" disabled={!model}>Analyse</button>
          </form>
        </Card>
        <Card title="Result">{result ? <RepairReplaceCard data={result} /> : <p className="muted">Select a device and enter a repair cost.</p>}</Card>
      </div>
    </div>
  );
}
