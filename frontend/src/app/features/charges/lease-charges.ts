import { CurrencyPipe, formatCurrency } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, LOCALE_ID, inject, input } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';

import { Lease } from '../leases/lease.model';
import { formatIsoDate } from '../leases/lease-terms';
import { chargeComposition, chargeSituation, formatReferenceMonth } from './charge-format';
import { Charge } from './charge.model';
import { PixDialog } from './pix-dialog';

@Component({
  selector: 'app-lease-charges',
  imports: [CurrencyPipe, MatButtonModule, RouterLink],
  templateUrl: './lease-charges.html',
  styleUrls: ['../properties/property-list.scss', './lease-charges.scss'],
})
export class LeaseCharges {
  private readonly locale = inject(LOCALE_ID);
  private readonly dialog = inject(MatDialog);

  /** Vem da rota /contratos/:id/parcelas. */
  readonly id = input.required<string>();

  protected readonly lease = httpResource<Lease>(() => `/api/v1/leases/${this.id()}`);
  protected readonly charges = httpResource<Charge[]>(() => `/api/v1/leases/${this.id()}/charges`);

  protected readonly formatMonth = formatReferenceMonth;
  protected readonly formatDate = formatIsoDate;
  protected readonly situation = chargeSituation;

  protected openPix(charge: Charge): void {
    this.dialog.open(PixDialog, {
      data: charge,
      width: '420px',
      maxWidth: '95vw',
      autoFocus: false,
    });
  }

  protected composition(c: Charge): string | null {
    return chargeComposition(c, (v) => formatCurrency(v, this.locale, 'R$', 'BRL'));
  }
}
