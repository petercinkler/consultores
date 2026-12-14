import { inject } from '@angular/core';
import { CanMatchFn, Router, UrlSegment } from '@angular/router';
import { Role } from './auth.models';
import { AuthStore } from './auth-store';

const toLogin = (segments: UrlSegment[]) =>
  inject(Router).createUrlTree(['/login'], {
    queryParams: { returnUrl: '/' + segments.map((s) => s.path).join('/') },
  });

/** Signed-in users only; everyone else goes to /login and comes back afterwards. */
export const authGuard: CanMatchFn = (_route, segments) =>
  inject(AuthStore).isAuthenticated() || toLogin(segments);

/**
 * Restricts a lazy route to some roles. It is a CanMatch guard, so for a user without the role
 * the route does not match and its code chunk is never downloaded.
 */
export function roleGuard(...roles: Role[]): CanMatchFn {
  return (_route, segments) => {
    const auth = inject(AuthStore);
    if (!auth.isAuthenticated()) {
      return toLogin(segments);
    }
    return auth.hasAnyRole(roles) || inject(Router).createUrlTree(['/forbidden']);
  };
}

/** The login page is for signed-out visitors; signed-in users go to their dashboard. */
export const guestGuard: CanMatchFn = () =>
  !inject(AuthStore).isAuthenticated() || inject(Router).createUrlTree(['/']);
