import { describe, expect, it } from 'vitest';
import { humanize, inr, pct, statusTone } from './format';

describe('format helpers', () => {
  it('formats rupees in the Indian numbering system', () => {
    expect(inr(1250000)).toBe('₹12,50,000');
    expect(inr(null)).toBe('—');
  });
  it('humanizes enum codes', () => {
    expect(humanize('CHARGING_PORT')).toBe('Charging port');
    expect(humanize(undefined)).toBe('—');
  });
  it('maps statuses to tones', () => {
    expect(statusTone('COMPLETED')).toBe('success');
    expect(statusTone('QUOTATION_PROVIDED')).toBe('warning');
    expect(statusTone('INSPECTION')).toBe('info');
  });
  it('formats ratios as percentages', () => {
    expect(pct(0.756)).toBe('76%');
  });
});
