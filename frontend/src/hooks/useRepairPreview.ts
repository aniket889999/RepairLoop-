import { useEffect, useMemo, useState } from 'react';
import { post } from '../api/client';
import type { CostEstimate, DiagnosisFinding } from '../api/types';
import { useDebouncedValue } from './useDebouncedValue';

export interface PreviewInput {
  deviceModelId?: number;
  symptoms: string[];
  description: string;
  partId?: number;
}

/**
 * Live diagnosis + cost estimate for a repair that has not been submitted yet.
 * Both calls are debounced and stale responses are ignored.
 */
export function useRepairPreview(input: PreviewInput) {
  const key = useMemo(() => JSON.stringify(input), [input]);
  const debounced = useDebouncedValue(key, 400);
  const [diagnosis, setDiagnosis] = useState<DiagnosisFinding[]>([]);
  const [estimate, setEstimate] = useState<CostEstimate>();
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    const p = JSON.parse(debounced) as PreviewInput;
    if (!p.deviceModelId || (!p.symptoms.length && p.description.trim().length < 4)) {
      setDiagnosis([]);
      setEstimate(undefined);
      return;
    }
    let live = true;
    setLoading(true);
    Promise.all([
      post<DiagnosisFinding[]>('/api/diagnosis/preview', { deviceModelId: p.deviceModelId, symptoms: p.symptoms, description: p.description }),
      post<CostEstimate>('/api/analysis/cost-estimate', p),
    ]).then(([d, e]) => {
      if (live) { setDiagnosis(d); setEstimate(e); }
    }).catch(() => {}).finally(() => { if (live) setLoading(false); });
    return () => { live = false; };
  }, [debounced]);

  return { diagnosis, estimate, loading };
}
