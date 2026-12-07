import { Component, computed, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { RouterLink } from '@angular/router';

import { AuthStore } from '../../core/auth/auth-store';

@Component({
  selector: 'app-home',
  imports: [MatButtonModule, RouterLink],
  templateUrl: './home.html',
  styleUrl: './home.scss',
})
export class Home {
  private readonly auth = inject(AuthStore);

  protected readonly firstName = computed(() => this.auth.owner()?.name.split(' ')[0] ?? '');
  protected readonly needsPixKey = computed(() => !this.auth.owner()?.pixKey);
}
