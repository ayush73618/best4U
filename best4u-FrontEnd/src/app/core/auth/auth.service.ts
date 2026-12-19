import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, finalize, firstValueFrom, from, shareReplay, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { ApiResponse } from '../models/api-response.model';
import { User } from '../models/user.model';
import { ToastService } from '../services/toast.service';
import { isTokenExpired, tokenExpiresAt } from '../../shared/utilities/token-expiry';

const TOKEN_KEY = 'best4u:token';
const USER_KEY = 'best4u:user';
const SESSION_EXPIRED_MESSAGE =
  "Your session has expired, so you've been logged out. Please log in again.";
// Largest delay setTimeout supports.
const MAX_TIMER_MS = 2_147_483_647;

interface AuthResponseData extends User {
  token: string;
}

export interface RegisterPayload {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  mobileNumber?: string;
}

/** Result of login/register: either a finished session or a code challenge to answer. */
export interface LoginResult {
  requires2fa: boolean;
  challengeId: string | null;
  maskedEmail: string | null;
  session: AuthResponseData | null;
}

export interface LoginPayload {
  email: string;
  password: string;
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly toastService = inject(ToastService);
  private expiryTimer?: ReturnType<typeof setTimeout>;
  private refreshInFlight?: Observable<boolean>;

  // Signal-based, matching every other piece of state in this app.
  readonly currentUser = signal<User | null>(this.loadStoredUser());
  readonly isAuthenticated = computed(() => this.currentUser() !== null);

  constructor() {
    if (!this.isAuthenticated()) return;
    if (isTokenExpired(this.getToken())) {
      // The access token ran out while the app was closed; the refresh cookie
      // may still be valid. Deferred because the HTTP interceptors inject this
      // service, which would be a circular dependency during construction.
      queueMicrotask(() => this.renew());
    } else {
      this.scheduleExpiry();
    }
  }

  register(payload: RegisterPayload): Observable<ApiResponse<LoginResult>> {
    return this.http
      .post<ApiResponse<LoginResult>>(`${environment.apiBaseUrl}/auth/register`, payload)
      .pipe(tap((res) => this.storeIfSession(res.data)));
  }

  login(payload: LoginPayload): Observable<ApiResponse<LoginResult>> {
    return this.http
      .post<ApiResponse<LoginResult>>(`${environment.apiBaseUrl}/auth/login`, payload)
      .pipe(tap((res) => this.storeIfSession(res.data)));
  }

  /** Second step: trade the emailed code for a session. */
  verifyCode(challengeId: string, code: string): Observable<ApiResponse<AuthResponseData>> {
    return this.http
      .post<ApiResponse<AuthResponseData>>(
        `${environment.apiBaseUrl}/auth/2fa/verify`, { challengeId, code }, { withCredentials: true })
      .pipe(tap((res) => this.storeSession(res.data)));
  }

  resendCode(challengeId: string): Observable<ApiResponse<LoginResult>> {
    return this.http.post<ApiResponse<LoginResult>>(`${environment.apiBaseUrl}/auth/2fa/resend`, { challengeId });
  }

  private storeIfSession(result: LoginResult): void {
    if (result.session) this.storeSession(result.session);
  }

  logout(): void {
    // Best effort: revokes the refresh token server-side and clears the cookie.
    this.http.post(`${environment.apiBaseUrl}/auth/logout`, {}, { withCredentials: true }).subscribe({ error: () => {} });
    this.clearSession();
    this.router.navigateByUrl('/');
  }

  /**
   * Exchanges the refresh cookie for a new access token. Emits false only when
   * the server rejects the session; network and server failures are errors, so
   * a blip never logs anyone out. Callers in this tab share one request, and a
   * Web Lock serialises tabs, because each refresh token can be used only once.
   */
  refresh(): Observable<boolean> {
    if (!this.refreshInFlight) {
      const before = this.getToken();
      this.refreshInFlight = from(this.exclusively(() => this.doRefresh(before))).pipe(
        finalize(() => (this.refreshInFlight = undefined)),
        shareReplay(1),
      );
    }
    return this.refreshInFlight;
  }

