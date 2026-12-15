import { Component, inject, signal } from '@angular/core';
import { FormField, email, form, maxLength, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';

import { AuthStore } from '../../core/auth/auth-store';
import { newPasswordError, newPasswordRules } from '../../core/auth/new-password';
import { Logo } from '../../layout/logo';

@Component({
  selector: 'app-signup',
  imports: [FormField, Logo, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './signup.html',
  styleUrl: './auth-page.scss',
})
export class Signup {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly model = signal({ name: '', email: '', password: '' });
  protected readonly signupForm = form(this.model, (s) => {
    required(s.name, { message: 'Informe seu nome.' });
    maxLength(s.name, 120, { message: 'Use até 120 caracteres.' });
    required(s.email, { message: 'Informe seu e-mail.' });
    email(s.email, { message: 'E-mail inválido.' });
    newPasswordRules(s.password);
  });
  protected readonly error = signal('');
  protected readonly sending = signal(false);

  protected onSubmit(): void {
    void submit(this.signupForm, async () => {
      this.error.set('');
      this.sending.set(true);
      try {
        await this.auth.signup(this.model());
        await this.router.navigate(['/']);
      } catch (e) {
        this.error.set(newPasswordError(e, 'password'));
      } finally {
        this.sending.set(false);
      }
    });
  }
}
