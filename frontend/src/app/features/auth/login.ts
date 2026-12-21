import { Component, inject, signal } from '@angular/core';
import { FormField, email, form, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { LegalFooter } from '../../layout/legal-footer';
import { Logo } from '../../layout/logo';

@Component({
  selector: 'app-login',
  imports: [
    FormField,
    LegalFooter,
    Logo,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    RouterLink,
  ],
  templateUrl: './login.html',
  styleUrl: './auth-page.scss',
})
export class Login {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly model = signal({ email: '', password: '' });
  protected readonly loginForm = form(this.model, (s) => {
    required(s.email, { message: 'Informe seu e-mail.' });
    email(s.email, { message: 'E-mail inválido.' });
    required(s.password, { message: 'Informe sua senha.' });
  });
  /** Chegou aqui depois de redefinir a senha. */
  protected readonly passwordChanged = signal(
    this.router.currentNavigation()?.extras.state?.['passwordChanged'] === true,
  );
  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected onSubmit(): void {
    void submit(this.loginForm, async () => {
      this.error.set('');
      this.passwordChanged.set(false);
      this.sending.set(true);
      try {
        await this.auth.login(this.model());
        await this.router.navigate(['/']);
      } catch (e) {
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}
