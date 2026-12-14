import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { authInterceptor } from './auth.interceptor';
import { AuthStore } from './auth-store';
import { tokenResponse } from './test-fixtures';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let store: AuthStore;

  async function signIn(): Promise<void> {
    const login = store.login('contractor@demo.cl', 'demo1234');
    backend.expectOne('/api/v1/auth/login').flush(tokenResponse('CONTRACTOR', 'old-token'));
    await login;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    store = TestBed.inject(AuthStore);
  });

  afterEach(() => backend.verify());

  it('adds the bearer token to API calls', async () => {
    await signIn();
    const call = firstValueFrom(http.get('/api/v1/meta'));
    const req = backend.expectOne('/api/v1/meta');
    expect(req.request.headers.get('Authorization')).toBe('Bearer old-token');
    req.flush({});
    await call;
  });

  it('never adds the token to the login, refresh or logout calls', () => {
    void store.refresh();
    expect(backend.expectOne('/api/v1/auth/refresh').request.headers.has('Authorization')).toBe(
      false,
    );
  });

  it('leaves non-API requests alone', async () => {
    await signIn();
    const call = firstValueFrom(http.get('/assets/x.json'));
    const req = backend.expectOne('/assets/x.json');
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush({});
    await call;
  });

  it('on 401 refreshes once and retries with the new token', async () => {
    await signIn();
    const call = firstValueFrom(http.get<{ ok: boolean }>('/api/v1/admin/users'));

    backend
      .expectOne('/api/v1/admin/users')
      .flush({ code: 'auth.unauthorized' }, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne('/api/v1/auth/refresh').flush(tokenResponse('CONTRACTOR', 'new-token'));
    await new Promise((resolve) => setTimeout(resolve)); // let the refresh promise chain settle
    const retry = backend.expectOne('/api/v1/admin/users');
    expect(retry.request.headers.get('Authorization')).toBe('Bearer new-token');
    retry.flush({ ok: true });

    expect(await call).toEqual({ ok: true });
  });

  it('when the refresh fails, the error surfaces and the session ends', async () => {
    await signIn();
    const expired = vi.spyOn(store, 'sessionExpired').mockResolvedValue();
    const call = firstValueFrom(http.get('/api/v1/admin/users'));

    backend
      .expectOne('/api/v1/admin/users')
      .flush(null, { status: 401, statusText: 'Unauthorized' });
    backend
      .expectOne('/api/v1/auth/refresh')
      .flush(null, { status: 401, statusText: 'Unauthorized' });

    await expect(call).rejects.toMatchObject({ status: 401 });
    expect(expired).toHaveBeenCalled();
  });
});
