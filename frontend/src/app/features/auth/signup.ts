import { Component, inject, signal } from '@angular/core';
import { FormField, email, form, maxLength, required, submit } from '@angular/forms/signals';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { AuthStore } from '../../core/auth/auth-store';
import { newPasswordError, newPasswordRules } from '../../core/auth/new-password';
import { Logo } from '../../layout/logo';

/** O código vem depois do "#", que o navegador não envia ao servidor (spec 013). */
const INVITE_PREFIX = 'convite=';

function inviteFrom(fragment: string | null): string {
  return fragment?.startsWith(INVITE_PREFIX) ? fragment.slice(INVITE_PREFIX.length) : '';
}

@Component({
  selector: 'app-signup',
  imports: [FormField, Logo, MatButtonModule, MatFormFieldModule, MatInputModule, RouterLink],
  templateUrl: './signup.html',
  styleUrl: './auth-page.scss',
})
export class Signup {
  private readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected readonly model = signal({
    inviteCode: inviteFrom(inject(ActivatedRoute).snapshot.fragment),
    name: '',
    email: '',
    password: '',
  });
  protected readonly signupForm = form(this.model, (s) => {
    required(s.inviteCode, { message: 'Informe o código de convite.' });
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
