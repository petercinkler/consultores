import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { AUTH_API, AuthStore } from './auth-store';

/** Login, refresh and logout use the cookie, not the bearer token, and must never trigger a refresh. */
const isAuthEndpoint = (url: string) => url.startsWith(`${AUTH_API}/`) && !url.endsWith('/me');

const withToken = (req: HttpRequest<unknown>, token: string | null) =>
  token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req;

/**
 * Adds the bearer token to API calls. On a 401 it refreshes once (shared by all concurrent
 * requests, see AuthStore.refresh) and retries; if the refresh fails, the session has ended.
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith('/api/') || isAuthEndpoint(req.url)) {
    return next(req);
  }
  const auth = inject(AuthStore);
  const token = auth.accessToken();

  return next(withToken(req, token)).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401 || !token) {
        return throwError(() => error);
      }
      return from(auth.refresh()).pipe(
        switchMap((refreshed) => {
          if (!refreshed) {
            void auth.sessionExpired();
            return throwError(() => error);
          }
          return next(withToken(req, auth.accessToken()));
        }),
      );
    }),
  );
};
