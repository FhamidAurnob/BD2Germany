// Checks the finder and deadline rules of the website against the real data. Run: node --test tools/*.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';
import * as F from '../docs/js/facts.js';
import * as L from '../docs/js/finder-logic.js';

const read = (f) => readFileSync(new URL(`../${f}`, import.meta.url), 'utf8');
const { programs } = JSON.parse(read('docs/data/programs.json'));
F.setDetails(JSON.parse(read('docs/data/program-details.json')));
const today = '2026-12-26';
const dates = (d) => { const n = F.nextDates(d, today); return [n.opens, n.closes, n.startYear, n.confirmed]; };

test('deadlines belong to the right intake', () => {
  assert.deepEqual(dates({ semester: 'Winter', opens: null, closes: '05-01', year: 2027 }), [null, '2027-05-01', 2027, true]);
  assert.deepEqual(dates({ semester: 'Summer', opens: null, closes: '11-01', year: 2027 }), [null, '2027-11-01', 2028, false]);
  assert.deepEqual(dates({ semester: 'Winter', opens: '10-01', closes: '11-15', year: null }), ['2027-10-01', '2027-11-15', 2028, false]);
  assert.deepEqual(dates({ semester: 'Summer', opens: '11-01', closes: '01-15', year: 2027 }), ['2026-11-01', '2027-01-15', 2027, true]);
  assert.deepEqual(F.upcomingIntakes(today).map((x) => x.semester + x.year), ['Summer2027', 'Winter2027', 'Summer2028']);
});

test('reads dates students type', () => {
  for (const [text, date] of [['15 Jan', '2027-01-15'], ['July 5, 2027', '2027-07-05'], ['15.03.2027', '2027-03-15'], ['31 Feb', null], ['Rolling (check website)', null]]) assert.equal(F.parseDate(text, today), date);
});

test('placeholder values are unknown, never "no tuition"', () => {
  const listings = programs.map(F.factsFor).filter((f) => f.status === 'listing');
  assert.ok(listings.every((f) => f.tuitionPerSemester === null && f.applyVia === null));
});

test('the finder keeps programmes without details in the list, after the checked ones', () => {
  const student = { germanGrade: 2.2, test: 'ielts', score: 6.5, totalCredits: 160, credits: { math: 20, cs: 60 } };
  const all = L.findPrograms(programs, F.factsFor, student, { degree: 'Master', maxTuition: null });
  const order = all.map((r) => ['verified', 'daad', 'estimate', 'listing'].indexOf(r.f.status));
  assert.deepEqual(order, [...order].sort());
  assert.equal(all.filter((r) => /daad\.de/.test(r.p.website)).length, programs.filter((p) => p.degree === 'Master' && /daad\.de/.test(p.website) && !F.factsFor(p).discontinued).length);
});

test('among equal matches the finder shows programmes with more known facts first', () => {
  const student = { germanGrade: null, test: 'ielts', score: null, totalCredits: 160, credits: {} };
  const all = L.findPrograms(programs, F.factsFor, student, { degree: 'Master', maxTuition: null });
  const key = (r) => `${r.f.status}|${r.verdict}|${r.gaps}|${r.ok}`;
  for (let i = 1; i < all.length; i++) if (key(all[i]) === key(all[i - 1])) assert.ok(F.knownPoints(all[i - 1].f) >= F.knownPoints(all[i].f), all[i].p.id);
  assert.equal(F.knownPoints({ deadlines: [], tuitionPerSemester: 0 }), 1);
});

test('website and app hold the same facts, each with a source and a date', () => {
  const text = read('docs/data/program-details.json');
  assert.equal(text, read('app/src/main/assets/program-details.json'));
  const ids = new Set(programs.map((p) => p.id));
  for (const d of JSON.parse(text).details) assert.ok(ids.has(d.id) && /^https?:/.test(d.source) && /^\d{4}-\d\d-\d\d$/.test(d.lastChecked), d.id);
});
