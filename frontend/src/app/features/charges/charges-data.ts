import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { AmountDue, Charge, PaymentRequest } from './charge.model';

const BASE = '/api/v1/charges';

/** Baixa manual da parcela (spec 007). A lista usa httpResource no componente. */
@Injectable({ providedIn: 'root' })
export class ChargesData {
  private readonly http = inject(HttpClient);

  /** Sem data: hoje no fuso do backend (America/Sao_Paulo). */
  amountDue(id: number, date?: string): Promise<AmountDue> {
    const params: Record<string, string> = date ? { date } : {};
    return firstValueFrom(this.http.get<AmountDue>(`${BASE}/${id}/amount-due`, { params }));
  }

  pay(id: number, request: PaymentRequest): Promise<Charge> {
    return firstValueFrom(this.http.post<Charge>(`${BASE}/${id}/payment`, request));
  }

  undoPayment(id: number): Promise<Charge> {
    return firstValueFrom(this.http.delete<Charge>(`${BASE}/${id}/payment`));
  }
}
