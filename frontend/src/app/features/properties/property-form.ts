import { httpResource } from '@angular/common/http';
import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import {
  FormField,
  form,
  maxLength,
  pattern,
  required,
  submit,
  validate,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { formatMoneyInput, isValidMoney, parseMoney } from '../../core/money';
import { PropertiesData } from './properties-data';
import {
  PROPERTY_TYPE_LABELS,
  Property,
  PropertyType,
  UFS,
  propertyLimitNotice,
} from './property.model';

const EMPTY = {
  nickname: '',
  type: '' as PropertyType | '',
  zipCode: '',
  street: '',
  number: '',
  complement: '',
  neighborhood: '',
  city: '',
  state: '',
  iptuAmount: '',
  condoAmount: '',
};

@Component({
  selector: 'app-property-form',
  imports: [
    FormField,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    RouterLink,
  ],
  templateUrl: './property-form.html',
  styleUrl: './property-form.scss',
})
export class PropertyForm implements OnInit {
  private readonly data = inject(PropertiesData);
  private readonly router = inject(Router);

  /** Vem da rota /imoveis/:id; ausente em /imoveis/novo. */
  readonly id = input<string>();

  private readonly limit = inject(AuthStore).owner()?.propertyLimit ?? 1;
  /** Só no cadastro: editar nunca é bloqueado pelo limite (spec 011). */
  protected readonly active = httpResource<Property[]>(() =>
    this.id() ? undefined : '/api/v1/properties',
  );
  protected readonly atLimit = computed(
    () => this.active.hasValue() && this.active.value().length >= this.limit,
  );
  protected readonly limitNotice = propertyLimitNotice(this.limit);

  protected readonly types = Object.entries(PROPERTY_TYPE_LABELS) as [PropertyType, string][];
  protected readonly ufs = UFS;
  protected readonly model = signal({ ...EMPTY });
  protected readonly propertyForm = form(this.model, (s) => {
    maxLength(s.nickname, 80, { message: 'Use até 80 caracteres.' });
    required(s.type, { message: 'Escolha o tipo do imóvel.' });
    pattern(s.zipCode, /^$|^\d{5}-?\d{3}$/, { message: 'CEP inválido.' });
    required(s.street, { message: 'Informe a rua.' });
    maxLength(s.street, 150, { message: 'Use até 150 caracteres.' });
    required(s.number, { message: 'Informe o número.' });
    maxLength(s.number, 20, { message: 'Use até 20 caracteres.' });
    maxLength(s.complement, 80, { message: 'Use até 80 caracteres.' });
    maxLength(s.neighborhood, 80, { message: 'Use até 80 caracteres.' });
    required(s.city, { message: 'Informe a cidade.' });
    maxLength(s.city, 80, { message: 'Use até 80 caracteres.' });
    required(s.state, { message: 'Escolha a UF.' });
    for (const amount of [s.iptuAmount, s.condoAmount]) {
      validate(amount, ({ value }) =>
        isValidMoney(value())
          ? undefined
          : { kind: 'money', message: 'Valor inválido. Ex.: 420,00' },
      );
    }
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
      this.model.set(toModel(await this.data.get(Number(id))));
    } catch (e) {
      this.error.set(toApiError(e).message);
    } finally {
      this.loading.set(false);
    }
  }

  protected onSubmit(): void {
    void submit(this.propertyForm, async () => {
      this.error.set('');
      this.sending.set(true);
      const m = this.model();
      const request = {
        nickname: m.nickname.trim() || null,
        type: m.type as PropertyType,
        zipCode: m.zipCode.trim() || null,
        street: m.street,
        number: m.number,
        complement: m.complement.trim() || null,
        neighborhood: m.neighborhood.trim() || null,
        city: m.city,
        state: m.state,
        iptuAmount: parseMoney(m.iptuAmount),
        condoAmount: parseMoney(m.condoAmount),
      };
      try {
        const id = this.id();
        await (id ? this.data.update(Number(id), request) : this.data.create(request));
        await this.router.navigate(['/imoveis']);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}

function toModel(p: Property): typeof EMPTY {
  return {
    nickname: p.nickname ?? '',
    type: p.type,
    zipCode: p.zipCode ? `${p.zipCode.slice(0, 5)}-${p.zipCode.slice(5)}` : '',
    street: p.street,
    number: p.number,
    complement: p.complement ?? '',
    neighborhood: p.neighborhood ?? '',
    city: p.city,
    state: p.state,
    iptuAmount: formatMoneyInput(p.iptuAmount),
    condoAmount: formatMoneyInput(p.condoAmount),
  };
}
