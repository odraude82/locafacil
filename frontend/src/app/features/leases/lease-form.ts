import { CurrencyPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormField, form, required, submit, validate } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { formatMoneyInput, isValidMoney, parseMoney } from '../../core/money';
import { Property, propertyTitle } from '../properties/property.model';
import { Tenant } from '../tenants/tenant.model';
import { ADJUSTMENT_INDEX_LABELS, AdjustmentIndex, Lease, LeaseRequest } from './lease.model';
import { formatIsoDate, leaseEndDate } from './lease-terms';
import { LeasesData } from './leases-data';

/** Prazo sugerido (R-004.15): comum em contrato residencial. */
const DEFAULT_DURATION = '30';

const EMPTY = {
  propertyId: '',
  tenantId: '',
  rentAmount: '',
  dueDay: '',
  startDate: '',
  durationMonths: DEFAULT_DURATION,
  adjustmentIndex: '' as AdjustmentIndex | '',
  lateFeePct: '',
  monthlyInterestPct: '',
  chargeCondo: false,
  chargeIptu: false,
};

const PERCENT_MESSAGE = 'Use de 0 a 100, com até 2 casas. Ex.: 2 ou 0,33';

function isValidPercent(value: string): boolean {
  if (value.trim() === '') {
    return true;
  }
  if (!isValidMoney(value)) {
    return false;
  }
  return (parseMoney(value) ?? 0) <= 100;
}

function isIntegerBetween(value: string, min: number, max: number): boolean {
  const n = Number(value.trim());
  return /^\d+$/.test(value.trim()) && n >= min && n <= max;
}

@Component({
  selector: 'app-lease-form',
  imports: [
    CurrencyPipe,
    FormField,
    MatButtonModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    RouterLink,
  ],
  templateUrl: './lease-form.html',
  styleUrls: ['../properties/property-form.scss', './lease-form.scss'],
})
export class LeaseForm implements OnInit {
  private readonly data = inject(LeasesData);
  private readonly router = inject(Router);

  /** Vem da rota /contratos/:id; ausente em /contratos/novo. */
  readonly id = input<string>();

  /** Na edição: o contrato carregado (imóvel e inquilino aparecem só como texto). */
  protected readonly lease = signal<Lease | null>(null);

  // Só usados na criação. Ficam vazios na edição (a URL é undefined e nada é pedido).
  protected readonly properties = httpResource<Property[]>(() =>
    this.id() ? undefined : '/api/v1/properties?archived=false',
  );
  protected readonly tenants = httpResource<Tenant[]>(() =>
    this.id() ? undefined : '/api/v1/tenants?archived=false',
  );
  protected readonly missing = computed(() => {
    if (this.id() || !this.properties.hasValue() || !this.tenants.hasValue()) {
      return null;
    }
    const property = this.properties.value().length === 0;
    const tenant = this.tenants.value().length === 0;
    return property || tenant ? { property, tenant } : null;
  });

  protected readonly indexes = Object.entries(ADJUSTMENT_INDEX_LABELS) as [
    AdjustmentIndex,
    string,
  ][];
  protected readonly propertyTitle = propertyTitle;
  protected readonly model = signal({ ...EMPTY });
  protected readonly leaseForm = form(this.model, (s) => {
    validate(s.propertyId, ({ value }) =>
      this.id() || value() ? undefined : { kind: 'required', message: 'Escolha o imóvel.' },
    );
    validate(s.tenantId, ({ value }) =>
      this.id() || value() ? undefined : { kind: 'required', message: 'Escolha o inquilino.' },
    );
    required(s.rentAmount, { message: 'Informe o valor do aluguel.' });
    validate(s.rentAmount, ({ value }) =>
      value().trim() === '' || (isValidMoney(value()) && (parseMoney(value()) ?? 0) > 0)
        ? undefined
        : { kind: 'money', message: 'Valor inválido. Ex.: 1.500,00' },
    );
    required(s.dueDay, { message: 'Informe o dia do vencimento.' });
    validate(s.dueDay, ({ value }) =>
      value().trim() === '' || isIntegerBetween(value(), 1, 31)
        ? undefined
        : { kind: 'day', message: 'Use um dia de 1 a 31.' },
    );
    required(s.startDate, { message: 'Informe a data de início.' });
    required(s.durationMonths, { message: 'Informe o prazo.' });
    validate(s.durationMonths, ({ value }) =>
      value().trim() === '' || isIntegerBetween(value(), 1, 120)
        ? undefined
        : { kind: 'months', message: 'Use de 1 a 120 meses.' },
    );
    required(s.adjustmentIndex, { message: 'Escolha o índice de reajuste.' });
    for (const pct of [s.lateFeePct, s.monthlyInterestPct]) {
      validate(pct, ({ value }) =>
        isValidPercent(value()) ? undefined : { kind: 'percent', message: PERCENT_MESSAGE },
      );
    }
  });

  /** "Termina em dd/mm/aaaa", calculado enquanto o locador digita (CA-004.14). */
  protected readonly endDate = computed(() => {
    const m = this.model();
    const months = Number(m.durationMonths.trim());
    const end = /^\d+$/.test(m.durationMonths.trim()) ? leaseEndDate(m.startDate, months) : null;
    return end && months <= 120 ? formatIsoDate(end) : null;
  });

  protected readonly loading = signal(false);
  protected readonly sending = signal(false);
  protected readonly error = signal('');

  async ngOnInit(): Promise<void> {
    const id = this.id();
    if (!id) {
      return;
    }
    this.loading.set(true);
    try {
      const l = await this.data.get(Number(id));
      this.lease.set(l);
      this.model.set({
        propertyId: String(l.property.id),
        tenantId: String(l.tenant.id),
        rentAmount: formatMoneyInput(l.rentAmount),
        dueDay: String(l.dueDay),
        startDate: l.startDate,
        durationMonths: String(l.durationMonths),
        adjustmentIndex: l.adjustmentIndex,
        lateFeePct: l.lateFeePct === null ? '' : formatPercent(l.lateFeePct),
        monthlyInterestPct:
          l.monthlyInterestPct === null ? '' : formatPercent(l.monthlyInterestPct),
        chargeCondo: l.chargeCondo,
        chargeIptu: l.chargeIptu,
      });
      if (l.status === 'ENDED') {
        this.error.set('Este contrato já foi encerrado e não pode ser alterado.');
      }
    } catch (e) {
      this.error.set(toApiError(e).message);
    } finally {
      this.loading.set(false);
    }
  }

  protected onSubmit(): void {
    void submit(this.leaseForm, async () => {
      this.error.set('');
      this.sending.set(true);
      const m = this.model();
      const request: LeaseRequest = {
        rentAmount: parseMoney(m.rentAmount) ?? 0,
        dueDay: Number(m.dueDay),
        startDate: m.startDate,
        durationMonths: Number(m.durationMonths),
        adjustmentIndex: m.adjustmentIndex as AdjustmentIndex,
        lateFeePct: parseMoney(m.lateFeePct),
        monthlyInterestPct: parseMoney(m.monthlyInterestPct),
        chargeCondo: m.chargeCondo,
        chargeIptu: m.chargeIptu,
      };
      try {
        const id = this.id();
        if (id) {
          await this.data.update(Number(id), request);
        } else {
          await this.data.create({
            ...request,
            propertyId: Number(m.propertyId),
            tenantId: Number(m.tenantId),
          });
        }
        await this.router.navigate(['/contratos']);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}

/** 2 -> "2"; 0.5 -> "0,5": percentuais sem zeros à direita. */
function formatPercent(value: number): string {
  return String(value).replace('.', ',');
}
