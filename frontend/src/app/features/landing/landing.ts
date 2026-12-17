import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LegalFooter } from '../../layout/legal-footer';
import { Logo } from '../../layout/logo';

/** Página inicial para quem não está logado (spec 009). Conteúdo estático, sem chamadas à API. */
@Component({
  selector: 'app-landing',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [LegalFooter, Logo, RouterLink],
  templateUrl: './landing.html',
  styleUrl: './landing.scss',
})
export class Landing {}
