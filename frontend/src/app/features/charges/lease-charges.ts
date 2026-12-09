import { CurrencyPipe, formatCurrency } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, LOCALE_ID, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { toApiError } from '../../core/api-error';

import { Lease } from '../leases/lease.model';
import { formatIsoDate } from '../leases/lease-terms';
import {
  chargeComposition,
  chargeSituation,
  formatReferenceMonth,
  paidShortfall,
  paidSummary,
} from './charge-format';
import { Charge } from './charge.model';
import { ChargesData } from './charges-data';
import { PaymentDialog } from './payment-dialog';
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
  private readonly data = inject(ChargesData);

  /** Vem da rota /contratos/:id/parcelas. */
  readonly id = input.required<string>();

  protected readonly lease = httpResource<Lease>(() => `/api/v1/leases/${this.id()}`);
  protected readonly charges = httpResource<Charge[]>(() => `/api/v1/leases/${this.id()}/charges`);

  protected readonly formatMonth = formatReferenceMonth;
  protected readonly formatDate = formatIsoDate;
  protected readonly situation = chargeSituation;

  /** Aviso depois de uma ação ("Pagamento registrado.") e erro da última ação. */
  protected readonly notice = signal('');
  protected readonly actionError = signal('');
  /** Parcela cujo "Desfazer pagamento" está sendo confirmado. */
  protected readonly undoing = signal<number | null>(null);

  protected openPix(charge: Charge): void {
    this.dialog.open(PixDialog, {
      data: charge,
      width: '420px',
      maxWidth: '95vw',
      autoFocus: false,
    });
  }

  protected async openPayment(charge: Charge): Promise<void> {
    this.notice.set('');
    this.actionError.set('');
    const ref = this.dialog.open<PaymentDialog, Charge, Charge>(PaymentDialog, {
      data: charge,
      width: '420px',
      maxWidth: '95vw',
    });
    if (await firstValueFrom(ref.afterClosed())) {
      this.notice.set('Pagamento registrado.');
      this.charges.reload();
    }
  }

  protected startUndo(charge: Charge): void {
    this.notice.set('');
    this.actionError.set('');
    this.undoing.set(charge.id);
  }

  protected async confirmUndo(charge: Charge): Promise<void> {
    try {
      await this.data.undoPayment(charge.id);
      this.undoing.set(null);
      this.charges.reload();
    } catch (e) {
      this.actionError.set(toApiError(e).message);
    }
  }

  protected composition(c: Charge): string | null {
    return chargeComposition(c, (v) => this.money(v));
  }

  protected paidSummary(c: Charge): string {
    return paidSummary(c, (v) => this.money(v));
  }

  protected paidShortfall(c: Charge): string | null {
    return paidShortfall(c, (v) => this.money(v));
  }

  private money(value: number): string {
    return formatCurrency(value, this.locale, 'R$', 'BRL');
  }
}
