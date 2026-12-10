import { Component, inject, signal } from '@angular/core';
import {
  FormField,
  email,
  form,
  maxLength,
  minLength,
  required,
  submit,
} from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Router, RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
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
    required(s.password, { message: 'Crie uma senha.' });
    minLength(s.password, 8, { message: 'Use pelo menos 8 caracteres.' });
    maxLength(s.password, 64, { message: 'Use até 64 caracteres.' });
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
        this.error.set(toApiError(e).message);
      } finally {
        this.sending.set(false);
      }
    });
  }
}
