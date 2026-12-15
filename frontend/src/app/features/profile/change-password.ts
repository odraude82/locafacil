import { Component, inject, signal } from '@angular/core';
import { FormField, form, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

import { AuthStore } from '../../core/auth/auth-store';
import { newPasswordError, newPasswordRules } from '../../core/auth/new-password';

/** Seção "Trocar senha" de Meus dados (spec 010). */
@Component({
  selector: 'app-change-password',
  imports: [FormField, MatButtonModule, MatFormFieldModule, MatInputModule],
  templateUrl: './change-password.html',
  styleUrl: './profile.scss',
})
export class ChangePassword {
  private readonly auth = inject(AuthStore);

  protected readonly model = signal({ currentPassword: '', newPassword: '' });
  protected readonly passwordForm = form(this.model, (s) => {
    required(s.currentPassword, { message: 'Informe sua senha atual.' });
    newPasswordRules(s.newPassword);
  });
  protected readonly error = signal('');
  protected readonly saved = signal(false);
  protected readonly sending = signal(false);

  protected onSubmit(): void {
    void submit(this.passwordForm, async () => {
      this.error.set('');
      this.saved.set(false);
      this.sending.set(true);
      const { currentPassword, newPassword } = this.model();
      try {
        await this.auth.changePassword(currentPassword, newPassword);
        // Limpa os campos e o estado "tocado", para não mostrar erro de campo vazio.
        this.passwordForm().reset({ currentPassword: '', newPassword: '' });
        this.saved.set(true);
      } catch (e) {
        this.error.set(newPasswordError(e));
      } finally {
        this.sending.set(false);
      }
    });
  }
}
