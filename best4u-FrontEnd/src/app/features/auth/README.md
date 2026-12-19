# features/auth

Sign-in and registration are handled by the dialog in `shared/components/auth-modal` (two-panel on desktop, with an emailed-code step). `auth.routes.ts` keeps old `/auth/login` and `/auth/register` links working by opening the dialog.

`password/` holds the pages reached from emails: forgot password, reset password and verify email.
