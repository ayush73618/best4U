import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { authInterceptor } from '../interceptors/auth.interceptor';
import { errorInterceptor } from '../interceptors/error.interceptor';
import { AuthService } from './auth.service';

function token(secondsFromNow: number): string {
  const exp = Math.floor(Date.now() / 1000) + secondsFromNow;
  return `h.${btoa(JSON.stringify({ exp })).replace(/=+$/, '')}.s`;
}

const user = { userId: 1, firstName: 'Test', lastName: 'User', email: 't@example.com', roles: ['USER'] };
const settle = () => new Promise((r) => setTimeout(r, 30));

describe('AuthService session restore', () => {
  const store = new Map<string, string>();

  beforeEach(() => {
    store.clear();
    // Run without Web Locks; the runtime's implementation is not the browser's.
    vi.stubGlobal('navigator', {});
    vi.stubGlobal('localStorage', {
      getItem: (k: string) => store.get(k) ?? null,
      setItem: (k: string, v: string) => void store.set(k, v),
      removeItem: (k: string) => void store.delete(k),
    });
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor, errorInterceptor])),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigateByUrl: vi.fn() } },
      ],
    });
  });

  afterEach(() => vi.unstubAllGlobals());

  it('renews an expired access token on startup and stays logged in', async () => {
    store.set('best4u:token', token(-60));
    store.set('best4u:user', JSON.stringify(user));
    const auth = TestBed.inject(AuthService);
    await settle();

    const req = TestBed.inject(HttpTestingController).expectOne((r) => r.url.endsWith('/auth/refresh'));
    expect(req.request.withCredentials).toBe(true);
    const fresh = token(900);
    req.flush({ success: true, message: '', data: { ...user, token: fresh } });
    await settle();

    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.getToken()).toBe(fresh);
  });

  it('logs out when the server rejects the refresh cookie', async () => {
    store.set('best4u:token', token(-60));
    store.set('best4u:user', JSON.stringify(user));
    const auth = TestBed.inject(AuthService);
    await settle();

    const http = TestBed.inject(HttpTestingController);
    http.expectOne((r) => r.url.endsWith('/auth/refresh'))
      .flush({ message: 'no' }, { status: 401, statusText: 'Unauthorized' });
    await settle();

    expect(auth.isAuthenticated()).toBe(false);
  });
});
