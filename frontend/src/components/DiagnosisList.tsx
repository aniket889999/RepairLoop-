import { ListChecks } from 'lucide-react';
import type { DiagnosisFinding } from '../api/types';
import { Badge, ScoreBar } from './ui';

const LEVEL_TONE = { HIGH: 'success', MEDIUM: 'warning', LOW: 'muted' } as const;

/**
 * Rule-based diagnosis: each possible problem with its confidence, why it was suggested
 * (the matching symptoms and keywords) and what to do next.
 */
export function DiagnosisList({ findings, showSteps = true }: { findings: DiagnosisFinding[]; showSteps?: boolean }) {
  if (!findings.length) return <p className="muted">Select symptoms or describe the problem to see likely causes.</p>;
  return (
    <div className="stack-sm">
      {findings.map((f, i) => (
        <div key={f.category} className="finding">
          <div className="row between wrap">
            <strong>{i + 1}. {f.problem}</strong>
            <Badge tone={LEVEL_TONE[f.confidenceLevel]}>{f.confidenceLevel.toLowerCase()} confidence</Badge>
          </div>
          <ScoreBar label={f.label} value={f.confidence / 100} />
          <p className="small"><strong>Why:</strong> {f.explanation}</p>
          {showSteps && i === 0 && f.nextSteps.length > 0 && (
            <div className="next-steps">
              <div className="small"><ListChecks size={14} /> <strong>Suggested next steps</strong></div>
              <ol className="small">{f.nextSteps.map((s) => <li key={s}>{s}</li>)}</ol>
            </div>
          )}
        </div>
      ))}
      <p className="muted small">Scores come from weighted symptom rules, not AI. A technician confirms the fault during inspection.</p>
    </div>
  );
}
