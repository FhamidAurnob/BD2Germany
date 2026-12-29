// Keeps the programme and university lists unreadable on GitHub. Only the encrypted copies in
// data/locked/ are committed; the readable files are in .gitignore and exist only where someone
// (or the Netlify and GitHub builds) has the key. See README, "Locked lists".
//
//   node tools/data_lock.mjs unlock   data/locked/*.enc -> readable files, to edit or to build
//   node tools/data_lock.mjs lock     your edited files -> data/locked/*.enc, then commit those
//   node tools/data_lock.mjs status   which files differ from their locked copy
//   node tools/data_lock.mjs key      make a new key
//
// The key is the environment variable DATA_KEY or the file data-key.txt in the project folder.
// Format of an .enc file: 12 bytes nonce, AES-256-GCM of the gzipped file, 16 bytes tag; the file
// name is authenticated too. app/build.gradle.kts reads the same format: change both together.
// Build logs are public: never print what is inside the files.
import { createCipheriv, createDecipheriv, createHash, randomBytes } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { basename, dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { gunzipSync, gzipSync } from 'node:zlib';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const locked = join(root, 'data', 'locked');
const stateFile = join(locked, '.state.json'); // hashes of the last unlocked files, to notice edits

export const FILES = [
  'docs/data/programs.json',
  'docs/data/program-details.json',
  'docs/data/universities.json',
  'docs/data/map.json',
  'tools/map_cities.json',
  'tools/programs_template.xlsx',
];

export class LockError extends Error {}

export function readKey() {
  const file = join(root, 'data-key.txt');
  const text = (process.env.DATA_KEY || (existsSync(file) ? readFileSync(file, 'utf8') : '')).trim();
  if (!text) throw new LockError('The key for the locked lists is missing. Set DATA_KEY or save the key as data-key.txt in the project folder (README, "Locked lists").');
  const key = Buffer.from(text, 'base64');
  if (key.length !== 32) throw new LockError('DATA_KEY is not complete: copy the whole key, 44 characters ending in "=".');
  return key;
}

export function encrypt(plain, name, key) {
  const nonce = randomBytes(12);
  const c = createCipheriv('aes-256-gcm', key, nonce).setAAD(Buffer.from(name));
  return Buffer.concat([nonce, c.update(gzipSync(plain, { level: 9 })), c.final(), c.getAuthTag()]);
}

export function decrypt(bytes, name, key) {
  try {
    const d = createDecipheriv('aes-256-gcm', key, bytes.subarray(0, 12), { authTagLength: 16 }).setAAD(Buffer.from(name)).setAuthTag(bytes.subarray(-16));
    return gunzipSync(Buffer.concat([d.update(bytes.subarray(12, -16)), d.final()]));
  } catch {
    throw new LockError(`${name}.enc could not be opened: DATA_KEY is a different key, or the file is damaged.`);
  }
}

/** The locked copy of one file, by its name without folder. */
export const readLocked = (name, key = readKey()) => decrypt(readFileSync(join(locked, `${name}.enc`)), name, key);

const sha = (b) => createHash('sha256').update(b).digest('hex');

function main([command, ...flags]) {
  if (command === 'key') { console.log(randomBytes(32).toString('base64')); return; }
  if (!['unlock', 'lock', 'status'].includes(command)) throw new LockError('Use: node tools/data_lock.mjs unlock | lock | status | key');
  const key = readKey();
  const state = existsSync(stateFile) ? JSON.parse(readFileSync(stateFile, 'utf8')) : {};
  const force = flags.includes('--force') || !!process.env.NETLIFY;
  const edited = [];
  const work = FILES.map((path) => {
    const name = basename(path);
    const file = join(root, path);
    return { path, name, file, now: existsSync(file) ? readFileSync(file) : null, old: existsSync(join(locked, `${name}.enc`)) ? readLocked(name, key) : null };
  });

  for (const f of work) {
    const same = f.now && f.old && f.now.equals(f.old);
    if (command === 'status') { console.log(`${f.path}: ${!f.now ? 'not unlocked' : same ? 'same as the locked copy' : 'different'}`); continue; }
    if (command === 'unlock') {
      if (!f.old) throw new LockError(`data/locked/${f.name}.enc is missing`);
      if (f.now && !same && !force && state[f.name] !== sha(f.now)) { edited.push(f.path); continue; }
      if (!same) writeFileSync(f.file, f.old);
      state[f.name] = sha(f.old);
      continue;
    }
    if (!f.now || same) continue;
    if (f.name.endsWith('.json')) try { JSON.parse(f.now); } catch { throw new LockError(`${f.path} is not valid JSON; nothing more was locked`); }
    // Unedited since the last unlock, but the locked copy is newer (git pull): locking would undo that.
    if (f.old && state[f.name] === sha(f.now)) throw new LockError(`${f.path} is older than its locked copy. Run "unlock" first.`);
    mkdirSync(locked, { recursive: true });
    writeFileSync(join(locked, `${f.name}.enc`), encrypt(f.now, f.name, key));
    state[f.name] = sha(f.now);
    console.log(`locked ${f.path}`);
  }
  if (command !== 'status') writeFileSync(stateFile, JSON.stringify(state, null, 1));
  if (command === 'unlock') console.log(`${FILES.length - edited.length} of ${FILES.length} files unlocked`);
  if (edited.length) throw new LockError(`Kept your edits in ${edited.join(', ')}. Run "lock" to save them, or "unlock --force" to throw them away.`);
}

if (process.argv[1] && existsSync(process.argv[1]) && fileURLToPath(import.meta.url) === process.argv[1]) {
  try { main(process.argv.slice(2)); } catch (e) { console.error(e instanceof LockError ? e.message : e); process.exitCode = 1; }
}
