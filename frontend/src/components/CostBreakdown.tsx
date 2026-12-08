import type { CostEstimate } from '../api/types';
import { inr } from '../lib/format';

/** Parts + labour + additional charges = total, with the basis of each line. */
export function CostBreakdown({ estimate, compact = false }: { estimate: CostEstimate; compact?: boolean }) {
  return (
    <div className="cost">
      <div className="cost-total">
        <span className="cost-amount">{inr(estimate.total)}</span>
        <span className="muted small">likely range {inr(estimate.low)} – {inr(estimate.high)}</span>
      </div>
      <table className="cost-table">
        <tbody>
          {estimate.lines.map((l) => (
            <tr key={l.code}>
              <th>{l.label}{!compact && <div className="muted small">{l.basis}</div>}</th>
              <td>{inr(l.amount)}</td>
            </tr>
          ))}
        </tbody>
        <tfoot>
          <tr><th>Parts {inr(estimate.partsCost)} + labour {inr(estimate.labourCost)} + additional {inr(estimate.additionalCost)}</th><td><strong>{inr(estimate.total)}</strong></td></tr>
        </tfoot>
      </table>
      <p className="muted small">Platform estimate for {estimate.repairLabel.toLowerCase()} · {estimate.labourHours} h standard labour.
        The technician confirms the final price after inspecting the device.</p>
    </div>
  );
}
