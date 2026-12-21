import { TestBed } from '@angular/core/testing';
import { PartialMatchRouteSnapshot, Route, Router, UrlSegment, UrlTree } from '@angular/router';

import { authGuard, guestGuard } from './auth-guards';
import { AuthStore } from './auth-store';

function fakeStore(loggedIn: boolean) {
  return { ensureLoaded: () => Promise.resolve(), isLoggedIn: () => loggedIn };
}

function run(guard: typeof authGuard, loggedIn: boolean) {
  TestBed.configureTestingModule({
    providers: [{ provide: AuthStore, useValue: fakeStore(loggedIn) }],
  });
  return TestBed.runInInjectionContext(() =>
    guard({} as Route, [] as UrlSegment[], {} as PartialMatchRouteSnapshot),
  );
}

function urlOf(result: unknown): string {
  return TestBed.inject(Router).serializeUrl(result as UrlTree);
}

describe('authGuard', () => {
  it('lets a logged-in owner through', async () => {
    expect(await run(authGuard, true)).toBe(true);
  });

  it('sends visitors to the login page', async () => {
    expect(urlOf(await run(authGuard, false))).toBe('/entrar');
  });
});

describe('guestGuard', () => {
  it('lets visitors see login and signup', async () => {
    expect(await run(guestGuard, false)).toBe(true);
  });

  it('sends a logged-in owner to the home page', async () => {
    expect(urlOf(await run(guestGuard, true))).toBe('/');
  });
});
