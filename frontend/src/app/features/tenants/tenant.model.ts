export interface Tenant {
  id: number;
  name: string;
  /** Sempre mascarado pelo backend: ***.982.247-** */
  cpfMasked: string | null;
  email: string | null;
  phone: string | null;
  active: boolean;
}

export interface TenantRequest {
  name: string;
  /** Na edição, null mantém o CPF já gravado. */
  cpf: string | null;
  email: string | null;
  phone: string | null;
}
