import { Charge } from '../charges/charge.model';

/** Parcela do painel: a da lista do contrato, mais contrato, imóvel e inquilino (spec 008). */
export interface DashboardCharge extends Omit<Charge, 'paidAt' | 'paidAmount'> {
  leaseId: number;
  /** Apelido do imóvel, ou rua e número. */
  propertyLabel: string;
  tenantName: string;
  /** Só nas em atraso. */
  daysLate: number | null;
}

export interface Dashboard {
  today: string;
  /** Pagamentos com data no mês atual (R-008.3). */
  received: { month: string; total: number; count: number };
  /** Pendentes vencidas antes de hoje (R-008.4). */
  overdue: { total: number; count: number; charges: DashboardCharge[] };
  /** Pendentes com vencimento de `from` a `to` (R-008.5). */
  upcoming: { from: string; to: string; charges: DashboardCharge[] };
}
