import { formatMoneyInput, isValidMoney, parseMoney } from './money';

describe('parseMoney', () => {
  it.each([
    ['85', 85],
    ['85,5', 85.5],
    ['85,50', 85.5],
    ['1.234,56', 1234.56],
    ['1234,56', 1234.56],
    ['85.50', 85.5],
    ['1.234', 1234],
    ['1.234.567', 1234567],
    [' 420,00 ', 420],
  ])('reads %s as %d', (input, expected) => {
    expect(parseMoney(input)).toBe(expected);
  });

  it('treats an empty field as no value', () => {
    expect(parseMoney('  ')).toBeNull();
  });

  it.each(['abc', '-10', '10,555', '1,234.56', '12.34.5'])('rejects %s', (input) => {
    expect(isValidMoney(input)).toBe(false);
    expect(() => parseMoney(input)).toThrow();
  });
});

describe('formatMoneyInput', () => {
  it('uses comma and two decimals', () => {
    expect(formatMoneyInput(1234.5)).toBe('1234,50');
    expect(formatMoneyInput(null)).toBe('');
  });
});
