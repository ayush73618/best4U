# Best4U

Best4U is a marketplace plus a toolbox in one web app. Shoppers browse and buy products, sellers run their own shop from a seller portal, admins run the platform from an admin console, and everyone (even guests) gets free calculators, document tools, developer tools, productivity tools and a trip planner.

The repository contains:

- `best4U-FrontEnd` - Angular 22 single-page application (zoneless, signals, standalone components).
- `best4u-backend` - Spring Boot 4.1 / Java 25 modular monolith with PostgreSQL, Flyway migrations, JWT + refresh-cookie authentication and emailed-code 2FA.

Further reading:

| Document | What it covers |
|---|---|
| [BEST4U_ARCHITECTURE.md](BEST4U_ARCHITECTURE.md) | HLD and LLD: modules, security, money handling, request flows, frontend design system |
| [BEST4U_USER_GUIDE.md](BEST4U_USER_GUIDE.md) | Walkthrough for guests, shoppers, sellers and admins, including test payments |
| [best4U-FrontEnd/README.md](best4U-FrontEnd/README.md) | Frontend setup, structure, routes, design system, testing |
| [best4U-FrontEnd/Architecture.md](best4U-FrontEnd/Architecture.md) | Frontend architecture in depth |
| [best4u-backend/tools/](best4u-backend/tools/) | Demo-data tooling (Pixabay product photos) |

## Architecture at a glance

```text
Angular frontend (localhost:4200)
          |
          | HTTP/JSON  http://localhost:8080/api   (httpOnly refresh cookie + Bearer JWT)
          v
Spring Boot backend (localhost:8080, context path /api)
          |                         \
          v                          v
PostgreSQL "best4u"            Razorpay (payments), SMTP (emails)
```

The backend is one deployable application, organised into modules (user, product, cart, order, payment, coupon, delivery, review, notification, stats, travel, work, docs...). See the architecture document for details.

## Features

**Storefront**
- Marketplace home: hero carousel, trust strip, category tiles, deals rail, new arrivals, "under Rs.500" rail.
- Product list with filters (category, price range, in stock, on sale), sorting and pagination; filters live in the URL.
- Product pages: gallery, variants, sale prices, ratings and reviews (only after a delivered order), related products, EMI hint.
- Cart with per-seller delivery, free-delivery progress, coupons and tax; checkout with an order summary and Razorpay payment; order history and tracking.
- Dark and light themes, responsive from 390px phones up to 2560px screens (content is centred in a 1320px column).

**Seller portal (`/seller`)** - separate from the shopper experience
- Dashboard (orders to ship, 30-day revenue, low stock, pending review), listings, product creation with variants and images, orders received (ship / deliver), coupons, delivery and tax settings.
- Email and in-app notification when an item is ordered.

**Admin console (`/admin`)**
- Dashboard, seller applications, product review queue, all orders (filter by status/text, ship, deliver, refund), delivery defaults, coupons.

**Accounts and security**
- Email + password with BCrypt, short-lived JWT (15 min) plus rotating httpOnly refresh cookie.
- Emailed one-time code (2FA) at registration and sign-in; password reset; email verification.
- Role separation: admins and sellers never see shopper chrome (cart, product search).
- Rate limiting on auth endpoints, request IDs in logs, security headers.
- The sign-in form uses standard `autocomplete` attributes, so browsers and password managers can save and fill your email and password.

**Tools (no account needed)**
- Money: EMI, SIP, PPF, SWP, RD, FD calculators (inputs left, results right on wide screens).
- Work: to-dos, notes, habits (synced to your account).
- Docs: PDF merge/split/compress, image tools.
- Code: JSON, JWT, Base64, UUID, hash, timestamp, regex, URL, case, colour tools.
- Travel: trips with itinerary, packing, budget and notes.

## Prerequisites

- Git
- Node.js compatible with Angular 22, and npm
- JDK 25 and Maven 3.9+ (`start-best4u-backend-jdk25.bat` checks this)
- PostgreSQL 14+ (16 recommended)

## Database setup

```sql
CREATE DATABASE best4u;
```

The schema is owned by **Flyway** (`best4u-backend/src/main/resources/db/migration`, currently V1 to V4). Hibernate only validates it (`ddl-auto=validate`). Migrations run automatically on startup.

## Configuration

Local development reads a **gitignored** file, `best4u-backend/src/main/resources/application-local.properties` (the default profile is `local`). It supplies the database URL/username/password, the JWT secret, admin e-mail/password, Razorpay test keys and the dev 2FA code. Never commit this file.

Production uses `SPRING_PROFILES_ACTIVE=prod` and environment variables:

| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | JWT signing secret (long and random) |
| `JWT_EXPIRATION_MS` | Access-token lifetime (default 900000 = 15 minutes) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | First admin, seeded if none exists |
| `CORS_ALLOWED_ORIGINS`, `FRONTEND_URL` | Allowed browser origins and links in emails |
| `COOKIE_SECURE` | `true` in production (HTTPS) |
| `UPLOAD_DIR` | Where product images are stored |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET` | Payments |
| `TWOFA_ENABLED` | `false` turns 2FA off |
| `MAIL_MODE`, `MAIL_FROM`, `SPRING_MAIL_*` | `log` prints emails to the console, `smtp` sends them |
| `FORWARD_HEADERS` | `native` only behind a trusted reverse proxy |
| `API_DOCS_ENABLED` | Swagger UI on/off (off by default) |

### Two-factor codes

- In local/dev/test profiles, `best4u.twofa.fixed-code` (set to `123456` in `application-local.properties`) skips the email and accepts that code. **The application refuses to start if a fixed code is set in any other profile.**
- In production the code is a random 6-digit number sent by email; this needs real SMTP settings (`MAIL_MODE=smtp`).

## Run locally

Easiest: run `start-best4u-backend-jdk25.bat` from the repository root; it opens a backend and a frontend terminal.

Manually, in two terminals:

```bash
# 1. backend (restart it after pulling changes - new endpoints need a new process)
cd best4u-backend
mvn spring-boot:run

# 2. frontend
cd best4U-FrontEnd
npm install
npm start          # http://localhost:4200
```

> **Dashboard says "We couldn't load the numbers"?** The backend that is running was started before the dashboard endpoints (`/api/seller/stats`, `/api/admin/stats`) existed. Stop it and start it again.

## Useful commands

Frontend (`best4U-FrontEnd`):

```bash
npm start                  # dev server
npm run build              # production build -> dist/best4u-frontend
npx ng test --watch=false  # unit tests (Vitest)
```

Backend (`best4u-backend`):

```bash
mvn spring-boot:run        # start the API
mvn test                   # unit and integration tests (33 tests)
mvn clean package          # build the executable jar
```

## Demo data

On an empty database the backend seeds one admin and 16 approved products (`CatalogDataSeeder`, `AdminBootstrapSeeder`). Product photos come from the Pixabay API through `best4u-backend/tools/seed-demo-products.mjs` (needs a free key in the gitignored `tools/.pixabay-key`; the script backs up the database first). Photos are stock images, so real sellers should upload their own.

## Project structure

```text
best4U/
├── README.md
├── BEST4U_ARCHITECTURE.md
├── BEST4U_USER_GUIDE.md
├── start-best4u-backend-jdk25.bat
├── best4U-FrontEnd/
│   └── src/app/
│       ├── core/        auth, guards, interceptors, models, services
│       ├── features/    home, shop, seller, admin, sell, profile, money, work, docs, code, travel, tools
│       ├── layout/      header, footer, category bar
│       └── shared/      icon, stars, product-card, portal-shell, portal-dashboard, tab-shell, pipes ...
└── best4u-backend/
    ├── tools/           demo-data scripts
    └── src/main/java/com/best4u/backend/
        ├── user/ product/ category/ cart/ order/ payment/ coupon/ delivery/ pricing/
        ├── review/ notification/ stats/ admin/ mail/ storage/
        ├── work/ travel/ docs/
        └── common/ security/ config/
```

## Before you commit or open a pull request

```bash
cd best4U-FrontEnd && npm run build && npx ng test --watch=false
cd ../best4u-backend && mvn test
```

Also check:
- `git status` shows no secrets (`application-local.properties`, `.env`, `tools/.pixabay-key`), `node_modules`, `dist`, `target`, `uploads` or database dumps.
- Database changes come with a new Flyway migration (never edit an applied one).
- Role checks and ownership checks are preserved on every protected endpoint.

## Releasing

Tag reviewed commits with semantic versions (`v1.0.0`) and publish a GitHub release with notes on features, setup changes and migrations. For deployment: build the backend jar, host the frontend `dist/best4u-frontend/browser` output on static hosting, and set production secrets, CORS origins, cookie settings and SMTP through the hosting environment.

## Known limitations

- Product images are stored on local disk (lost on redeploy) - swap `LocalImageStorageService` for S3 or Cloudinary.
- 2FA email, password-reset email and seller order alerts need real SMTP in production.
- Razorpay runs with **test** keys until live keys are configured.
- `AbandonedOrderCleanupJob` is not safe across several backend instances (add ShedLock).
- Search covers products only.
- Admin pages are card/row lists rather than full data tables.

## License

No license has been selected yet. Add a `LICENSE` file before distributing the project or accepting external contributions.
