import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Lease, LeaseDocument, LeaseRequest } from './lease.model';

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

  /** Envia ou substitui o PDF do contrato (spec 004b). */
  uploadDocument(id: number, file: File): Promise<LeaseDocument> {
    const body = new FormData();
    body.append('file', file, file.name);
    return firstValueFrom(this.http.put<LeaseDocument>(`${BASE}/${id}/document`, body));
  }

  removeDocument(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(`${BASE}/${id}/document`));
  }
}

/** Endereço do PDF, que abre no navegador (R-004b.8). */
export function leaseDocumentUrl(id: number): string {
  return `${BASE}/${id}/document`;
}
