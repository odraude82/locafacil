import { formatPhone, isValidCpf, isValidPhone } from './br-docs';

describe('isValidCpf', () => {
  it.each(['529.982.247-25', '52998224725', ' 529 982 247 25 '])('accepts %s', (cpf) => {
    expect(isValidCpf(cpf)).toBe(true);
  });

  it.each(['529.982.247-24', '111.111.111-11', '1234567890', 'abc'])('rejects %s', (cpf) => {
    expect(isValidCpf(cpf)).toBe(false);
  });
});

describe('isValidPhone', () => {
  it.each(['(11) 98765-4321', '+55 11 98765-4321', '1134567890'])('accepts %s', (phone) => {
    expect(isValidPhone(phone)).toBe(true);
  });

  it.each(['98765-4321', '(01) 98765-4321', '1234'])('rejects %s', (phone) => {
    expect(isValidPhone(phone)).toBe(false);
  });
});

describe('formatPhone', () => {
  it('formats mobile and landline numbers', () => {
    expect(formatPhone('+5511987654321')).toBe('(11) 98765-4321');
    expect(formatPhone('+551134567890')).toBe('(11) 3456-7890');
  });
});
