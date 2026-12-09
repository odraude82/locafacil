import { CurrencyPipe, formatCurrency } from '@angular/common';
import { Component, LOCALE_ID, OnInit, inject, signal } from '@angular/core';
import { FormField, form, required, submit, validate } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { toApiError } from '../../core/api-error';
import { formatMoneyInput, isValidMoney, parseMoney } from '../../core/money';
import { formatIsoDate } from '../leases/lease-terms';
import { formatReferenceMonth, lateNotice } from './charge-format';
import { AmountDue, Charge } from './charge.model';
import { ChargesData } from './charges-data';

/**
 * Registrar pagamento (spec 007). Fecha com a parcela atualizada; fechada sem pagar, com undefined.
 * "Hoje" vem da API (fuso America/Sao_Paulo), não do navegador.
 */
@Component({
  selector: 'app-payment-dialog',
  imports: [
    CurrencyPipe,
    FormField,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
  ],
  templateUrl: './payment-dialog.html',
  styleUrl: './payment-dialog.scss',
})
export class PaymentDialog implements OnInit {
  private readonly data = inject(ChargesData);
  private readonly dialogRef = inject<MatDialogRef<PaymentDialog, Charge>>(MatDialogRef);
  private readonly locale = inject(LOCALE_ID);

  protected readonly charge = inject<Charge>(MAT_DIALOG_DATA);
  protected readonly month = formatReferenceMonth(this.charge.referenceMonth);
  protected readonly dueDate = formatIsoDate(this.charge.dueDate);

  protected readonly today = signal('');
  protected readonly due = signal<AmountDue | null>(null);
  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected readonly model = signal({ paidAt: '', paidAmount: '' });
  protected readonly paymentForm = form(this.model, (s) => {
    required(s.paidAt, { message: 'Informe a data do pagamento.' });
    validate(s.paidAt, ({ value }) =>
      this.today() && value() > this.today()
        ? { kind: 'future', message: 'A data do pagamento não pode ser futura.' }
        : undefined,
    );
    required(s.paidAmount, { message: 'Informe o valor recebido.' });
    validate(s.paidAmount, ({ value }) =>
      value().trim() === '' || (isValidMoney(value()) && (parseMoney(value()) ?? 0) > 0)
        ? undefined
        : { kind: 'money', message: 'Informe um valor maior que zero. Ex.: 1.500,00' },
    );
  });

  async ngOnInit(): Promise<void> {
    try {
      const due = await this.data.amountDue(this.charge.id);
      this.today.set(due.date);
      this.due.set(due);
      this.model.set({ paidAt: due.date, paidAmount: formatMoneyInput(due.total) });
    } catch (e) {
      this.error.set(toApiError(e).message);
    }
  }

  /** Nova data: refaz a sugestão de valor com multa e juros (R-007.4). */
  protected async onDateChange(): Promise<void> {
    const date = this.model().paidAt;
    if (!date || this.paymentForm.paidAt().invalid()) {
      return;
    }
    try {
      const due = await this.data.amountDue(this.charge.id, date);
      if (this.model().paidAt === date) {
        this.due.set(due);
        this.model.update((m) => ({ ...m, paidAmount: formatMoneyInput(due.total) }));
      }
    } catch (e) {
      this.error.set(toApiError(e).message);
    }
  }

  protected lateNotice(due: AmountDue): string | null {
    return lateNotice(due, (v) => this.money(v));
  }

  protected useChargeAmount(): void {
    this.model.update((m) => ({ ...m, paidAmount: formatMoneyInput(this.charge.amount) }));
  }

  protected onSubmit(): void {
    void submit(this.paymentForm, async () => {
      this.error.set('');
      this.sending.set(true);
      const m = this.model();
      try {
        const updated = await this.data.pay(this.charge.id, {
          paidAt: m.paidAt,
          paidAmount: parseMoney(m.paidAmount) ?? 0,
        });
        this.dialogRef.close(updated);
      } catch (e) {
        const error = toApiError(e);
        this.error.set(Object.values(error.fieldErrors)[0] ?? error.message);
      } finally {
        this.sending.set(false);
      }
    });
  }

  protected money(value: number): string {
    return formatCurrency(value, this.locale, 'R$', 'BRL');
  }
}
