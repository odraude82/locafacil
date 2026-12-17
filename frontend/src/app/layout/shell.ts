import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatToolbarModule } from '@angular/material/toolbar';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';

import { AuthStore } from '../core/auth/auth-store';
import { LegalFooter } from './legal-footer';
import { Logo } from './logo';

@Component({
  selector: 'app-shell',
  imports: [
    LegalFooter,
    Logo,
    MatButtonModule,
    MatToolbarModule,
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
  ],
  templateUrl: './shell.html',
  styleUrl: './shell.scss',
})
export class Shell {
  protected readonly auth = inject(AuthStore);
  private readonly router = inject(Router);

  protected async logout(): Promise<void> {
    await this.auth.logout();
    // Saindo do próprio "Início" o endereço não muda: "reload" faz o Angular reavaliar as rotas e
    // mostrar a página inicial de visitante (spec 009).
    await this.router.navigateByUrl('/', { onSameUrlNavigation: 'reload' });
  }
}
