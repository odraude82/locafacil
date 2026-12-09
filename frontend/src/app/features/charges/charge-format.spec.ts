import {
  chargeComposition,
  chargeSituation,
  formatReferenceMonth,
  lateNotice,
  paidShortfall,
  paidSummary,
} from './charge-format';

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

describe('pagamento da parcela (spec 007)', () => {
  const brl = (v: number) => `R$ ${v.toFixed(2)}`;

  it('CA-007.16: atraso mostra dias, multa e juros; sem atraso, nada', () => {
    expect(lateNotice({ daysLate: 15, lateFee: 192, interest: 9.6 }, brl)).toBe(
      'Pago com 15 dias de atraso: multa R$ 192.00 + juros R$ 9.60 (percentuais do contrato).',
    );
    expect(lateNotice({ daysLate: 1, lateFee: 0, interest: 0.33 }, brl)).toBe(
      'Pago com 1 dia de atraso: multa R$ 0.00 + juros R$ 0.33 (percentuais do contrato).',
    );
    expect(lateNotice({ daysLate: 0, lateFee: 0, interest: 0 }, brl)).toBeNull();
  });

  it('CA-007.18: parcela paga mostra data e valor, e a diferença quando recebeu menos', () => {
    const paid = { amount: 1920, paidAt: '2027-02-25', paidAmount: 2121.6 };
    expect(paidSummary(paid, brl)).toBe('Paga em 25/02/2027 — R$ 2121.60');
    expect(paidShortfall(paid, brl)).toBeNull();
    expect(paidShortfall({ ...paid, paidAmount: 1920 }, brl)).toBeNull();
    expect(paidShortfall({ ...paid, paidAmount: 1800 }, brl)).toBe(
      'R$ 120.00 a menos que o valor da parcela.',
    );
  });
});
