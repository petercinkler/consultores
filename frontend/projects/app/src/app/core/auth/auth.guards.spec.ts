import { EnvironmentInjector, runInInjectionContext } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { CanMatchFn, provideRouter, Route, UrlSegment, UrlTree } from '@angular/router';
import { authGuard, guestGuard, roleGuard } from './auth.guards';
import { Role } from './auth.models';
import { AuthStore } from './auth-store';
import { testUser } from './test-fixtures';

describe('route guards', () => {
  const segments = [new UrlSegment('invoices', {}), new UrlSegment('new', {})];
  let signedInAs: Role | null;

  beforeEach(() => {
    signedInAs = null;
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthStore,
          useValue: {
            isAuthenticated: () => signedInAs !== null,
            hasAnyRole: (roles: Role[]) => signedInAs !== null && roles.includes(signedInAs),
            user: () => (signedInAs ? testUser(signedInAs) : null),
          },
        },
      ],
    });
  });

  const run = (guard: typeof authGuard) =>
    runInInjectionContext(TestBed.inject(EnvironmentInjector), () =>
      guard({} as Route, segments, {} as Parameters<CanMatchFn>[2]),
    );

  const url = (result: unknown) => (result as UrlTree).toString();

  it('authGuard sends anonymous visitors to login with a return URL', () => {
    expect(url(run(authGuard))).toBe('/login?returnUrl=%2Finvoices%2Fnew');
    signedInAs = 'CONTRACTOR';
    expect(run(authGuard)).toBe(true);
  });

  it('roleGuard lets the listed roles through', () => {
    signedInAs = 'MANAGER';
    expect(run(roleGuard('MANAGER', 'ADMIN'))).toBe(true);
  });

  it('roleGuard sends other roles to /forbidden', () => {
    signedInAs = 'CONTRACTOR';
    expect(url(run(roleGuard('MANAGER', 'ADMIN')))).toBe('/forbidden');
  });

  it('roleGuard sends anonymous visitors to login', () => {
    expect(url(run(roleGuard('ADMIN')))).toContain('/login?returnUrl=');
  });

  it('guestGuard keeps signed-in users away from the login page', () => {
    expect(run(guestGuard)).toBe(true);
    signedInAs = 'ADMIN';
    expect(url(run(guestGuard))).toBe('/');
  });
});
