import { Component, OnInit, inject, input, signal } from '@angular/core';
import {
  FormField,
  email,
  form,
  maxLength,
  required,
  submit,
  validate,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { formatPhone, isValidCpf, isValidPhone } from '../../core/br-docs';
import { TenantsData } from './tenants-data';

@Component({
  selector: 'app-tenant-form',
  imports: [FormField, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './tenant-form.html',
  styleUrl: '../properties/property-form.scss',
})
export class TenantForm implements OnInit {
  private readonly data = inject(TenantsData);
  private readonly router = inject(Router);

  /** Vem da rota /inquilinos/:id; ausente em /inquilinos/novo. */
  readonly id = input<string>();

  /** CPF já gravado, mascarado: o campo fica vazio e só é enviado se for trocado. */
  protected readonly storedCpf = signal('');
  protected readonly model = signal({ name: '', cpf: '', email: '', phone: '' });
  protected readonly tenantForm = form(this.model, (s) => {
    required(s.name, { message: 'Informe o nome.' });
    maxLength(s.name, 120, { message: 'Use até 120 caracteres.' });
    validate(s.cpf, ({ value }) =>
      value().trim() === '' || isValidCpf(value())
        ? undefined
        : { kind: 'cpf', message: 'CPF inválido.' },
    );
    email(s.email, { message: 'E-mail inválido.' });
    validate(s.phone, ({ value }) =>
      value().trim() === '' || isValidPhone(value())
        ? undefined
        : { kind: 'phone', message: 'Use DDD + número. Ex.: (11) 98765-4321' },
    );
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
      const t = await this.data.get(Number(id));
      this.storedCpf.set(t.cpfMasked ?? '');
      this.model.set({
        name: t.name,
        cpf: '',
        email: t.email ?? '',
        phone: t.phone ? formatPhone(t.phone) : '',
      });
    } catch (e) {
      this.error.set(toApiError(e).message);
    } finally {
      this.loading.set(false);
    }
  }

  protected onSubmit(): void {
    void submit(this.tenantForm, async () => {
      this.error.set('');
      this.sending.set(true);
      const m = this.model();
      const request = {
        name: m.name,
        cpf: m.cpf.trim() || null,
        email: m.email.trim() || null,
        phone: m.phone.trim() || null,
      };
      try {
        const id = this.id();
        await (id ? this.data.update(Number(id), request) : this.data.create(request));
        await this.router.navigate(['/inquilinos']);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}
