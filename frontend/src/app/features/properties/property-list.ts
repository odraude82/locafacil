import { CurrencyPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { AuthStore } from '../../core/auth/auth-store';
import { PropertiesData } from './properties-data';
import {
  PROPERTY_TYPE_LABELS,
  Property,
  propertyLimitNotice,
  propertyTitle,
} from './property.model';

@Component({
  selector: 'app-property-list',
  imports: [CurrencyPipe, MatButtonModule, MatButtonToggleModule, RouterLink],
  templateUrl: './property-list.html',
  styleUrl: './property-list.scss',
})
export class PropertyList {
  private readonly data = inject(PropertiesData);

  private readonly limit = inject(AuthStore).owner()?.propertyLimit ?? 1;

  protected readonly showArchived = signal(false);
  /** Sempre carregados: o limite conta só os ativos, mesmo com a lista em "Arquivados". */
  protected readonly active = httpResource<Property[]>(() => '/api/v1/properties');
  private readonly archived = httpResource<Property[]>(() =>
    this.showArchived() ? '/api/v1/properties?archived=true' : undefined,
  );
  protected readonly properties = computed(() =>
    this.showArchived() ? this.archived : this.active,
  );
  protected readonly atLimit = computed(
    () => this.active.hasValue() && this.active.value().length >= this.limit,
  );
  protected readonly limitNotice = propertyLimitNotice(this.limit);
  protected readonly actionError = signal('');
  protected readonly typeLabels = PROPERTY_TYPE_LABELS;
  protected readonly title = propertyTitle;

  protected address(p: Property): string {
    const line = [p.complement, p.neighborhood].filter(Boolean).join(', ');
    return `${line ? line + ' · ' : ''}${p.city}/${p.state}`;
  }

  protected async setArchived(p: Property, archived: boolean): Promise<void> {
    this.actionError.set('');
    try {
      await this.data.setArchived(p.id, archived);
      this.active.reload();
      this.archived.reload();
    } catch (e) {
      this.actionError.set(toApiError(e).message);
    }
  }
}
