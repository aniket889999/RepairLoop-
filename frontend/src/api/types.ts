// Mirrors the backend DTOs (com.repairloop.web.dto).

export type Role = 'CUSTOMER' | 'TECHNICIAN' | 'ADMIN';
export type DeviceCategory =
  | 'SMARTPHONE' | 'LAPTOP' | 'TABLET' | 'TELEVISION' | 'REFRIGERATOR' | 'WASHING_MACHINE' | 'AIR_CONDITIONER';
export type RepairCategory = string;
export type RepairStatus =
  | 'SUBMITTED' | 'TECHNICIAN_ASSIGNED' | 'INSPECTION' | 'QUOTATION_PROVIDED' | 'IN_PROGRESS' | 'COMPLETED'
  | 'CANCELLED';
export type EstimateStatus = 'PENDING' | 'ACCEPTED' | 'REJECTED' | 'WITHDRAWN' | 'EXPIRED';
export type PartQuality = 'OEM' | 'COMPATIBLE' | 'REFURBISHED';
export type MatchType = 'VERIFIED' | 'LISTED' | 'SPEC_MATCH';
export type Availability = 'IN_STOCK' | 'LOW_STOCK' | 'OUT_OF_STOCK';
export type AssignmentStatus = 'ACTIVE' | 'DECLINED' | 'RELEASED' | 'COMPLETED' | 'CANCELLED';

export interface User {
  id: number; fullName: string; email: string; phone?: string; role: Role; enabled: boolean;
  createdAt: string; technicianId?: number | null;
}
export interface AuthResponse { token: string; expiresInSeconds: number; user: User }
export interface ClientConfig { demoMode: boolean; emailEnabled: boolean }
export interface EnumOption { code: string; label: string }

export interface DeviceModel {
  id: number; category: DeviceCategory; brand: string; modelName: string; releaseYear?: number;
  replacementCost: number; specs: Record<string, string>;
}
export interface Device {
  id: number; nickname?: string; serialNumber?: string; purchaseYear?: number; model: DeviceModel; createdAt: string;
}
export interface Symptom { code: string; label: string }
export interface DiagnosisFinding {
  category: RepairCategory; label: string; problem: string; confidence: number;
  confidenceLevel: 'HIGH' | 'MEDIUM' | 'LOW'; partBased: boolean; explanation: string; evidence: string[];
  nextSteps: string[];
}
export interface DiagnosisRule {
  id?: number; deviceCategory: DeviceCategory | null; symptomCode: string; symptomLabel: string;
  repairCategory: RepairCategory; weight: number; keywords?: string;
}

export interface Part {
  id: number; name: string; partNumber: string; category: RepairCategory; categoryLabel: string;
  deviceCategory: DeviceCategory; brand?: string; quality: PartQuality; price: number; stock: number;
  supplierName?: string; warrantyMonths: number; description?: string; specs: Record<string, string>;
}
export interface CompatiblePart {
  part: Part; matchType: MatchType; matchScore: number; reasons: string[]; inStock: boolean; availability: Availability;
}
export interface PriceStat {
  category: RepairCategory; label: string; options: number; min: number; max: number; average: number;
  cheapestPartId: number; longestWarrantyPartId: number;
}
export interface PartFinderResult {
  deviceModelId: number; deviceModelName: string; totalCompatible: number; parts: CompatiblePart[];
  priceComparison: PriceStat[];
}
export interface CompareResponse {
  parts: Part[]; specKeys: string[]; cheapestPartId: number; longestWarrantyPartId: number;
  fitment: Record<string, CompatiblePart | null>;
}
export interface CompatibilityRecord {
  id: number; deviceModelId: number; deviceModelName: string; partId: number; partName: string;
  partNumber: string; verified: boolean; notes?: string;
}

export interface Technician {
  id: number; userId: number; name: string; businessName: string; bio?: string; city?: string;
  latitude?: number; longitude?: number; yearsExperience: number; labourRate: number; available: boolean;
  maxActiveJobs: number; verified: boolean; avgRating: number; ratingCount: number; completedJobs: number;
  skills: RepairCategory[]; deviceCategories: DeviceCategory[];
}
export interface Review { id: number; rating: number; comment?: string; customerName: string; createdAt: string }
export interface Recommendation {
  rank: number; technician: Technician; score: number; breakdown: Record<string, number>;
  distanceKm?: number | null; estimatedCost: number; reasons: string[]; activeJobs: number;
}

