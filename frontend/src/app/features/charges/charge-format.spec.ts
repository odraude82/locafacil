import { chargeComposition, chargeSituation, formatReferenceMonth } from './charge-format';

describe('formatReferenceMonth', () => {
  it('mostra mês abreviado e ano', () => {
    expect(formatReferenceMonth('2027-01-01')).toBe('jan/2027');
    expect(formatReferenceMonth('2026-12-01')).toBe('dez/2026');
  });
});

describe('chargeSituation', () => {
  it('traduz o status, com atraso calculado pela API', () => {
    expect(chargeSituation({ status: 'PENDING', overdue: false })).toBe('A vencer');
    expect(chargeSituation({ status: 'PENDING', overdue: true })).toBe('Em atraso');
    expect(chargeSituation({ status: 'PAID', overdue: false })).toBe('Paga');
    expect(chargeSituation({ status: 'CANCELED', overdue: false })).toBe('Cancelada');
  });
});

describe('chargeComposition', () => {
  const brl = (v: number) => `R$ ${v.toFixed(2)}`;

  it('só aparece quando há condomínio ou IPTU', () => {
    expect(chargeComposition({ rentAmount: 1500, condoAmount: 0, iptuAmount: 0 }, brl)).toBeNull();
    expect(chargeComposition({ rentAmount: 1500, condoAmount: 420, iptuAmount: 0 }, brl)).toBe(
      'Aluguel R$ 1500.00 + condomínio R$ 420.00',
    );
    expect(chargeComposition({ rentAmount: 1500, condoAmount: 420, iptuAmount: 85.5 }, brl)).toBe(
      'Aluguel R$ 1500.00 + condomínio R$ 420.00 + IPTU R$ 85.50',
    );
  });
});
