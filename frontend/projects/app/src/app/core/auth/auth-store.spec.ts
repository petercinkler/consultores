import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { AuthStore } from './auth-store';
import { tokenResponse } from './test-fixtures';

describe('AuthStore', () => {
  let store: AuthStore;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    store = TestBed.inject(AuthStore);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('starts signed out', () => {
    expect(store.isAuthenticated()).toBe(false);
    expect(store.roles()).toEqual([]);
  });

  it('login stores the user and the in-memory token', async () => {
    const done = store.login('manager@demo.cl', 'demo1234');
    const req = http.expectOne('/api/v1/auth/login');
    expect(req.request.body).toEqual({ email: 'manager@demo.cl', password: 'demo1234' });
    req.flush(tokenResponse('MANAGER'));
    await done;

    expect(store.isAuthenticated()).toBe(true);
    expect(store.accessToken()).toBe('access-1');
    expect(store.hasAnyRole(['MANAGER', 'ADMIN'])).toBe(true);
    expect(store.hasAnyRole(['CONTRACTOR'])).toBe(false);
  });

  it('shares one refresh request between concurrent callers', async () => {
    const first = store.refresh();
    const second = store.refresh();
    http.expectOne('/api/v1/auth/refresh').flush(tokenResponse('CONTRACTOR', 'access-2'));

    expect(await first).toBe(true);
    expect(await second).toBe(true);
    expect(store.accessToken()).toBe('access-2');
  });

  it('a failed refresh leaves the user signed out', async () => {
    const result = store.refresh();
    http
      .expectOne('/api/v1/auth/refresh')
      .flush({ code: 'auth.invalid-refresh-token' }, { status: 401, statusText: 'Unauthorized' });

    expect(await result).toBe(false);
    expect(store.isAuthenticated()).toBe(false);
  });

  it('logout revokes the session and goes to /login even if the call fails', async () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    const login = store.login('admin@demo.cl', 'demo1234');
    http.expectOne('/api/v1/auth/login').flush(tokenResponse('ADMIN'));
    await login;

    const logout = store.logout();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 500, statusText: 'Error' });
    await expect(logout).rejects.toBeTruthy();

    expect(store.isAuthenticated()).toBe(false);
    expect(navigate).toHaveBeenCalledWith('/login');
  });
});
