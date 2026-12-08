/** CPF e telefone: validação e formatação no navegador (o backend valida de novo). */

export function isValidCpf(input: string): boolean {
  const cpf = input.replace(/[.\-\s]/g, '');
  if (!/^\d{11}$/.test(cpf) || /^(\d)\1{10}$/.test(cpf)) {
    return false;
  }
  const digit = (length: number) => {
    let sum = 0;
    for (let i = 0; i < length; i++) {
      sum += Number(cpf[i]) * (length + 1 - i);
    }
    const rest = (sum * 10) % 11;
    return rest === 10 ? 0 : rest;
  };
  return digit(9) === Number(cpf[9]) && digit(10) === Number(cpf[10]);
}

/** Telefone com DDD, com ou sem +55 e pontuação. */
export function isValidPhone(input: string): boolean {
  let digits = input.replace(/\D/g, '');
  if (digits.length === 10 || digits.length === 11) {
    digits = '55' + digits;
  }
  return (
    (digits.length === 12 || digits.length === 13) && digits.startsWith('55') && digits[2] !== '0'
  );
}

/** "+5511987654321" -> "(11) 98765-4321"; "+551134567890" -> "(11) 3456-7890". */
export function formatPhone(e164: string): string {
  const local = e164.replace(/^\+55/, '');
  const ddd = local.slice(0, 2);
  const number = local.slice(2);
  const split = number.length - 4;
  return `(${ddd}) ${number.slice(0, split)}-${number.slice(split)}`;
}
