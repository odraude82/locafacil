import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';

import { routes } from './app.routes';
import { AuthStore } from './core/auth/auth-store';

function fakeStore(loggedIn: boolean) {
  return {
    ensureLoaded: () => Promise.resolve(),
    isLoggedIn: () => loggedIn,
    owner: signal(loggedIn ? { name: 'Ana Souza', pixKey: null } : null),
    logout: () => Promise.resolve(),
  };
}

async function open(url: string, loggedIn: boolean) {
  TestBed.configureTestingModule({
    providers: [
      provideRouter(routes),
      provideHttpClient(),
      provideHttpClientTesting(),
      { provide: AuthStore, useValue: fakeStore(loggedIn) },
    ],
  });
  const harness = await RouterTestingHarness.create();
  await harness.navigateByUrl(url);
  const page = harness.fixture.nativeElement as HTMLElement;
  return { page, url: TestBed.inject(Router).url };
}

describe('Spec 013 — rota inicial', () => {
  it('CA-013.7: sem sessão, / leva a /entrar', async () => {
    const { page, url } = await open('/', false);
    expect(url).toBe('/entrar');
    expect(page.querySelector('app-login')).not.toBeNull();
  });

  it('CA-013.7: com sessão, / abre o início do painel', async () => {
    const { page, url } = await open('/', true);
    expect(url).toBe('/');
    expect(page.querySelector('app-home')).not.toBeNull();
  });
});
