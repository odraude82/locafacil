import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LegalFooter } from '../../layout/legal-footer';
import { Logo } from '../../layout/logo';
import { LEGAL_VERSION, LegalSection } from './legal-info';

/** Moldura das páginas de termos e privacidade: logo, título, versão, índice e rodapé. */
@Component({
  selector: 'app-legal-page',
  imports: [DatePipe, LegalFooter, Logo, RouterLink],
  template: `
    <header class="top">
      <a routerLink="/" aria-label="zéAluguel, página inicial"><app-logo /></a>
    </header>
    <main>
      <h1>{{ title() }}</h1>
      <p class="version">Versão de {{ version | date: "d 'de' MMMM 'de' y" }}</p>
      <nav aria-label="Nesta página">
        <ol>
          @for (s of sections(); track s.id) {
            <li>
              <a [routerLink]="[]" [fragment]="s.id">{{ s.title }}</a>
            </li>
          }
        </ol>
      </nav>
      <ng-content />
    </main>
    <app-legal-footer />
  `,
  styleUrl: './legal-page.scss',
})
export class LegalPage {
  readonly title = input.required<string>();
  readonly sections = input.required<LegalSection[]>();

  protected readonly version = LEGAL_VERSION;
}
