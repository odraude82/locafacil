import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';

import { AuthStore } from './auth-store';
import { Owner } from './owner.model';

const ANA: Owner = {
  name: 'Ana Souza',
  email: 'ana@ex.com',
  pixKeyType: null,
  pixKey: null,
  propertyLimit: 1,
};

describe('AuthStore', () => {
  let store: AuthStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    store = TestBed.inject(AuthStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('loads the current owner when a session exists', async () => {
    const loaded = store.ensureLoaded();
    http.expectOne('/api/v1/auth/me').flush(ANA);
    await loaded;

    expect(store.owner()).toEqual(ANA);
    expect(store.isLoggedIn()).toBe(true);
  });

  it('treats 401 as logged out and asks the server only once', async () => {
    const first = store.ensureLoaded();
    const second = store.ensureLoaded();
    http.expectOne('/api/v1/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    await Promise.all([first, second]);

    expect(store.isLoggedIn()).toBe(false);
  });

  it('keeps the owner returned by login', async () => {
    const login = store.login({ email: 'ana@ex.com', password: 'senha-segura-123' });
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.method).toBe('POST');
    req.flush(ANA);
    await login;

    expect(store.owner()).toEqual(ANA);
  });

  it('logs out and fetches a fresh CSRF token', async () => {
    const login = store.login({ email: 'ana@ex.com', password: 'senha-segura-123' });
    http.expectOne('/api/v1/auth/login').flush(ANA);
    await login;

    const logout = store.logout();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });
    await Promise.resolve();
    http.expectOne('/api/v1/auth/me').flush(null, { status: 401, statusText: 'Unauthorized' });
    await logout;

    expect(store.isLoggedIn()).toBe(false);
  });

  it('updates the owner with the normalized profile from the server', async () => {
    const update = store.updateProfile({
      name: 'Ana',
      pixKeyType: 'PHONE',
      pixKey: '(11) 98765-4321',
    });
    http
      .expectOne('/api/v1/owners/me')
      .flush({ ...ANA, pixKeyType: 'PHONE', pixKey: '+5511987654321' });
    await update;

    expect(store.owner()?.pixKey).toBe('+5511987654321');
  });
});
