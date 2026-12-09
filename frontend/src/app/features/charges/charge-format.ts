import { Charge } from './charge.model';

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
