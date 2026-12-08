import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Lease, LeaseRequest } from './lease.model';

const BASE = '/api/v1/leases';

/** Escritas e leitura avulsa de contratos. A lista usa httpResource no componente. */
@Injectable({ providedIn: 'root' })
export class LeasesData {
  private readonly http = inject(HttpClient);

  get(id: number): Promise<Lease> {
    return firstValueFrom(this.http.get<Lease>(`${BASE}/${id}`));
  }

  create(request: LeaseRequest): Promise<Lease> {
    return firstValueFrom(this.http.post<Lease>(BASE, request));
  }

  update(id: number, request: LeaseRequest): Promise<Lease> {
    return firstValueFrom(this.http.put<Lease>(`${BASE}/${id}`, request));
  }

  end(id: number, endedOn: string): Promise<Lease> {
    return firstValueFrom(this.http.post<Lease>(`${BASE}/${id}/end`, { endedOn }));
  }
}
