// Admin edits.  node --test firebase/tests/edits.test.mjs
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

const read = (path) => readFileSync(new URL(`../../docs/${path}`, import.meta.url), 'utf8');
const { applyEdits, BLANK_PROGRAM, problems } = await import(`data:text/javascript,${encodeURIComponent(read('js/edits.js'))}`);
const { programs } = JSON.parse(read('data/programs.json'));
const { details } = JSON.parse(read('data/program-details.json'));

test('every programme and checked entry on the site today passes the checks', () => {
  for (const p of programs) assert.deepEqual(problems({ id: p.id, data: p, details: null }), [], p.id);
  for (const d of details) assert.deepEqual(problems({ id: d.id, data: null, details: d }), [], d.id);
});
test('edits replace, add and hide', () => {
  const [a, b] = programs;
  const added = { ...BLANK_PROGRAM, id: 'new-one', name: 'New', university: 'U', city: 'C', field: 'F', website: 'https://uni.de' };
  const out = applyEdits(programs, details, [
    { id: a.id, data: { ...a, name: 'Renamed' }, details: null }, { id: b.id, data: null, details: null, hidden: true }, { id: added.id, data: added, details: null }]);
  assert.equal(out.programs.length, programs.length);
  assert.equal(out.programs[0].name, 'Renamed');
  assert.ok(!out.programs.some((p) => p.id === b.id) && !out.details.some((d) => d.id === b.id));
  assert.ok(out.programs.some((p) => p.id === 'new-one'));
  assert.equal(programs[0].name, a.name);
});
test('the blank programme has every field the app reads', () => {
  assert.deepEqual(Object.keys(BLANK_PROGRAM).sort(), Object.keys(programs[0]).sort());
});
test('bad edits are refused', () => {
  const p = programs[0], d = details[0];
  const bad = [{ data: { ...p, website: 'uni.de' } }, { data: { ...p, intakes: [] } }, { data: { ...p, ects: 1.5 } }, { details: { ...d, source: '' } },
    { details: { ...d, deadlines: [{ semester: 'Winter', closes: '02-31' }] } }, { details: { ...d, ieltsMin: 65 } }];
  for (const e of bad) assert.ok(problems({ id: (e.data || e.details).id, data: null, details: null, ...e }).length, JSON.stringify(e).slice(-90));
  assert.throws(() => applyEdits(programs, details, [{ id: p.id, data: { ...p, name: '' }, details: null }]));
});
