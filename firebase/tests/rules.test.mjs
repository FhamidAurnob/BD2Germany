// Checks firestore.rules in the local emulator (needs Java):  cd firebase && npm install && npm test
import { readFileSync } from 'node:fs';
import { after, before, test } from 'node:test';
import { assertFails as no, assertSucceeds as yes, initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { collection, collectionGroup, deleteDoc, doc, getDoc, getDocs, query, serverTimestamp, setDoc, updateDoc, where } from 'firebase/firestore';

let env, guest, alice, bob, boss;
const edit = (extra = {}) => ({
  data: { id: 'p1', name: 'One' }, details: { id: 'p1', source: 'https://uni.de/one', lastChecked: '2026-12-26' }, hidden: false,
  updatedAt: serverTimestamp(), updatedBy: 'boss', ...extra,
});
const mine = (extra = {}) => ({ json: '["p1"]', updatedAt: serverTimestamp(), ...extra });
const report = (extra = {}) => ({ uid: 'alice', programId: 'p1', message: 'Deadline is wrong', sourceUrl: null, status: 'open', createdAt: serverTimestamp(), ...extra });

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-bd2germany',
    firestore: { rules: readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8') },
  });
  await env.clearFirestore();
  await env.withSecurityRulesDisabled((c) => setDoc(doc(c.firestore(), 'admins/boss'), { note: 'test' }));
  guest = env.unauthenticatedContext().firestore();
  [alice, bob, boss] = ['alice', 'bob', 'boss'].map((u) => env.authenticatedContext(u).firestore());
});
after(() => env.cleanup());

test('admins manage edits, nobody else reaches them', async () => {
  await yes(setDoc(doc(boss, 'programs/p1'), edit()));
  await yes(setDoc(doc(boss, 'programs/p1'), edit({ data: null, details: null, hidden: true })));
  await yes(getDocs(collection(boss, 'programs')));
  for (const db of [guest, alice]) {
    await no(getDoc(doc(db, 'programs/p1')));
    await no(setDoc(doc(db, 'programs/p1'), edit({ updatedBy: 'alice' })));
    await no(deleteDoc(doc(db, 'programs/p1')));
  }
});

test('checked facts need an official link and a date, and edits name their author', async () => {
  const ref = doc(boss, 'programs/p1');
  await no(setDoc(ref, edit({ details: { id: 'p1', lastChecked: '2026-12-26' } })));
  await no(setDoc(ref, edit({ details: { id: 'p1', source: 'https://uni.de', lastChecked: null } })));
  await no(setDoc(ref, edit({ data: { id: 'other', name: 'One' } })));
  await no(setDoc(ref, edit({ updatedBy: 'alice' })));
});

test('published edits can be read by anyone and written by admins only', async () => {
  const live = { json: '[]', updatedAt: serverTimestamp() };
  await yes(setDoc(doc(boss, 'published/programs'), live));
  await yes(getDoc(doc(guest, 'published/programs')));
  await no(setDoc(doc(alice, 'published/programs'), live));
  await no(setDoc(doc(guest, 'published/programs'), live));
});

test('only admins see or set the build address', async () => {
  const hook = { hook: 'https://api.netlify.com/build_hooks/abc123' };
  await yes(setDoc(doc(boss, 'settings/deploy'), hook));
  await no(setDoc(doc(boss, 'settings/deploy'), { hook: 'https://evil.example/build_hooks/abc' }));
  for (const db of [guest, alice]) { await no(getDoc(doc(db, 'settings/deploy'))); await no(setDoc(doc(db, 'settings/deploy'), hook)); }
});

test('history can be added but not changed', async () => {
  const entry = doc(boss, 'programs/p1/history/h1');
  await yes(setDoc(entry, { old: {}, changedBy: 'boss', changedAt: serverTimestamp() }));
  await no(updateDoc(entry, { old: { a: 1 } }));
  await no(deleteDoc(entry));
  await no(getDoc(doc(alice, 'programs/p1/history/h1')));
});

test('students reach only their own data, and admins do not see it', async () => {
  await yes(setDoc(doc(alice, 'users/alice/data/saved'), mine()));
  await yes(getDocs(collection(alice, 'users/alice/data')));
  await yes(setDoc(doc(alice, 'users/alice/settings/reminders'), { email: true, daysBefore: [30, 7] }));
  for (const db of [guest, bob, boss]) {
    await no(getDoc(doc(db, 'users/alice/data/saved')));
    await no(setDoc(doc(db, 'users/alice/data/saved'), mine()));
    await no(deleteDoc(doc(db, 'users/alice/data/saved')));
    await no(getDoc(doc(db, 'users/alice/settings/reminders')));
    await no(getDocs(collectionGroup(db, 'data')));
  }
  await no(setDoc(doc(alice, 'users/alice/data/other'), mine()));
  await no(setDoc(doc(alice, 'users/alice/data/apps'), mine({ json: 'x'.repeat(200001) })));
  await no(setDoc(doc(alice, 'users/alice/data/apps'), mine({ extra: 1 })));
  await yes(deleteDoc(doc(alice, 'users/alice/data/saved')));
});

test('nobody can make themselves an admin', async () => {
  await no(setDoc(doc(alice, 'admins/alice'), {}));
  await no(setDoc(doc(boss, 'admins/alice'), {}));
  await no(getDocs(collection(alice, 'admins')));
  await yes(getDoc(doc(alice, 'admins/alice')));
});

test('corrections: students send and see their own, admins decide', async () => {
  await yes(setDoc(doc(alice, 'corrections/c1'), report()));
  await no(setDoc(doc(alice, 'corrections/c2'), report({ uid: 'bob' })));
  await no(setDoc(doc(alice, 'corrections/c2'), report({ status: 'accepted' })));
  await no(setDoc(doc(guest, 'corrections/c2'), report()));
  await yes(getDocs(query(collection(alice, 'corrections'), where('uid', '==', 'alice'))));
  await no(getDocs(collection(alice, 'corrections')));
  await no(getDoc(doc(bob, 'corrections/c1')));
  await no(updateDoc(doc(alice, 'corrections/c1'), { status: 'accepted' }));
  await yes(getDocs(collection(boss, 'corrections')));
  await no(updateDoc(doc(boss, 'corrections/c1'), { message: 'changed text' }));
  await yes(updateDoc(doc(boss, 'corrections/c1'), { status: 'accepted' }));
  await yes(deleteDoc(doc(alice, 'corrections/c1')));
});
