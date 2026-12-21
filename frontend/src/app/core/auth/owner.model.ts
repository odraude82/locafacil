export type PixKeyType = 'CPF' | 'CNPJ' | 'EMAIL' | 'PHONE' | 'RANDOM';

export interface Owner {
  name: string;
  email: string;
  pixKeyType: PixKeyType | null;
  pixKey: string | null;
  /** Imóveis ativos que a conta pode ter (spec 011). */
  propertyLimit: number;
}

export interface SignupRequest {
  name: string;
  email: string;
  password: string;
  inviteCode: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export interface OwnerUpdate {
  name: string;
  pixKeyType: PixKeyType | null;
  pixKey: string | null;
}

export const PIX_KEY_TYPE_LABELS: Record<PixKeyType, string> = {
  CPF: 'CPF',
  CNPJ: 'CNPJ',
  EMAIL: 'E-mail',
  PHONE: 'Celular',
  RANDOM: 'Chave aleatória',
};
