// Rules for combining this browser's data with the account's.  node --test firebase/tests/sync.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

// The website has no package.json, so load its module by content.
const source = readFileSync(new URL('../../docs/js/sync.js', import.meta.url), 'utf8');
const { merge, resolve, SYNC_KEYS } = await import(`data:text/javascript,${encodeURIComponent(source)}`);
const remote = (value, at = 2) => ({ value, at });

test('first sync sends what the browser has', () => {
  assert.deepEqual(resolve('saved', { remote: null, local: ['a'], dirty: true }), { value: ['a'], write: true, keep: false });
  assert.equal(resolve('saved', { remote: null, local: null, dirty: false }).write, false);
});
test('a change from another device replaces an unchanged copy, including removals', () => {
  assert.deepEqual(resolve('saved', { remote: remote(['a']), local: ['a', 'b'], seen: 1, dirty: false }), { value: ['a'], write: false, keep: true });
});
test('a local removal is sent when nothing else changed', () => {
  assert.deepEqual(resolve('saved', { remote: remote(['a', 'b']), local: ['a'], seen: 2, dirty: true }), { value: ['a'], write: true, keep: false });
});
test('when both sides changed, nothing added is lost', () => {
  assert.deepEqual(resolve('saved', { remote: remote(['a', 'b']), local: ['a', 'c'], seen: 1, dirty: true }).value, ['a', 'b', 'c']);
  assert.deepEqual(merge('apps', [{ id: 1, s: 'old' }, { id: 2 }], [{ id: 1, s: 'new' }]), [{ id: 1, s: 'new' }, { id: 2 }]);
  assert.deepEqual(merge('profile', { ielts: 6, work: 1 }, { ielts: 7 }), { ielts: 7, work: 1 });
});
test('the access rules allow exactly the synced keys', () => {
  const rules = readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8');
  const allowed = rules.match(/key in \[([^\]]+)\]/)[1].match(/\w+/g);
  assert.deepEqual(allowed.sort(), [...SYNC_KEYS].sort());
});
