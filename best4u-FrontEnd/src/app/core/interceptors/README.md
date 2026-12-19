# core/interceptors

Registered in `app.config.ts`:

- **authInterceptor** - adds the Bearer token, sends cookies for refresh, and renews the token through `/auth/refresh` when it expires.
- **errorInterceptor** - turns server errors into plain-language messages. A 401 logs the user out only when they were signed in and the request was not login/register, so a wrong password never navigates away from the open dialog.
