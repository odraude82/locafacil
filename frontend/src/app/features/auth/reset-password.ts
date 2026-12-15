import { Location } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormField, form, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { newPasswordError, newPasswordRules } from '../../core/auth/new-password';
import { Logo } from '../../layout/logo';

/** Abre pelo link do e-mail: /redefinir-senha#token=… */
@Component({
  selector: 'app-reset-password',
  imports: [FormField, Logo, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './reset-password.html',
  styleUrl: './auth-page.scss',
})
export class ResetPassword {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  private readonly token = signal('');
  protected readonly invalidLink = signal(true);
  protected readonly model = signal({ newPassword: '' });
  protected readonly resetForm = form(this.model, (s) => newPasswordRules(s.newPassword));
  protected readonly error = signal('');
  protected readonly sending = signal(false);

  constructor() {
    const location = inject(Location);
    // Observa, em vez de ler uma vez: abrir outro link na mesma aba só muda o que vem depois do "#".
    inject(ActivatedRoute)
      .fragment.pipe(takeUntilDestroyed())
      .subscribe((fragment) => {
        const token = new URLSearchParams(fragment ?? '').get('token');
        if (token) {
          this.token.set(token);
          this.invalidLink.set(false);
          this.error.set('');
          // Tira o token da barra de endereços e do histórico.
          location.replaceState('/redefinir-senha');
        }
      });
  }

  protected onSubmit(): void {
    void submit(this.resetForm, async () => {
      this.error.set('');
      this.sending.set(true);
      try {
        await this.auth.resetPassword(this.token(), this.model().newPassword);
        await this.router.navigate(['/entrar'], { state: { passwordChanged: true } });
      } catch (e) {
        if (toApiError(e).code === 'INVALID_RESET_TOKEN') {
          this.invalidLink.set(true);
        } else {
          this.error.set(newPasswordError(e));
        }
      } finally {
        this.sending.set(false);
      }
    });
  }
}
