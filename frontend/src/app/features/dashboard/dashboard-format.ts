const MONTHS = [
  'janeiro',
  'fevereiro',
  'março',
  'abril',
  'maio',
  'junho',
  'julho',
  'agosto',
  'setembro',
  'outubro',
  'novembro',
  'dezembro',
];

/** "2027-03-01" -> "março". */
export function monthName(iso: string): string {
  return MONTHS[Number(iso.split('-')[1]) - 1];
}

/** "1 parcela", "3 parcelas". */
export function plural(count: number, singular: string, pluralForm: string): string {
  return `${count} ${count === 1 ? singular : pluralForm}`;
}

/** "1 dia de atraso", "10 dias de atraso". */
export function daysLateText(days: number): string {
  return `${plural(days, 'dia', 'dias')} de atraso`;
}

/** Soma em centavos, para não acumular erro de ponto flutuante. */
export function sumAmounts(charges: { amount: number }[]): number {
  return charges.reduce((cents, c) => cents + Math.round(c.amount * 100), 0) / 100;
}
