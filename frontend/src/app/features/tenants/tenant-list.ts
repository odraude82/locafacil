import { httpResource } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { RouterLink } from '@angular/router';

import { toApiError } from '../../core/api-error';
import { formatPhone } from '../../core/br-docs';
import { TenantsData } from './tenants-data';
import { Tenant } from './tenant.model';

@Component({
  selector: 'app-tenant-list',
  imports: [MatButtonModule, MatButtonToggleModule, RouterLink],
  templateUrl: './tenant-list.html',
  styleUrl: '../properties/property-list.scss',
})
export class TenantList {
  private readonly data = inject(TenantsData);

  protected readonly showArchived = signal(false);
  protected readonly tenants = httpResource<Tenant[]>(
    () => `/api/v1/tenants?archived=${this.showArchived()}`,
  );
  protected readonly actionError = signal('');
  protected readonly formatPhone = formatPhone;

  protected async setArchived(t: Tenant, archived: boolean): Promise<void> {
    this.actionError.set('');
    try {
      await this.data.setArchived(t.id, archived);
      this.tenants.reload();
    } catch (e) {
      this.actionError.set(toApiError(e).message);
    }
  }
}
