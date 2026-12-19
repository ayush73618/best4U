# Best4U Frontend

Angular 22 application for Best4U: a marketplace (shoppers, a seller portal, an admin console) plus a toolbox (money calculators, work tools, document tools, developer tools, trip planner). It uses standalone components, signals, zoneless change detection and lazy-loaded routes. See the repository root [README](../README.md) for the full-stack setup.

## Tech stack

- Angular 22 (standalone components, signals, zoneless), TypeScript, RxJS
- Angular Material for select/input-heavy tool screens
- SCSS with CSS custom properties (`--b4u-*`) for light and dark themes
- Vitest for unit tests (`ng test`)
- Playwright + axe-core (outside the repo) for end-to-end and accessibility checks

## Getting started

```bash
npm install
npm start                    # http://localhost:4200  (needs the backend on :8080)
npm run build                # production build -> dist/best4u-frontend/browser
npx ng test --watch=false    # unit tests
```

The API address is in `src/environments/environment.ts` (`apiBaseUrl: http://localhost:8080/api`; `serverOrigin` is used to resolve uploaded image paths).

## Project structure

```text
src/app/
├── core/
│   ├── auth/          AuthService, AuthModalService, RoleService
│   ├── guards/        authGuard, adminGuard, sellerGuard, shopperGuard
│   ├── interceptors/  authInterceptor (Bearer token + refresh), errorInterceptor
│   ├── models/        API and domain types
│   └── services/      Api, Cart, QuickAdd, Image, Notification, Toast, Theme, currency, ...
├── layout/            header (storefront + portal variants), footer, category bar
├── shared/
│   ├── components/    icon, stars, product-card, portal-shell, portal-dashboard, tab-shell,
│   │                  auth-modal, account-menu, cart-badge, notification-bell, search-bar,
│   │                  empty-state, skeleton, toast, ...
│   ├── directives/    reveal
│   └── pipes/         inr (₹ formatting)
└── features/
    ├── home/          marketplace home
    ├── shop/          product list, product detail, cart, checkout, orders, order detail
    ├── seller/        seller portal (dashboard, listings, new product, orders, coupons, delivery)
    ├── admin/         admin console (dashboard, sellers, products, orders, delivery, coupons)
    ├── sell/          "become a seller" landing and application
    ├── profile/       account page
    ├── money/ work/ docs/ code/ travel/ tools/   the toolbox
src/assets/styles/     _design.scss (tokens, utilities), colour/typography/spacing partials, per-area partials
```

## Routes

| Route | Area | Guard |
|---|---|---|
| `/` | Home | none |
| `/shop`, `/shop/products/:id` | Catalogue | none |
| `/shop/cart`, `/shop/checkout`, `/shop/orders`, `/shop/orders/:id` | Shopping | `shopperGuard` (guests get the sign-in dialog; admins and sellers are sent to their portal) |
| `/sell` | Seller landing and application | none |
| `/seller/*` | Seller portal | `sellerGuard` (approved seller) |
| `/admin/*` | Admin console | `adminGuard` |
| `/profile` | Account | `authGuard` |
| `/money`, `/docs`, `/code`, `/tools` | Tools | none |
| `/work`, `/travel` | Personal tools | `authGuard` |

Legacy paths (`/shop/my-listings`, `/shop/sell`, `/shop/coupons`, `/shop/delivery-settings`, `/auth/login`, `/auth/register`) redirect or open the sign-in dialog.

## Design system

Defined in `src/assets/styles/_design.scss`:

- **Tokens:** brand teal, warm accent (`--b4u-cta`), deal red, success, star, surfaces, radii, shadows, `--b4u-page-max` (1320px), all with dark-theme values.
- **Utilities:** `.b4u-container`, `.btn` (+ `--cta`, `--brand`, `--ghost`, `--lg`, `--sm`, `--block`), `.surface-card`, `.badge`, `.chip`, `.price`, `.section-head`, `.product-grid`.
- **Components:** `<app-icon name="cart">`, `<app-stars>`, `<app-product-card [product]>`, `PortalShell`, `PortalDashboard`, and the `inr` pipe.

Large-screen rules: content is centred in a 1320px column; checkout/cart/profile/forms use two columns on wide screens; tool pages put inputs and results side by side; everything collapses to one column on phones.

## Conventions

- Standalone components; `loadComponent` / `loadChildren` for lazy routes.
- Signals for local state (`signal`, `computed`); no global store.
- API URLs only through `ApiService` and environment config; images only through `ImageService`.
- Money is formatted with the `inr` pipe; the server calculates prices, the UI only displays them.
- Reuse tokens and utilities from `_design.scss` instead of hard-coding colours and spacing.
- Auth forms are real `<form>`s with `autocomplete` attributes so browsers can save credentials.

## How to add a feature

1. Create a folder under `src/app/features/<name>` with a `<name>.routes.ts`.
2. Register it in `src/app/app.routes.ts` with `loadChildren`.
3. Add a shell component if it has several pages (`TabShell` for tab-style areas, `PortalShell` for sidebar portals).
4. Reuse `core` and `shared`; add guards in the route file.
5. Check the page at 390px, 1440px and 2560px in light and dark.

## Quality checks

```bash
npm run build                 # no errors; budgets produce warnings only
npx ng test --watch=false     # 6 unit tests
```

Also worth running before a release: an axe audit (0 serious/critical in both themes) and a 390px overflow check.
