export type PropertyType = 'APARTMENT' | 'HOUSE' | 'COMMERCIAL' | 'OTHER';

export interface Property {
  id: number;
  nickname: string | null;
  type: PropertyType;
  street: string;
  number: string;
  complement: string | null;
  neighborhood: string | null;
  city: string;
  state: string;
  zipCode: string | null;
  iptuAmount: number | null;
  condoAmount: number | null;
  active: boolean;
}

export type PropertyRequest = Omit<Property, 'id' | 'active'>;

export const PROPERTY_TYPE_LABELS: Record<PropertyType, string> = {
  APARTMENT: 'Apartamento',
  HOUSE: 'Casa',
  COMMERCIAL: 'Comercial (sala, loja)',
  OTHER: 'Outro',
};

export const UFS = [
  'AC',
  'AL',
  'AP',
  'AM',
  'BA',
  'CE',
  'DF',
  'ES',
  'GO',
  'MA',
  'MT',
  'MS',
  'MG',
  'PA',
  'PB',
  'PR',
  'PE',
  'PI',
  'RJ',
  'RN',
  'RS',
  'RO',
  'RR',
  'SC',
  'SP',
  'SE',
  'TO',
] as const;

/** Nome curto para listas: o apelido, ou rua e número. */
export function propertyTitle(p: Pick<Property, 'nickname' | 'street' | 'number'>): string {
  return p.nickname ?? `${p.street}, ${p.number}`;
}

/** Aviso de limite de imóveis ativos (spec 011). */
export function propertyLimitNotice(limit: number): string {
  return limit === 1
    ? 'Por enquanto, cada conta pode ter 1 imóvel ativo. Para cadastrar outro, arquive o atual.'
    : `Por enquanto, cada conta pode ter ${limit} imóveis ativos. Para cadastrar outro, arquive um deles.`;
}
