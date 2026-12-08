/**
 * Regras de datas do contrato (spec 004), espelhando o backend (LeaseTerms).
 * Datas como texto ISO "aaaa-mm-dd", o formato do <input type="date"> e da API.
 */

/** Último dia do contrato: início + prazo − 1 dia; mês sem o dia de início usa o último dia (R-004.6). */
export function leaseEndDate(startIso: string, months: number): string | null {
  const start = parseIsoDate(startIso);
  if (!start || !Number.isInteger(months) || months < 1) {
    return null;
  }
  const [y, m, d] = start;
  const totalMonths = m - 1 + months;
  const year = y + Math.floor(totalMonths / 12);
  const month = (totalMonths % 12) + 1;
  const day = Math.min(d, daysInMonth(year, month));
  // Date.UTC normaliza o dia 0 para o último dia do mês anterior.
  const end = new Date(Date.UTC(year, month - 1, day - 1));
  return end.toISOString().slice(0, 10);
}

/** "2029-07-14" -> "14/07/2029". */
export function formatIsoDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

/** Data de hoje (fuso do navegador) em ISO. */
export function todayIso(): string {
  const now = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

function parseIsoDate(iso: string): [number, number, number] | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso);
  if (!match) {
    return null;
  }
  const [y, m, d] = [Number(match[1]), Number(match[2]), Number(match[3])];
  return m >= 1 && m <= 12 && d >= 1 && d <= daysInMonth(y, m) ? [y, m, d] : null;
}

function daysInMonth(year: number, month: number): number {
  return new Date(Date.UTC(year, month, 0)).getUTCDate();
}
