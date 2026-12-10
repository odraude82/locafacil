import { CurrencyPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { ADJUSTMENT_INDEX_LABELS, Lease, LeaseStatus } from './lease.model';
import { formatIsoDate, todayIso } from './lease-terms';
import { LeasesData, leaseDocumentUrl } from './leases-data';

@Component({
  selector: 'app-lease-list',
  imports: [
    CurrencyPipe,
    MatButtonModule,
    MatButtonToggleModule,
    MatFormFieldModule,
    MatInputModule,
    RouterLink,
  ],
  templateUrl: './lease-list.html',
  styleUrls: ['../properties/property-list.scss', './lease-list.scss'],
})
export class LeaseList {
  private readonly data = inject(LeasesData);

  protected readonly status = signal<LeaseStatus>('ACTIVE');
  protected readonly leases = httpResource<Lease[]>(() => `/api/v1/leases?status=${this.status()}`);
  protected readonly actionError = signal('');
  /** Contrato cujo encerramento está sendo confirmado, e a data escolhida. */
  protected readonly ending = signal<number | null>(null);
  protected readonly endedOn = signal('');
  protected readonly indexLabels = ADJUSTMENT_INDEX_LABELS;
  protected readonly formatDate = formatIsoDate;
  protected readonly documentUrl = leaseDocumentUrl;

  protected startEnding(lease: Lease): void {
    this.actionError.set('');
    this.endedOn.set(todayIso());
    this.ending.set(lease.id);
  }

  protected async confirmEnd(lease: Lease): Promise<void> {
    if (!this.endedOn()) {
      this.actionError.set('Informe a data de encerramento.');
      return;
    }
    this.actionError.set('');
    try {
      await this.data.end(lease.id, this.endedOn());
      this.ending.set(null);
      this.leases.reload();
    } catch (e) {
      this.actionError.set(toApiError(e).message);
    }
  }
}
