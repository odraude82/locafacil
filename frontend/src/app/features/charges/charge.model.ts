export type ChargeStatus = 'PENDING' | 'PAID' | 'CANCELED';

export interface Charge {
  id: number;
  /** Competência: sempre dia 1, em ISO ("2027-01-01"). */
  referenceMonth: string;
  periodStart: string;
  periodEnd: string;
  dueDate: string;
  rentAmount: number;
  condoAmount: number;
  iptuAmount: number;
  amount: number;
  status: ChargeStatus;
  /** Calculado pela API: PENDING com vencimento antes de hoje. */
  overdue: boolean;
  paidAt: string | null;
  paidAmount: number | null;
}

/** Valor da parcela se paga em `date`, com multa e juros do contrato (spec 007, R-007.5). */
export interface AmountDue {
  date: string;
  daysLate: number;
  amount: number;
  lateFee: number;
  interest: number;
  total: number;
}

export interface PaymentRequest {
  paidAt: string;
  paidAmount: number;
}
