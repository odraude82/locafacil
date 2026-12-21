import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

import { LEGAL_INFO, LegalSection } from './legal-info';
import { LegalPage } from './legal-page';

@Component({
  selector: 'app-terms-page',
  imports: [LegalPage, RouterLink],
  templateUrl: './terms-page.html',
  styleUrl: './legal-text.scss',
})
export class TermsPage {
  protected readonly info = LEGAL_INFO;
  protected readonly sections: LegalSection[] = [
    { id: 'quem-somos', title: 'Quem somos' },
    { id: 'servico', title: 'O que o zéAluguel faz e não faz' },
    { id: 'conta', title: 'Sua conta' },
    { id: 'uso', title: 'Uso gratuito e por convite' },
    { id: 'responsabilidades', title: 'Suas responsabilidades' },
    { id: 'inquilinos', title: 'Dados dos inquilinos' },
    { id: 'proibido', title: 'O que não é permitido' },
    { id: 'disponibilidade', title: 'Disponibilidade e responsabilidade' },
    { id: 'encerramento', title: 'Encerramento da conta' },
    { id: 'mudancas', title: 'Mudanças nestes termos' },
    { id: 'lei', title: 'Lei aplicável' },
  ];
}