  private async doRefresh(before: string | null): Promise<boolean> {
    const current = this.getToken();
    if (current !== before && !isTokenExpired(current)) {
      // Another tab renewed the session while we waited for the lock.
      this.currentUser.set(this.loadStoredUser());
      this.scheduleExpiry();
      return true;
    }
    try {
      const res = await firstValueFrom(
        this.http.post<ApiResponse<AuthResponseData>>(
          `${environment.apiBaseUrl}/auth/refresh`, {}, { withCredentials: true }),
      );
      this.storeSession(res.data);
      return true;
    } catch (err) {
      if ((err as { status?: number }).status === 401) return false;
      throw err;
    }
  }

  private exclusively<T>(work: () => Promise<T>): Promise<T> {
    const locks = typeof navigator !== 'undefined' ? navigator.locks : undefined;
    return locks ? (locks.request('best4u:refresh', work) as Promise<T>) : work();
  }

  private renew(): void {
    this.refresh().subscribe({
      next: (ok) => {
        if (!ok) this.expireSession();
      },
      error: () => {
        clearTimeout(this.expiryTimer);
        this.expiryTimer = setTimeout(() => this.renew(), 30_000);
      },
    });
  }

  forgotPassword(email: string): Observable<ApiResponse<void>> {
    return this.http.post<ApiResponse<void>>(`${environment.apiBaseUrl}/auth/forgot-password`, { email });
  }

  resetPassword(token: string, password: string): Observable<ApiResponse<void>> {
    return this.http.post<ApiResponse<void>>(`${environment.apiBaseUrl}/auth/reset-password`, { token, password });
  }

  // Logs out because the token is no longer accepted. Does nothing if
  // already logged out, so several failing requests show only one message.
  expireSession(): void {
    if (!this.isAuthenticated()) return;
    this.logout();
    this.toastService.info(SESSION_EXPIRED_MESSAGE);
  }

  getToken(): string | null {
    return localStorage.getItem(TOKEN_KEY);
  }

  private storeSession(data: AuthResponseData): void {
    const { token, ...user } = data;
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    this.currentUser.set(user);
    this.scheduleExpiry();
  }

  private clearSession(): void {
    clearTimeout(this.expiryTimer);
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
    this.currentUser.set(null);
  }

  // Renews the access token a minute before it runs out; if renewal fails
  // (refresh cookie expired or revoked) the user is logged out.
  private scheduleExpiry(): void {
    clearTimeout(this.expiryTimer);
    const delay = tokenExpiresAt(this.getToken()) - Date.now() - 60_000;
    this.expiryTimer = setTimeout(
      () => this.renew(),
      Math.min(Math.max(delay, 0), MAX_TIMER_MS),
    );
  }

  private loadStoredUser(): User | null {
    if (typeof localStorage === 'undefined') return null;
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as User;
    } catch {
      return null;
    }
  }

    // Updates the local signal + localStorage immediately after a
  // successful "apply for seller" call, without a second network round
  // trip - we already know the outcome, no need to re-fetch it.
  markSellerApplicationPending(): void {
    const user = this.currentUser();
    if (!user) return;
    const updated: User = { ...user, sellerStatus: 'PENDING' };
    this.currentUser.set(updated);
    localStorage.setItem(USER_KEY, JSON.stringify(updated));
  }

    // Called after a profile update to keep the stored session in sync
  // without a full re-login. Only updates the fields the profile form
  // can change — email and roles are never user-editable.
  refreshFromResponse(data: { token: string; firstName: string; lastName: string }): void {
    const current = this.currentUser();
    if (!current) return;

    const updated: User = {
      ...current,
      firstName: data.firstName,
      lastName: data.lastName,
    };

    localStorage.setItem(TOKEN_KEY, data.token);
    localStorage.setItem(USER_KEY, JSON.stringify(updated));
    this.currentUser.set(updated);
    this.scheduleExpiry();
  }
}