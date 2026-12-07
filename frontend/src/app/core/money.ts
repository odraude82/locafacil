/**
 * Valores em reais digitados pelo usuário. Aceita o formato brasileiro ("1.234,56") e também
 * ponto como separador decimal ("85.50"), comum em quem copia valores de outros lugares.
 */
const MONEY = /^\d{1,3}(\.\d{3})*(,\d{1,2})?$|^\d+(,\d{1,2})?$|^\d+(\.\d{1,2})?$/;

export function isValidMoney(input: string): boolean {
  const value = input.trim();
  return value === '' || MONEY.test(value);
}

/** Converte para número; texto vazio vira null (campo opcional). Lança erro se inválido. */
export function parseMoney(input: string): number | null {
  const value = input.trim();
  if (value === '') {
    return null;
  }
  if (!MONEY.test(value)) {
    throw new Error(`Valor inválido: ${input}`);
  }
  if (value.includes(',')) {
    return Number(value.replaceAll('.', '').replace(',', '.'));
  }
  // Sem vírgula: ponto seguido de 1 ou 2 dígitos no fim é decimal; senão, separa milhares.
  return /\.\d{1,2}$/.test(value) ? Number(value) : Number(value.replaceAll('.', ''));
}

/** Formata para edição no campo: 1234.5 -> "1234,50". */
export function formatMoneyInput(value: number | null): string {
  return value === null ? '' : value.toFixed(2).replace('.', ',');
}
