import { CurrencyPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { PropertiesData } from './properties-data';
import { PROPERTY_TYPE_LABELS, Property, propertyTitle } from './property.model';

@Component({
  selector: 'app-property-list',
  imports: [CurrencyPipe, MatButtonModule, MatButtonToggleModule, RouterLink],
  templateUrl: './property-list.html',
  styleUrl: './property-list.scss',
})
export class PropertyList {
  private readonly data = inject(PropertiesData);

  protected readonly showArchived = signal(false);
  protected readonly properties = httpResource<Property[]>(
    () => `/api/v1/properties?archived=${this.showArchived()}`,
  );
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
      this.properties.reload();
    } catch (e) {
      this.actionError.set(toApiError(e).message);
    }
  }
}
