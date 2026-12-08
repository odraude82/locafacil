import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Tenant, TenantRequest } from './tenant.model';

const BASE = '/api/v1/tenants';

/** Escritas e leitura avulsa de inquilinos. A lista usa httpResource no componente. */
@Injectable({ providedIn: 'root' })
export class TenantsData {
  private readonly http = inject(HttpClient);

  get(id: number): Promise<Tenant> {
    return firstValueFrom(this.http.get<Tenant>(`${BASE}/${id}`));
  }

  create(request: TenantRequest): Promise<Tenant> {
    return firstValueFrom(this.http.post<Tenant>(BASE, request));
  }

  update(id: number, request: TenantRequest): Promise<Tenant> {
    return firstValueFrom(this.http.put<Tenant>(`${BASE}/${id}`, request));
  }

  setArchived(id: number, archived: boolean): Promise<Tenant> {
    const action = archived ? 'archive' : 'unarchive';
    return firstValueFrom(this.http.post<Tenant>(`${BASE}/${id}/${action}`, null));
  }
}
