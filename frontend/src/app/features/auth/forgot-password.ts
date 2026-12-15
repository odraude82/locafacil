import { Component, inject, signal } from '@angular/core';
import { FormField, email, form, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { Logo } from '../../layout/logo';

@Component({
  selector: 'app-forgot-password',
  imports: [FormField, Logo, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './forgot-password.html',
  styleUrl: './auth-page.scss',
})
export class ForgotPassword {
  private readonly auth = inject(AuthStore);

  protected readonly model = signal({ email: '' });
  protected readonly forgotForm = form(this.model, (s) => {
    required(s.email, { message: 'Informe seu e-mail.' });
    email(s.email, { message: 'E-mail inválido.' });
  });
  protected readonly error = signal('');
  protected readonly sent = signal(false);
  protected readonly sending = signal(false);

  protected onSubmit(): void {
    void submit(this.forgotForm, async () => {
      this.error.set('');
      this.sending.set(true);
      try {
        await this.auth.requestPasswordReset(this.model().email);
        this.sent.set(true);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}
