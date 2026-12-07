import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { LoginRequest, Owner, OwnerUpdate, SignupRequest } from './owner.model';

/** Estado da sessão do locador. A sessão em si é um cookie HttpOnly gerido pelo backend. */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly ownerState = signal<Owner | null>(null);
  private loading: Promise<void> | null = null;

  readonly owner = this.ownerState.asReadonly();
  readonly isLoggedIn = computed(() => this.ownerState() !== null);

  /** Descobre se já existe sessão. Também faz o backend enviar o cookie XSRF-TOKEN. */
  ensureLoaded(): Promise<void> {
    this.loading ??= this.refresh();
    return this.loading;
  }

  async signup(request: SignupRequest): Promise<void> {
    this.setOwner(await firstValueFrom(this.http.post<Owner>('/api/v1/auth/signup', request)));
  }

  async login(request: LoginRequest): Promise<void> {
    this.setOwner(await firstValueFrom(this.http.post<Owner>('/api/v1/auth/login', request)));
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post<void>('/api/v1/auth/logout', null));
    } finally {
      this.clear();
      // O logout apaga o token CSRF; esta chamada faz o backend enviar um novo.
      await this.refresh();
    }
  }

  async updateProfile(update: OwnerUpdate): Promise<void> {
    this.setOwner(await firstValueFrom(this.http.put<Owner>('/api/v1/owners/me', update)));
  }

  /** Usado quando a API responde 401 (sessão expirada). */
  clear(): void {
    this.ownerState.set(null);
  }

  private setOwner(owner: Owner): void {
    this.ownerState.set(owner);
    this.loading = Promise.resolve();
  }

  private async refresh(): Promise<void> {
    try {
      this.ownerState.set(await firstValueFrom(this.http.get<Owner>('/api/v1/auth/me')));
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        this.ownerState.set(null);
        return;
      }
      this.loading = null;
      throw error;
    }
  }
}
