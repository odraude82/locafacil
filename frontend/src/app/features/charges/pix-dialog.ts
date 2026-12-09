import { CurrencyPipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { DomSanitizer, SafeUrl } from '@angular/platform-browser';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';

import { toApiError } from '../../core/api-error';
import { formatIsoDate } from '../leases/lease-terms';
import { formatReferenceMonth } from './charge-format';
import { Charge } from './charge.model';
import { Pix } from './pix.model';

@Component({
  selector: 'app-pix-dialog',
  imports: [
    CurrencyPipe,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    RouterLink,
  ],
  templateUrl: './pix-dialog.html',
  styleUrl: './pix-dialog.scss',
})
export class PixDialog implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly sanitizer = inject(DomSanitizer);

  protected readonly charge = inject<Charge>(MAT_DIALOG_DATA);
  protected readonly pix = signal<Pix | null>(null);
  protected readonly qrCode = signal<SafeUrl | null>(null);
  protected readonly missingKey = signal(false);
  protected readonly error = signal('');
  protected readonly copied = signal(false);

  protected readonly month = formatReferenceMonth(this.charge.referenceMonth);
  protected readonly dueDate = formatIsoDate(this.charge.dueDate);

  async ngOnInit(): Promise<void> {
    try {
      const pix = await firstValueFrom(this.http.get<Pix>(`/api/v1/charges/${this.charge.id}/pix`));
      this.pix.set(pix);
      // O SVG vem da nossa API (gerado pelo backend, sem dado do usuário além do código Pix);
      // como data URL ele não executa scripts, e o Angular só aceita SVG em <img> com bypass.
      this.qrCode.set(
        this.sanitizer.bypassSecurityTrustUrl(`data:image/svg+xml;base64,${btoa(pix.qrCodeSvg)}`),
      );
    } catch (e) {
      const error = toApiError(e);
      if (error.code === 'PIX_KEY_MISSING') {
        this.missingKey.set(true);
      } else {
        this.error.set(error.message);
      }
    }
  }

  protected async copy(): Promise<void> {
    const pix = this.pix();
    if (!pix) {
      return;
    }
    await navigator.clipboard.writeText(pix.payload);
    this.copied.set(true);
  }
}
