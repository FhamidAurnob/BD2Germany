// Copies the app's data files into the website so installed apps can download them
// (docs/app-data/), and writes docs/app-data/manifest.json with each file's SHA-256.
// Netlify runs this on every deploy (see netlify.toml), so you never run it by hand:
// edit a file, push to main, and the app picks it up (README, "Data updates").
//
// Run locally to test:  node tools/build_app_data.mjs
import { createHash } from 'node:crypto';
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const assets = join(root, 'app', 'src', 'main', 'assets');
const out = join(root, 'docs', 'app-data');

// Files the app knows how to update, with a key each must contain.
const FILES = {
  'programs.json': 'programs',
  'program-details.json': 'details',
  'universities.json': 'universities',
  'phrases.json': 'categories',
  'map.json': 'places',
  'guides.json': 'guides',
  'costs.json': 'items',
  'official-facts.json': 'facts',
};
// Read from docs/data/: the locked lists (tools/data_lock.mjs), and official-facts.json, whose copy in
// assets/ is only what a new APK starts with.
const FROM_WEBSITE = new Set(['programs.json', 'program-details.json', 'universities.json', 'map.json', 'official-facts.json']);

// Apps older than this versionCode stop receiving data updates. Raise it if you
// change a file's layout in a way older app versions can't read.
const MIN_APP_VERSION_CODE = 4;

rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });

const files = {};
for (const [name, key] of Object.entries(FILES)) {
  const bytes = readFileSync(join(FROM_WEBSITE.has(name) ? join(root, 'docs', 'data') : assets, name));
  let data;
  try {
    data = JSON.parse(bytes.toString('utf8'));
  } catch (e) {
    // Fail the deploy rather than send students a broken file.
    throw new Error(`${name} is not valid JSON: ${e.message}`);
  }
  if (!Array.isArray(data[key]) || data[key].length === 0) throw new Error(`${name} has no "${key}" list`);
  writeFileSync(join(out, name), bytes);
  files[name] = { sha256: createHash('sha256').update(bytes).digest('hex'), size: bytes.length };
  console.log(`app-data: ${name} (${data[key].length} ${key}, ${bytes.length} bytes)`);
}

// The website's cost calculator reads the same file as the app, so prices are edited in one place.
writeFileSync(join(root, 'docs', 'data', 'costs.json'), readFileSync(join(assets, 'costs.json')));

const manifest = { format: 1, generated: new Date().toISOString(), minAppVersionCode: MIN_APP_VERSION_CODE, files };
writeFileSync(join(out, 'manifest.json'), JSON.stringify(manifest, null, 1));
console.log('app-data: manifest.json written');
