import { Component, inject, signal } from '@angular/core';
import { FormField, form, maxLength, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { PIX_KEY_TYPE_LABELS, PixKeyType } from '../../core/auth/owner.model';
import { ChangePassword } from './change-password';

const PIX_KEY_HINTS: Record<PixKeyType, string> = {
  CPF: 'Somente o CPF do titular da conta, com ou sem pontuação.',
  CNPJ: 'CNPJ da empresa titular da conta.',
  EMAIL: 'O e-mail cadastrado como chave no seu banco.',
  PHONE: 'Celular com DDD, ex.: (11) 98765-4321.',
  RANDOM: 'A chave aleatória gerada pelo seu banco (com hifens).',
};

@Component({
  selector: 'app-profile',
  imports: [
    ChangePassword,
    FormField,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './profile.html',
  styleUrl: './profile.scss',
})
export class Profile {
  private readonly auth = inject(AuthStore);

  protected readonly pixKeyTypes = Object.entries(PIX_KEY_TYPE_LABELS) as [PixKeyType, string][];
  protected readonly model = signal({
    name: this.auth.owner()?.name ?? '',
    pixKeyType: (this.auth.owner()?.pixKeyType ?? '') as PixKeyType | '',
    pixKey: this.auth.owner()?.pixKey ?? '',
  });
  protected readonly profileForm = form(this.model, (s) => {
    required(s.name, { message: 'Informe seu nome.' });
    maxLength(s.name, 120, { message: 'Use até 120 caracteres.' });
    required(s.pixKey, {
      message: 'Informe a chave Pix.',
      when: ({ valueOf }) => valueOf(s.pixKeyType) !== '',
    });
  });
  protected readonly error = signal('');
  protected readonly saved = signal(false);
  protected readonly sending = signal(false);

  protected hintFor(type: PixKeyType | ''): string {
    return type ? PIX_KEY_HINTS[type] : 'Sem chave Pix, não dá para gerar cobranças.';
  }

  protected onSubmit(): void {
    void submit(this.profileForm, async () => {
      this.error.set('');
      this.saved.set(false);
      this.sending.set(true);
      const { name, pixKeyType, pixKey } = this.model();
      try {
        await this.auth.updateProfile({
          name,
          pixKeyType: pixKeyType || null,
          pixKey: pixKeyType ? pixKey : null,
        });
        // Mostra a chave como o backend normalizou (ex.: celular em +55...).
        this.model.update((m) => ({ ...m, pixKey: this.auth.owner()?.pixKey ?? '' }));
        this.saved.set(true);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}
