import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { Property, PropertyRequest } from './property.model';

const BASE = '/api/v1/properties';

/** Escritas e leitura avulsa de imóveis. A lista usa httpResource no componente. */
@Injectable({ providedIn: 'root' })
export class PropertiesData {
  private readonly http = inject(HttpClient);

  get(id: number): Promise<Property> {
    return firstValueFrom(this.http.get<Property>(`${BASE}/${id}`));
  }

  create(request: PropertyRequest): Promise<Property> {
    return firstValueFrom(this.http.post<Property>(BASE, request));
  }

  update(id: number, request: PropertyRequest): Promise<Property> {
    return firstValueFrom(this.http.put<Property>(`${BASE}/${id}`, request));
  }

  setArchived(id: number, archived: boolean): Promise<Property> {
    const action = archived ? 'archive' : 'unarchive';
    return firstValueFrom(this.http.post<Property>(`${BASE}/${id}/${action}`, null));
  }
}
