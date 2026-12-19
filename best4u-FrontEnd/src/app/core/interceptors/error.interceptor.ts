import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { ApiError } from '../models/api-error';
import { catchError, from, switchMap, throwError } from 'rxjs';

const GENERIC = 'Something went wrong. Please try again in a moment.';

export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const authService = inject(AuthService);

  return next(req).pipe(
    catchError((error: HttpErrorResponse) => {
      if (error.status === 401) {
        // A wrong password on /auth/login also returns 401, but that is
        // not an expired session: let it propagate so the modal's own
        // error handler can display the message.
        const isAuthCall = req.url.includes('/auth/login') || req.url.includes('/auth/register')
            || req.url.includes('/auth/2fa') || req.url.includes('/auth/refresh') || req.url.includes('/auth/forgot')
            || req.url.includes('/auth/reset');

        if (!isAuthCall && authService.isAuthenticated()) {
          // The access token was rejected: try the refresh cookie once, then replay the request.
          return authService.refresh().pipe(
            switchMap((ok) => {
              if (!ok) {
                authService.expireSession();
                return throwError(() => new ApiError('Please log in to continue.', 401));
              }
              const token = authService.getToken();
              return next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req);
            }),
          );
        }
        if (!isAuthCall) {
          return throwError(() => new ApiError('Please log in to continue.', 401));
        }
      }

      // File-download requests use responseType: 'blob', so an error
      // body arrives as a Blob too, not parsed JSON - read it as text.
      if (error.error instanceof Blob) {
        return from(error.error.text()).pipe(
          switchMap((text) => {
            let message = GENERIC;
            try {
              message = JSON.parse(text).message ?? message;
            } catch {
              // body wasn't JSON — keep the generic message
            }
            return throwError(() => new ApiError(message, error.status));
          })
        );
      }

      const message = error.error?.message ?? GENERIC;
      return throwError(() => new ApiError(message, error.status));
    })
  );
};
