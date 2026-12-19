# Backend tools

## seed-demo-products.mjs (development only)

Gives each seeded product five real photos from the [Pixabay](https://pixabay.com/api/docs/) API, puts the catalogue under the demo seller (user id 3, approved as a seller) and writes proper product descriptions.

```bash
# put your free Pixabay key alone on a line in tools/.pixabay-key (gitignored) or set PIXABAY_API_KEY
node tools/seed-demo-products.mjs            # downloads photos and updates the database
node tools/seed-demo-products.mjs --no-db    # photos only
```

Notes:
- Safe to re-run: photos already downloaded are reused. Files go to `uploads/products/`, with attributions in `uploads/products/CREDITS.json`.
- A `pg_dump` backup is taken first (into `D:\best4U-backups`). The database password is read from the gitignored `application-local.properties`.
- It needs PostgreSQL 16 client tools at `C:/Program Files/PostgreSQL/16/bin` (edit the `PG` constant otherwise).
- **Never run it against production data.** The photos are stock images; real sellers upload their own.
- Never commit the key file.
