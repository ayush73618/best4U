# core/guards

Route guards:

- `authGuard` - must be signed in (opens the sign-in dialog).
- `adminGuard` - admin only.
- `sellerGuard` - approved sellers only (`sellerStatus === 'APPROVED'`).
- `shopperGuard` - cart, checkout and orders: guests get the sign-in dialog, admins and sellers are sent to their own portal.

The backend enforces the same rules; guards only provide navigation and a better experience.
