import { daysLateText, monthName, plural, sumAmounts } from './dashboard-format';

describe('monthName', () => {
  it('mostra o nome do mês por extenso', () => {
    expect(monthName('2027-03-01')).toBe('março');
    expect(monthName('2026-12-01')).toBe('dezembro');
  });
});

describe('plural', () => {
  it('usa o singular só para 1', () => {
    expect(plural(1, 'parcela', 'parcelas')).toBe('1 parcela');
    expect(plural(0, 'parcela', 'parcelas')).toBe('0 parcelas');
    expect(plural(3, 'pagamento', 'pagamentos')).toBe('3 pagamentos');
  });
});

describe('daysLateText', () => {
  it('mostra os dias de atraso', () => {
    expect(daysLateText(1)).toBe('1 dia de atraso');
    expect(daysLateText(10)).toBe('10 dias de atraso');
  });
});

describe('sumAmounts', () => {
  it('soma sem erro de arredondamento', () => {
    expect(sumAmounts([{ amount: 0.1 }, { amount: 0.2 }])).toBe(0.3);
    expect(sumAmounts([{ amount: 800 }, { amount: 1200 }, { amount: 1920 }])).toBe(3920);
    expect(sumAmounts([])).toBe(0);
  });
});
