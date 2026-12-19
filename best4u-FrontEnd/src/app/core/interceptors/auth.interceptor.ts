import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { switchMap } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { isTokenExpired } from '../../shared/utilities/token-expiry';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);
  const isAuthEndpoint = req.url.includes('/auth/');

  // The refresh cookie only travels on /auth/* calls.
  if (isAuthEndpoint) return next(req.clone({ withCredentials: true, ...withToken(authService, req) }));

  const token = authService.getToken();
  if (!token) return next(req);

  // Catches expiry the timer missed (e.g. the computer was asleep): renew first, then send.
  if (isTokenExpired(token)) {
    return authService.refresh().pipe(
      switchMap(() => {
        const fresh = authService.getToken();
        return next(fresh ? req.clone({ setHeaders: { Authorization: `Bearer ${fresh}` } }) : req);
      }),
    );
  }

  return next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));
};

function withToken(auth: AuthService, req: { url: string }) {
  const token = auth.getToken();
  const sendsToken = token && !req.url.includes('/auth/login') && !req.url.includes('/auth/register')
    && !req.url.includes('/auth/2fa') && !req.url.includes('/auth/refresh') && !req.url.includes('/auth/forgot') && !req.url.includes('/auth/reset');
  return sendsToken ? { setHeaders: { Authorization: `Bearer ${token}` } } : {};
}
