import { HttpClient } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { Router } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Role, TokenResponse, User } from './auth.models';

export const AUTH_API = '/api/v1/auth';

/**
 * Session state as signals. The access token lives only in memory, never in storage, so an XSS
 * bug cannot read a long-lived credential. A page reload restores the session from the HttpOnly
 * refresh cookie (see {@link restoreSession}).
 */
@Injectable({ providedIn: 'root' })
export class AuthStore {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly _user = signal<User | null>(null);
  private readonly _accessToken = signal<string | null>(null);
  private pendingRefresh: Promise<boolean> | null = null;

  readonly user = this._user.asReadonly();
  readonly accessToken = this._accessToken.asReadonly();
  readonly isAuthenticated = computed(() => this._user() !== null);
  readonly roles = computed<readonly Role[]>(() => this._user()?.roles ?? []);

  hasAnyRole(roles: readonly Role[]): boolean {
    const mine = this.roles();
    return roles.some((role) => mine.includes(role));
  }

  async login(email: string, password: string): Promise<User> {
    const response = await firstValueFrom(
      this.http.post<TokenResponse>(`${AUTH_API}/login`, { email, password }),
    );
    this.apply(response);
    return response.user;
  }

  /** Called once before the first navigation. A missing or expired cookie just means "signed out". */
  async restoreSession(): Promise<void> {
    await this.refresh();
  }

  /**
   * Exchanges the refresh cookie for a new access token. Concurrent callers (several requests
   * failing with 401 at once) share one request, because the server rotates the cookie and would
   * treat a second use of the old one as token theft.
   */
  refresh(): Promise<boolean> {
    this.pendingRefresh ??= firstValueFrom(
      this.http.post<TokenResponse>(`${AUTH_API}/refresh`, null),
    )
      .then((response) => {
        this.apply(response);
        return true;
      })
      .catch(() => {
        this.clear();
        return false;
      })
      .finally(() => {
        this.pendingRefresh = null;
      });
    return this.pendingRefresh;
  }

  /** The access token could not be renewed mid-session: send the user to log in again. */
  async sessionExpired(): Promise<void> {
    const returnUrl = this.router.url;
    this.clear();
    await this.router.navigate(['/login'], { queryParams: { returnUrl, expired: 1 } });
  }

  async logout(): Promise<void> {
    try {
      await firstValueFrom(this.http.post<void>(`${AUTH_API}/logout`, null));
    } finally {
      this.clear();
      await this.router.navigateByUrl('/login');
    }
  }

  private apply(response: TokenResponse): void {
    this._accessToken.set(response.accessToken);
    this._user.set(response.user);
  }

  private clear(): void {
    this._accessToken.set(null);
    this._user.set(null);
  }
}
