import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LEGAL_INFO } from '../features/legal/legal-info';

/** Rodapé com os textos legais e o contato (spec 012). */
@Component({
  selector: 'app-legal-footer',
  imports: [RouterLink],
  template: `
    <footer>
      <span>zéAluguel</span>
      <a routerLink="/termos">Termos de uso</a>
      <a routerLink="/privacidade">Política de privacidade</a>
      <a [href]="'mailto:' + email">{{ email }}</a>
    </footer>
  `,
  styles: `
    footer {
      display: flex;
      flex-wrap: wrap;
      gap: 8px 20px;
      padding-block: 32px;
      font-size: 14px;
      color: var(--mat-sys-on-surface-variant);
    }

    a {
      color: inherit;
    }
  `,
})
export class LegalFooter {
  protected readonly email = LEGAL_INFO.email;
}
