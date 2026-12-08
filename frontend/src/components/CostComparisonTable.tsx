import type { CostComparison } from '../api/types';
import { inr } from '../lib/format';
import { Badge } from './ui';

const VERDICT = {
  IN_LINE: { tone: 'success', label: 'In line with estimate' },
  ABOVE_ESTIMATE: { tone: 'warning', label: 'Above estimate' },
  BELOW_ESTIMATE: { tone: 'info', label: 'Below estimate' },
} as const;

/** Platform estimate vs the technician's final quotation, line by line. */
export function CostComparisonTable({ comparison }: { comparison: CostComparison }) {
  const v = VERDICT[comparison.verdict];
  const sign = comparison.difference > 0 ? '+' : '';
  return (
    <div className="stack-sm">
      <div className="row gap wrap">
        <Badge tone={v.tone}>{v.label}</Badge>
        <span className="small">{sign}{inr(comparison.difference)} ({sign}{comparison.differencePct}%)</span>
      </div>
      <div className="table-wrap"><table>
        <thead><tr><th /><th>Estimate</th><th>Quotation</th><th>Difference</th></tr></thead>
        <tbody>
          {comparison.lines.filter((l) => l.label !== 'Total').map((l) => (
            <tr key={l.label}><th>{l.label}</th><td>{inr(l.estimated)}</td><td>{inr(l.quoted)}</td>
              <td>{l.quoted - l.estimated > 0 ? '+' : ''}{inr(l.quoted - l.estimated)}</td></tr>
          ))}
          <tr className="row-total"><th>Total</th><td>{inr(comparison.estimated)}</td><td><strong>{inr(comparison.quoted)}</strong></td>
            <td>{sign}{inr(comparison.difference)}</td></tr>
        </tbody>
      </table></div>
      <p className="muted small">{comparison.explanation}</p>
    </div>
  );
}
