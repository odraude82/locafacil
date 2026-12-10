import { ChangeDetectionStrategy, Component } from '@angular/core';

/** Marca zéAluguel: o Z com telhado seguido do nome. O tamanho acompanha o font-size do elemento pai. */
@Component({
  selector: 'app-logo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <svg class="mark" viewBox="0 0 48 48" aria-hidden="true">
      <path
        d="M8 19 L24 7 L40 19 L9 40 H40"
        fill="none"
        stroke="currentColor"
        stroke-width="5"
        stroke-linecap="round"
        stroke-linejoin="round"
      />
      <circle class="light" cx="24" cy="15" r="2.8" />
    </svg>
    <span class="name"><span class="ze">zé</span>Aluguel</span>
  `,
  styles: `
    :host {
      display: inline-flex;
      align-items: center;
      gap: 0.3em;
      font-family: var(--brand-font);
      font-weight: 800;
      letter-spacing: -0.03em;
      line-height: 1;
      color: var(--brand-navy);
    }

    .mark {
      width: 1.3em;
      height: 1.3em;
      color: var(--brand-blue);
    }

    .light {
      fill: var(--brand-navy);
    }

    .ze {
      color: var(--brand-blue);
    }
  `,
})
export class Logo {}
