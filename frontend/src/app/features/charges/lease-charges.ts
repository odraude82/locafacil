import { CurrencyPipe, formatCurrency } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, LOCALE_ID, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

import { Lease } from '../leases/lease.model';
import { formatIsoDate } from '../leases/lease-terms';
import { chargeComposition, chargeSituation, formatReferenceMonth } from './charge-format';
import { Charge } from './charge.model';

@Component({
  selector: 'app-lease-charges',
  imports: [CurrencyPipe, MatButtonModule, RouterLink],
  templateUrl: './lease-charges.html',
  styleUrls: ['../properties/property-list.scss', './lease-charges.scss'],
})
export class LeaseCharges {
  private readonly locale = inject(LOCALE_ID);

  /** Vem da rota /contratos/:id/parcelas. */
  readonly id = input.required<string>();

  protected readonly lease = httpResource<Lease>(() => `/api/v1/leases/${this.id()}`);
  protected readonly charges = httpResource<Charge[]>(() => `/api/v1/leases/${this.id()}/charges`);

  protected readonly formatMonth = formatReferenceMonth;
  protected readonly formatDate = formatIsoDate;
  protected readonly situation = chargeSituation;

  protected composition(c: Charge): string | null {
    return chargeComposition(c, (v) => formatCurrency(v, this.locale, 'R$', 'BRL'));
  }
}
