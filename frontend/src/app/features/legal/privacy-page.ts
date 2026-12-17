import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LEGAL_INFO, LegalSection } from './legal-info';
import { LegalPage } from './legal-page';

/** Só descreve o que o sistema faz de verdade (R-012.5). Mudou o tratamento de dados? Mude aqui. */
@Component({
  selector: 'app-privacy-page',
  imports: [LegalPage, RouterLink],
  templateUrl: './privacy-page.html',
  styleUrl: './legal-text.scss',
})
export class PrivacyPage {
  protected readonly info = LEGAL_INFO;
  protected readonly sections: LegalSection[] = [
    { id: 'resumo', title: 'Resumo' },
    { id: 'responsavel', title: 'Quem é o responsável' },
    { id: 'dados', title: 'Quais dados tratamos e para quê' },
    { id: 'inquilino', title: 'Se você é inquilino ou fiador' },
    { id: 'compartilhamento', title: 'Com quem compartilhamos' },
    { id: 'transferencia', title: 'Seus dados ficam nos Estados Unidos' },
    { id: 'guarda', title: 'Por quanto tempo guardamos' },
    { id: 'seguranca', title: 'Como protegemos' },
    { id: 'cookies', title: 'Cookies' },
    { id: 'direitos', title: 'Seus direitos' },
    { id: 'mudancas', title: 'Mudanças nesta política' },
  ];
}
