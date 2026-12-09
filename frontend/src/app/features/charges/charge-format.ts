import { formatIsoDate } from '../leases/lease-terms';
import { AmountDue, Charge } from './charge.model';

const MONTHS = ['jan', 'fev', 'mar', 'abr', 'mai', 'jun', 'jul', 'ago', 'set', 'out', 'nov', 'dez'];

/** "2027-01-01" -> "jan/2027". */
export function formatReferenceMonth(iso: string): string {
  const [year, month] = iso.split('-');
  return `${MONTHS[Number(month) - 1]}/${year}`;
}

export function chargeSituation(c: Pick<Charge, 'status' | 'overdue'>): string {
  switch (c.status) {
    case 'PAID':
      return 'Paga';
    case 'CANCELED':
      return 'Cancelada';
    default:
      return c.overdue ? 'Em atraso' : 'A vencer';
  }
}

/** "Aluguel R$ 1.500,00 + condomínio R$ 420,00"; null quando é só aluguel. */
export function chargeComposition(
  c: Pick<Charge, 'rentAmount' | 'condoAmount' | 'iptuAmount'>,
  money: (value: number) => string,
): string | null {
  if (c.condoAmount === 0 && c.iptuAmount === 0) {
    return null;
  }
  const parts = [`Aluguel ${money(c.rentAmount)}`];
  if (c.condoAmount > 0) {
    parts.push(`condomínio ${money(c.condoAmount)}`);
  }
  if (c.iptuAmount > 0) {
    parts.push(`IPTU ${money(c.iptuAmount)}`);
  }
  return parts.join(' + ');
}

/** "Pago com 15 dias de atraso: multa … + juros … (percentuais do contrato)."; null sem atraso. */
export function lateNotice(
  due: Pick<AmountDue, 'daysLate' | 'lateFee' | 'interest'>,
  money: (value: number) => string,
): string | null {
  if (due.daysLate <= 0) {
    return null;
  }
  const days = due.daysLate === 1 ? '1 dia' : `${due.daysLate} dias`;
  return (
    `Pago com ${days} de atraso: multa ${money(due.lateFee)} + juros ${money(due.interest)} ` +
    '(percentuais do contrato).'
  );
}

/** "Paga em 25/02/2027 — R$ 2.121,60". */
export function paidSummary(
  c: Pick<Charge, 'paidAt' | 'paidAmount'>,
  money: (value: number) => string,
): string {
  return `Paga em ${formatIsoDate(c.paidAt ?? '')} — ${money(c.paidAmount ?? 0)}`;
}

/** "R$ 120,00 a menos que o valor da parcela."; null quando recebeu o valor ou mais. */
export function paidShortfall(
  c: Pick<Charge, 'amount' | 'paidAmount'>,
  money: (value: number) => string,
): string | null {
  const missing = Math.round((c.amount - (c.paidAmount ?? 0)) * 100) / 100;
  return missing > 0 ? `${money(missing)} a menos que o valor da parcela.` : null;
}
