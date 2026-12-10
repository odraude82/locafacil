export type AdjustmentIndex = 'IPCA' | 'IGPM' | 'NONE';
export type LeaseStatus = 'ACTIVE' | 'ENDED';

export interface Lease {
  id: number;
  property: { id: number; title: string };
  tenant: { id: number; name: string };
  rentAmount: number;
  dueDay: number;
  /** Datas em ISO: "2027-01-15". */
  startDate: string;
  durationMonths: number;
  endDate: string;
  adjustmentIndex: AdjustmentIndex;
  lateFeePct: number | null;
  monthlyInterestPct: number | null;
  chargeCondo: boolean;
  chargeIptu: boolean;
  status: LeaseStatus;
  endedOn: string | null;
  /** PDF do contrato, só os metadados (spec 004b). */
  document: LeaseDocument | null;
}

export interface LeaseDocument {
  filename: string;
  sizeBytes: number;
  uploadedAt: string;
}

export interface LeaseRequest {
  /** Só na criação: imóvel e inquilino não mudam depois. */
  propertyId?: number;
  tenantId?: number;
  rentAmount: number;
  dueDay: number;
  startDate: string;
  durationMonths: number;
  adjustmentIndex: AdjustmentIndex;
  lateFeePct: number | null;
  monthlyInterestPct: number | null;
  chargeCondo: boolean;
  chargeIptu: boolean;
}

export const ADJUSTMENT_INDEX_LABELS: Record<AdjustmentIndex, string> = {
  IPCA: 'IPCA',
  IGPM: 'IGP-M',
  NONE: 'Sem reajuste',
};
