import type { DeviceCategory, RepairStatus } from '../api/types';

const inrFormatter = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 });

export const inr = (v?: number | null) => (v === undefined || v === null ? '—' : inrFormatter.format(v));

export const date = (iso?: string) =>
  iso ? new Date(iso).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }) : '—';

export const dateTime = (iso?: string) =>
  iso ? new Date(iso).toLocaleString('en-IN', { day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) : '—';

/** "CHARGING_PORT" -> "Charging port" */
export const humanize = (code?: string | null) =>
  code ? code.charAt(0) + code.slice(1).toLowerCase().replaceAll('_', ' ') : '—';

export const DEVICE_LABELS: Record<DeviceCategory, string> = {
  SMARTPHONE: 'Smartphone', LAPTOP: 'Laptop', TABLET: 'Tablet', TELEVISION: 'Television',
  REFRIGERATOR: 'Refrigerator', WASHING_MACHINE: 'Washing machine', AIR_CONDITIONER: 'Air conditioner',
};

export const LIFECYCLE: { status: RepairStatus; label: string }[] = [
  { status: 'SUBMITTED', label: 'Request Submitted' },
  { status: 'TECHNICIAN_ASSIGNED', label: 'Technician Assigned' },
  { status: 'INSPECTION', label: 'Device Inspection' },
  { status: 'QUOTATION_PROVIDED', label: 'Quotation Provided' },
  { status: 'IN_PROGRESS', label: 'Repair in Progress' },
  { status: 'COMPLETED', label: 'Repair Completed' },
];

export function statusTone(status: RepairStatus) {
  switch (status) {
    case 'COMPLETED': return 'success';
    case 'CANCELLED': return 'muted';
    case 'IN_PROGRESS': case 'TECHNICIAN_ASSIGNED': case 'INSPECTION': return 'info';
    case 'QUOTATION_PROVIDED': return 'warning';
    default: return 'neutral';
  }
}

export const pct = (v: number) => `${Math.round(v * 100)}%`;

export const SPEC_KEY = (k: string) => humanize(k.replace(/^fit:/, ''));
