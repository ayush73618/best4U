# core/auth

Authentication and role state.

- `auth.service.ts` - current user and token as signals; login, register, 2FA verify/resend, refresh, logout, profile and seller-application calls.
- `auth-modal.service.ts` - opens the sign-in dialog in login or register mode and remembers the page to return to.
- `role.service.ts` - `isAdmin`, `isSeller`, `isPortalUser` and `homePath` (`/admin`, `/seller` or `/`). Use it instead of checking role strings in components.

The access token (15 minutes) is kept in `localStorage`; the refresh token is an httpOnly cookie managed by the browser and the backend.
