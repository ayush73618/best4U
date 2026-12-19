#!/usr/bin/env node
// Dev-only: gives every product 5 real photos from Pixabay, puts the catalogue under
// seller 3 (approving them as a seller) and writes proper descriptions.
//
//   PIXABAY_API_KEY=...   (or put the key alone on a line in tools/.pixabay-key, which is gitignored)
//   node tools/seed-demo-products.mjs [--no-db]
//
// Safe to re-run: photos already downloaded for a product are reused. A pg_dump is taken
// into D:\best4U-backups first. Never run this against production data.
import { execFileSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { randomUUID } from 'node:crypto';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const backend = path.resolve(here, '..');
const uploads = path.join(backend, 'uploads', 'products');
const creditsFile = path.join(uploads, 'CREDITS.json');
const PHOTOS_PER_PRODUCT = 5;
const SELLER_ID = 3;
const PG = 'C:/Program Files/PostgreSQL/16/bin';
const noDb = process.argv.includes('--no-db');

const key = process.env.PIXABAY_API_KEY
  || (existsSync(path.join(here, '.pixabay-key')) ? readFileSync(path.join(here, '.pixabay-key'), 'utf8').trim() : '');
if (!key) {
  console.error('No Pixabay key. Set PIXABAY_API_KEY or put the key in tools/.pixabay-key (free at pixabay.com/api/docs).');
  process.exit(1);
}

const props = readFileSync(path.join(backend, 'src/main/resources/application-local.properties'), 'utf8');
const prop = (name) => (props.match(new RegExp(`^${name}=(.*)$`, 'm')) || [])[1]?.trim();
const dbName = prop('spring.datasource.url').split('/').pop();
const dbUser = prop('spring.datasource.username');
const env = { ...process.env, PGPASSWORD: prop('spring.datasource.password') };
const psql = (sql, extra = []) => execFileSync(`${PG}/psql.exe`, ['-h', 'localhost', '-U', dbUser, '-X', '-q', '-v', 'ON_ERROR_STOP=1', ...extra, dbName],
  { env, input: sql, encoding: 'utf8' });
const q = (s) => `'${String(s).replace(/'/g, "''")}'`;

// What to search for, and what the product page should say. Keyed by product name.
const CATALOGUE = {
  'Wireless Earbuds': ['wireless earbuds', 'True wireless earbuds with Bluetooth 5.3, up to 30 hours of battery with the charging case, and a snug fit that stays put on a run. Built-in microphones keep calls clear.'],
  'Smart Watch': ['smartwatch wrist fitness tracker', 'A bright touchscreen smart watch that tracks steps, heart rate and sleep, and shows your phone notifications on your wrist. Water resistant, with a battery that lasts several days.'],
  'Bluetooth Speaker': ['bluetooth speaker', 'A compact portable speaker with deep bass and clear vocals. Splash-proof and built for the outdoors, with 12 hours of playtime on a single charge.'],
  'Power Bank 20000mAh': ['portable charger usb powerbank', 'A 20000mAh power bank that charges a phone about four times over. Two USB outputs and fast charging mean your devices are ready when you are.'],
  'Cotton Bedsheet Set': ['bedsheet bedroom cotton', 'A soft, breathable 100% cotton bedsheet set with fitted sheet and pillow covers. It gets softer with every wash and keeps its colour.'],
  'Non-stick Cookware Set': ['frying pan nonstick cookware', 'A durable non-stick cookware set for everyday cooking. Food slides off, cleaning is quick, and the cool-touch handles stay comfortable on the hob.'],
  'LED Table Lamp': ['desk lamp table lamp', 'A slim LED table lamp with adjustable brightness and a flexible arm. Easy on the eyes for late study sessions and a tidy addition to any desk.'],
  'Storage Organizer Box': ['storage box container organizer', 'A sturdy storage box that keeps wardrobes, shelves and cupboards tidy. Stackable, with a lid that keeps dust out.'],
  "Men's Cotton T-Shirt": ['mens cotton t-shirt', 'A comfortable everyday t-shirt in breathable cotton. A regular fit that holds its shape and colour through repeated washes.'],
  "Women's Kurti": ['women kurti indian ethnic wear', 'A elegant kurti with a graceful fall, made from light fabric that is comfortable through a long day. Easy to dress up or wear casually.'],
  'Denim Jeans': ['blue jeans pants folded', 'Classic denim jeans with a comfortable stretch and a flattering straight fit. Strong stitching and fabric that gets better with wear.'],
  'Running Shoes': ['running shoes', 'Lightweight running shoes with a cushioned sole and a breathable mesh upper. Good grip and support for everything from jogs to long runs.'],
  'Basmati Rice 5kg': ['basmati rice', 'Aged long-grain basmati rice that cooks up fluffy and fragrant, with each grain separate. A 5kg pack for the family kitchen.'],
  'Organic Honey 500g': ['honey jar', 'Pure, unprocessed honey with a rich natural sweetness. Lovely in tea, on toast, or straight off the spoon. 500g glass jar.'],
  'Assorted Dry Fruits 1kg': ['almonds cashews raisins dried fruit', 'A generous 1kg mix of almonds, cashews, raisins and more. Crunchy, fresh and ideal for snacking or festive gifting.'],
  'Cold Pressed Coconut Oil 1L': ['coconut oil', 'Cold-pressed coconut oil that keeps its natural aroma and nutrients. Good for cooking, and for skin and hair care. 1 litre bottle.'],
};

const sniff = (b) => (b[0] === 0xff && b[1] === 0xd8 && b[2] === 0xff) ? '.jpg'
  : (b[0] === 0x89 && b[1] === 0x50 && b[2] === 0x4e && b[3] === 0x47) ? '.png'
  : (b.toString('ascii', 0, 4) === 'RIFF' && b.toString('ascii', 8, 12) === 'WEBP') ? '.webp' : null;

mkdirSync(uploads, { recursive: true });
const credits = existsSync(creditsFile) ? JSON.parse(readFileSync(creditsFile, 'utf8')) : {};
const usedPhotoIds = new Set(Object.values(credits).flat().map((c) => c.pexelsId));

// 1. Backup
if (!noDb) {
  const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
  const dir = `D:/best4U-backups/${stamp}-before-demo-seed`;
  mkdirSync(dir, { recursive: true });
  execFileSync(`${PG}/pg_dump.exe`, ['-h', 'localhost', '-U', dbUser, '-Fc', '-f', `${dir}/best4u.dump`, dbName], { env });
  console.log(`backup: ${dir}/best4u.dump`);
}

// 2. Products
const rows = psql('select id, name from product order by id', ['-tA', '-F', '|']).trim().split(/\r?\n/).filter(Boolean)
  .map((l) => { const [id, ...n] = l.split('|'); return { id: Number(id), name: n.join('|') }; });
const unknown = rows.filter((r) => !CATALOGUE[r.name]);
if (unknown.length) console.warn('skipping products with no catalogue entry:', unknown.map((u) => u.name).join(', '));

// 3. Photos
for (const p of rows.filter((r) => CATALOGUE[r.name])) {
  if ((credits[p.id] || []).length >= PHOTOS_PER_PRODUCT) { console.log(`${p.name}: already has ${PHOTOS_PER_PRODUCT} photos`); continue; }
  const [query] = CATALOGUE[p.name];
  const res = await fetch(`https://pixabay.com/api/?key=${encodeURIComponent(key)}&q=${encodeURIComponent(query)}&image_type=photo&per_page=30&safesearch=true&order=popular`);
  if (!res.ok) { console.error(`Pixabay search failed (${res.status}) for "${query}"`); process.exit(1); }
  const found = (await res.json()).hits.filter((ph) => !usedPhotoIds.has(ph.id));
  const mine = credits[p.id] = [];
  for (const ph of found) {
    if (mine.length >= PHOTOS_PER_PRODUCT) break;
    const img = await fetch(ph.largeImageURL);
    if (!img.ok) continue;
    const bytes = Buffer.from(await img.arrayBuffer());
    const ext = sniff(bytes);
    if (!ext) continue;
    const file = `${randomUUID()}${ext}`;
    writeFileSync(path.join(uploads, file), bytes);
    mine.push({ file, pexelsId: ph.id, photographer: ph.user, url: ph.pageURL });
    usedPhotoIds.add(ph.id);
  }
  writeFileSync(creditsFile, JSON.stringify(credits, null, 1));
  console.log(`${p.name}: ${mine.length} photos  (search: ${query})`);
  if (mine.length < PHOTOS_PER_PRODUCT) console.warn(`  only found ${mine.length}; refine the query for "${p.name}"`);
}

if (noDb) { console.log('--no-db: files downloaded, database untouched'); process.exit(0); }

// 4. Database, one transaction
const lines = ['begin;',
  `insert into user_roles (user_id, roles) select ${SELLER_ID}, 'SELLER' where not exists (select 1 from user_roles where user_id = ${SELLER_ID} and roles = 'SELLER');`,
  `update app_user set seller_status = 'APPROVED' where id = ${SELLER_ID};`,
  `insert into seller_profile (created_at, updated_at, user_id, shop_name, business_type, primary_category, business_phone, business_address, gst_number, bank_account_name, bank_account_number, bank_ifsc_code, upi_id, why_do_you_want_to_sell)
     select now(), now(), ${SELLER_ID}, 'Best4U Store', 'Individual', 'General', '0000000000', 'Demo address', 'DEMO', 'Demo', '0000000000', 'DEMO0000000', 'demo@upi', 'Demo catalogue'
     where not exists (select 1 from seller_profile where user_id = ${SELLER_ID});`];
for (const p of rows.filter((r) => (credits[r.id] || []).length)) {
  lines.push(`update product set seller_id = ${SELLER_ID}, description = ${q(CATALOGUE[p.name][1])} where id = ${p.id};`,
    `delete from product_images where product_id = ${p.id};`,
    ...credits[p.id].map((c) => `insert into product_images (product_id, image_url) values (${p.id}, ${q('/api/uploads/products/' + c.file)});`));
}
lines.push('commit;');
psql(lines.join('\n'));
console.log(psql('select p.id, p.name, p.seller_id, count(i.*) as photos from product p left join product_images i on i.product_id = p.id group by p.id order by p.id', ['-P', 'pager=off']));
