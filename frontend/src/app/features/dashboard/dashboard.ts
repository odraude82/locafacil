import { CurrencyPipe, NgTemplateOutlet } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { formatReferenceMonth } from '../charges/charge-format';
import { Charge } from '../charges/charge.model';
import { PaymentDialog } from '../charges/payment-dialog';
import { PixDialog } from '../charges/pix-dialog';
import { formatIsoDate } from '../leases/lease-terms';
import { daysLateText, monthName, plural, sumAmounts } from './dashboard-format';
import { Dashboard, DashboardCharge } from './dashboard.model';

/** Painel da tela inicial: recebido no mês, em atraso e próximos vencimentos (spec 008). */
@Component({
  selector: 'app-dashboard',
  imports: [CurrencyPipe, MatButtonModule, NgTemplateOutlet, RouterLink],
  templateUrl: './dashboard.html',
  styleUrls: ['../properties/property-list.scss', './dashboard.scss'],
})
export class DashboardPanel {
  private readonly dialog = inject(MatDialog);

  /** Locador com contrato ativo: o painel aparece mesmo vazio (R-008.1). */
  readonly hasLeases = input(false);

  protected readonly dashboard = httpResource<Dashboard>(() => '/api/v1/dashboard');

  /** Sem contrato ativo, só aparece se ainda houver algo de contrato encerrado. */
  protected readonly visible = computed(() => {
    if (this.hasLeases()) {
      return true;
    }
    const d = this.dashboard.hasValue() ? this.dashboard.value() : null;
    return !!d && d.received.count + d.overdue.count + d.upcoming.charges.length > 0;
  });

  protected readonly notice = signal('');

  protected readonly formatMonth = formatReferenceMonth;
  protected readonly formatDate = formatIsoDate;
  protected readonly monthName = monthName;
  protected readonly plural = plural;
  protected readonly daysLateText = daysLateText;
  protected readonly sum = sumAmounts;

  protected openPix(charge: DashboardCharge): void {
    this.dialog.open(PixDialog, {
      data: toCharge(charge),
      width: '420px',
      maxWidth: '95vw',
      autoFocus: false,
    });
  }

  protected async openPayment(charge: DashboardCharge): Promise<void> {
    this.notice.set('');
    const ref = this.dialog.open<PaymentDialog, Charge, Charge>(PaymentDialog, {
      data: toCharge(charge),
      width: '420px',
      maxWidth: '95vw',
    });
    if (await firstValueFrom(ref.afterClosed())) {
      this.notice.set('Pagamento registrado.');
      this.dashboard.reload();
    }
  }
}

/** As janelas das specs 006 e 007 recebem a parcela da lista do contrato. */
function toCharge(c: DashboardCharge): Charge {
  return { ...c, paidAt: null, paidAmount: null };
}
