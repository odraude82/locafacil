import { httpResource } from '@angular/common/http';
import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

import { AuthStore } from '../../core/auth/auth-store';
import { DashboardPanel } from '../dashboard/dashboard';

type NextStep = 'pix' | 'property' | 'tenant' | 'lease' | 'done' | 'loading';

@Component({
  selector: 'app-home',
  imports: [DashboardPanel, MatButtonModule, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly auth = inject(AuthStore);

  protected readonly firstName = computed(() => this.auth.owner()?.name.split(' ')[0] ?? '');

  private readonly properties = httpResource<unknown[]>(() => '/api/v1/properties');
  private readonly tenants = httpResource<unknown[]>(() => '/api/v1/tenants');
  private readonly leases = httpResource<unknown[]>(() => '/api/v1/leases');

  /** Com contrato ativo, o painel aparece mesmo vazio (spec 008, R-008.1). */
  protected readonly hasLeases = computed(
    () => this.leases.hasValue() && this.leases.value().length > 0,
  );

  /** Onboarding: chave Pix → imóvel → inquilino → contrato. */
  protected readonly nextStep = computed<NextStep>(() => {
    if (!this.auth.owner()?.pixKey) {
      return 'pix';
    }
    const lists = [this.properties, this.tenants, this.leases];
    if (lists.some((r) => r.error())) {
      return 'done';
    }
    if (!lists.every((r) => r.hasValue())) {
      return 'loading';
    }
    if (this.properties.value()!.length === 0) {
      return 'property';
    }
    if (this.tenants.value()!.length === 0) {
      return 'tenant';
    }
    return this.leases.value()!.length === 0 ? 'lease' : 'done';
  });
}