export interface RepairSummary {
  id: number; title: string; status: RepairStatus; statusLabel: string; step: number; deviceName: string;
  deviceCategory: DeviceCategory; primaryCategory?: RepairCategory; customerName: string;
  technicianId?: number; technicianName?: string; estimatedTotal?: number | null; quotedTotal?: number | null;
  acceptedTotal?: number | null;
  createdAt: string; updatedAt: string;
}
export interface Tracking {
  fromStatus?: RepairStatus; toStatus: RepairStatus; label: string; note?: string; changedBy: string; createdAt: string;
}
export interface Estimate {
  id: number; repairRequestId: number; repairTitle: string; technicianId: number; technicianName: string;
  businessName: string; technicianRating: number; partId?: number; partName?: string; labourCost: number;
  partsCost: number; additionalCharges: number; additionalChargesNote?: string; totalCost: number;
  inspectionFindings?: string; estimatedDays: number; warrantyDays: number; notes?: string;
  status: EstimateStatus; validUntil: string; createdAt: string;
}
export type RepairAction =
  | 'CANCEL' | 'ASSIGN' | 'APPROVE_QUOTATION' | 'REJECT_QUOTATION' | 'REVIEW' | 'UPLOAD_IMAGES'
  | 'START_INSPECTION' | 'DECLINE' | 'SEND_QUOTATION' | 'COMPLETE';
export interface CostLine { code: string; label: string; amount: number; basis: string }
export interface CostEstimate {
  repairCategory: RepairCategory; repairLabel: string; partId?: number | null; partName?: string | null;
  partsCost: number; labourCost: number; additionalCost: number; total: number; low: number; high: number;
  labourHours: number; lines: CostLine[]; rateSource: string;
}
export interface CostComparison {
  estimated: number; quoted: number; difference: number; differencePct: number;
  verdict: 'IN_LINE' | 'ABOVE_ESTIMATE' | 'BELOW_ESTIMATE'; explanation: string;
  lines: { label: string; estimated: number; quoted: number }[];
}
export interface Assignment {
  id: number; technicianId: number; technicianName: string; businessName: string; status: AssignmentStatus;
  matchScore?: number | null; estimatedCost?: number | null; assignedBy: string; note?: string;
  createdAt: string; endedAt?: string | null;
}
export interface RepairDetail {
  summary: RepairSummary; description: string; symptoms: string[]; images: string[]; device: Device;
  latitude?: number; longitude?: number; diagnosisConfidence?: number; diagnosis: DiagnosisFinding[];
  costEstimate?: CostEstimate | null; costComparison?: CostComparison | null; tracking: Tracking[];
  quotations: Estimate[]; assignments: Assignment[]; review?: Review | null; allowedActions: RepairAction[];
}
export interface Impact {
  devicesRepaired: number; devicesSaved: number; activeRepairs: number; cancelledRepairs: number;
  successRate: number; ewasteAvoidedKg: number; co2AvoidedKg: number; customerSavings: number;
  averageRepairCost: number; byCategory: { category: DeviceCategory; label: string; repaired: number; ewasteKg: number; co2Kg: number }[];
  lastSixMonths: { month: string; repaired: number }[]; assumptions: string[];
}

export interface RepairReplaceResult {
  repairCost: number; replacementCost: number; saving: number; savingPercent: number;
  repairToReplaceRatio: number; deviceAgeYears?: number; estimatedCurrentValue: number;
  typicalLifespanYears: number; recommendation: 'REPAIR' | 'CONSIDER' | 'REPLACE'; explanation: string;
  ewasteAvoidedKg: number; co2AvoidedKg: number; disclaimer: string;
}
export interface RepairVsReplace { deviceName: string; costSource: string; analysis: RepairReplaceResult }

export interface Stats {
  totalUsers: number; customers: number; technicians: number; devices: number; deviceModels: number; parts: number;
  compatibilityRecords: number; lowStockParts: number; totalRepairs: number; completedRepairs: number;
  repairsByStatus: Record<string, number>; repairsByCategory: Record<string, number>; averageRepairCost: number;
  estimatedCustomerSavings: number; ewasteAvoidedKg: number; co2AvoidedKg: number;
}
export interface Notification { id: number; title: string; message: string; link?: string; read: boolean; createdAt: string }
