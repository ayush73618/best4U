# Frontend Architecture

## Purpose

Best4U Frontend groups the product by domain (shop, seller portal, admin console, tools) instead of by technical type. Each area is lazy-loaded, self-contained and built from the same design system. The backend side is described in [../BEST4U_ARCHITECTURE.md](../BEST4U_ARCHITECTURE.md).

## Core stack

Angular 22, standalone components, signals, zoneless change detection, router-based lazy loading, `HttpClient` with interceptors, Angular Material for form-heavy tool screens, SCSS driven by CSS custom properties.

## Structure

```text
src/app/
├── core/       auth/ guards/ interceptors/ models/ services/
├── layout/     header/ footer/ category-bar/
├── shared/     components/ directives/ pipes/
└── features/   home shop seller admin sell profile money work docs code travel tools calculator auth
src/assets/styles/   _design.scss and partials
```

## Principles

1. **Feature-first.** `features/<area>` owns its pages and a `*.routes.ts`. The root `app.routes.ts` only wires areas together with `loadChildren` / `loadComponent`.
2. **Cross-cutting code lives in `core`.** Auth state, guards, interceptors, API access, cart, notifications, theming.
3. **Reusable UI lives in `shared`.** Icons, stars, product card, portal shell, dashboard tiles, tab shell, auth modal, toasts, skeletons.
4. **One design system.** Tokens and utility classes in `_design.scss`; components consume the CSS variables so light and dark themes work everywhere.
5. **The server is the source of truth for money.** The cart summary and totals come from `GET /cart/summary`; the UI formats them with the `inr` pipe and never recomputes prices.

## Roles and portals

```text
RoleService
  isAdmin / isSeller / isPortalUser / homePath ('/admin' | '/seller' | '/')

Guards
  authGuard     must be signed in (opens the sign-in dialog otherwise)
  adminGuard    ROLE_ADMIN
  sellerGuard   sellerStatus === 'APPROVED'
  shopperGuard  portal users are redirected to their portal (cart, checkout, orders)
```

- **Storefront header** (shoppers and guests): logo, wide search, theme toggle, orders, cart, bell, account menu, then a category strip.
- **Portal header** (admins and sellers): logo to the portal home, a label ("Admin console" or "Seller centre"), theme toggle, bell, account menu. No search, no cart, no link back to the storefront.
- **Portal layout:** `PortalShell` (sticky 232px sidebar + content, horizontal navigation on phones). Each portal starts on a `PortalDashboard` page fed by `/seller/stats` or `/admin/stats`, selected by route data (`kind`).

## Authentication flow

1. The sign-in dialog (`AuthModal`, driven by `AuthModalService`) posts to `/auth/login` or `/auth/register`.
2. When 2FA is on, the response asks for a code; the dialog shows the code step and calls `/auth/2fa/verify` (and `/auth/2fa/resend`).
3. `AuthService` stores the access token and user in `localStorage`; the refresh token is an httpOnly cookie handled by the browser.
4. `authInterceptor` adds the Bearer token and refreshes it through `/auth/refresh` when it expires.
5. `errorInterceptor` turns failures into friendly messages and logs out only for real session expiry (not for a wrong password).
6. After sign-in the user goes to `homePath()` (admin, seller, or back to the page they were on).

The dialog is a two-panel layout on desktop (benefits + form). Its login and register parts are `<form>` elements with `autocomplete` attributes (`username`, `current-password`, `new-password`), which lets browsers and password managers save and autofill credentials.

## State

Signals for local and shared state; no store library.

| State | Owner |
|---|---|
| Current user, token | `AuthService` |
| Roles and portal home | `RoleService` (derived from the user) |
| Cart items, summary, coupon | `CartService` |
| Toasts, notifications, theme | `ToastService`, `NotificationService`, `ThemeService` |

## Design system and layout

- **Tokens:** `--b4u-brand`, `--b4u-cta` (amber), `--b4u-deal`, `--b4u-success`, `--b4u-star`, surface and border colours, radii, shadows, `--b4u-page-max: 1320px`. Dark values live under `html[data-theme=dark]`.
- **Page width:** header, content and footer share the 1320px container; on very wide monitors (2560px) everything stays centred.
- **Responsive patterns:** CSS grid with `auto-fill`/`auto-fit` for product and card grids; two-column grids above 900-1000px for checkout, profile, product form, calculators and developer tools; single column below that; sticky summary panels on desktop; horizontal portal navigation on phones.
- **Accessibility:** visible focus, labelled controls, `role="img"` with a label on star ratings, reduced-motion respected by the carousel and reveal animations, axe audit clean in both themes.

## Feature notes

- **Home:** hero carousel (3 slides, auto-rotate, pauses on hover/focus), trust strip, category tiles, deals rail (`onSale=true`), seller banner (hidden for portal users), new arrivals, "under Rs.500" rail, links to the tools.
- **Product list:** filters mirror URL query parameters (`categoryId`, `search`, `minPrice`, `maxPrice`, `inStock`, `onSale`, `sort`, `page`); the backend does the filtering.
- **Product detail:** follows the route parameter so related products reload in place; reviews appear only for delivered purchases; related products are `ProductCard`s.
- **Cart / checkout:** grouped by seller with delivery progress; checkout shows the order summary and starts Razorpay.
- **Seller:** listings with status chips, two-column product form with variants and image dropzone, orders received, coupons, delivery settings.
- **Admin:** dashboard, seller and product review queues (two cards per row on wide screens), orders list with status chips and filters, delivery defaults, coupons.
- **Tools:** Money (`calc-page` shell), Work, Docs, Code and Travel use `TabShell`; shared partials in `assets/styles` set the container width and wide-screen grids.

## Testing and checks

- Unit tests with Vitest (`npx ng test --watch=false`).
- Production build must be error-free (`npm run build`).
- External scripts (not in the repo) drive Playwright: shopper flow, portal behaviour (no Back-to-Best4U link in portals, no seller-apply block for admins, no Roles section on the profile), axe audits and 390px overflow checks.

## Adding something new

1. New area: feature folder + routes file + `loadChildren` entry in `app.routes.ts`.
2. New shared widget: add it under `shared/components`, use design tokens only.
3. New API call: go through `ApiService`; add the type to `core/models`.
4. Anything that shows money: use the `inr` pipe and take the amount from the server.
