// Run: node --test tools/*.test.mjs   (after: node tools/data_lock.mjs unlock)
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { test } from 'node:test';
import { decrypt, encrypt, FILES } from './data_lock.mjs';

test('a locked file opens only with its own key and name, and only if unchanged', () => {
  const [key, plain] = [randomBytes(32), Buffer.from('{"programs":["Zürich"]}')];
  const box = encrypt(plain, 'a.json', key);
  assert.deepEqual(decrypt(box, 'a.json', key), plain);
  assert.throws(() => decrypt(box, 'a.json', randomBytes(32)), /different key/);
  assert.throws(() => decrypt(box, 'b.json', key));
  box[20] ^= 1;
  assert.throws(() => decrypt(box, 'a.json', key));
});

test('the readable lists and the key are never committed', () => {
  const tracked = execFileSync('git', ['ls-files'], { cwd: new URL('..', import.meta.url), encoding: 'utf8' }).split('\n');
  const names = new Set([...FILES.map((f) => f.split('/').pop()), 'data-key.txt']);
  assert.deepEqual(tracked.filter((f) => names.has(f.split('/').pop())), []);
});
