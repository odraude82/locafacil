import { formatIsoDate, leaseEndDate } from './lease-terms';

describe('leaseEndDate', () => {
  it('CA-004.6: término é início + prazo em meses − 1 dia', () => {
    expect(leaseEndDate('2027-01-15', 30)).toBe('2029-07-14');
    expect(leaseEndDate('2027-01-31', 1)).toBe('2027-02-27');
    expect(leaseEndDate('2027-03-01', 12)).toBe('2028-02-29');
    expect(leaseEndDate('2027-12-01', 1)).toBe('2027-12-31');
  });

  it('devolve null com data ou prazo inválidos', () => {
    expect(leaseEndDate('', 30)).toBeNull();
    expect(leaseEndDate('2027-02-30', 30)).toBeNull();
    expect(leaseEndDate('2027-01-15', 0)).toBeNull();
    expect(leaseEndDate('2027-01-15', 1.5)).toBeNull();
  });
});

describe('formatIsoDate', () => {
  it('mostra no formato brasileiro', () => {
    expect(formatIsoDate('2029-07-14')).toBe('14/07/2029');
  });
});
