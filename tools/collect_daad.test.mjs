// Run: node --test tools/*.test.mjs
import assert from 'node:assert/strict';
import { test } from 'node:test';
import { readDeadlines, readPage } from './collect_daad.mjs';

const both = ['Winter', 'Summer'];
const brief = (text, intakes = both) => readDeadlines(text, intakes, 'direct').map((d) => [d.semester, d.opens, d.closes, d.year]);

test('reads clear deadlines', () => {
  assert.deepEqual(brief('Winter semester: 15 July\nSummer semester: 15 January'), [['Winter', null, '07-15', null], ['Summer', null, '01-15', null]]);
  assert.deepEqual(brief('Winter semester: 1 December 2026 – 31 March 2027'), [['Winter', '12-01', '03-31', 2027]]);
  assert.deepEqual(brief('Winter semester: 15 November 2026', ['Winter']), [['Winter', null, '11-15', 2027]]);
  assert.deepEqual(brief('31 May of each year', ['Winter']), [['Winter', null, '05-31', null]]);
});

test('takes the date for non-EU applicants', () => {
  assert.deepEqual(brief('Winter semester:\nNon-EU applicants: 1 March\nEU applicants: 15 July', ['Winter']), [['Winter', null, '03-01', null]]);
});

test('leaves unclear deadlines out', () => {
  assert.deepEqual(brief('15 July'), []); // two intakes, none named
  assert.deepEqual(brief('EU applicants: 15 July', ['Winter']), []);
  assert.deepEqual(brief('Applications open from 1 May', ['Winter']), []);
  assert.deepEqual(brief('First round: 31 January\nSecond round: 31 May', ['Winter']), []);
  assert.deepEqual(brief('Winter and summer semester: 15 July'), []);
});

const page = (o) => `<html><h2>Overview</h2><dl>${Object.entries(o).map(([k, v]) => `<dt class="c">${k}</dt><dd>${v}</dd>`).join('')}</dl></html>`;
const program = { id: 'x', website: 'https://www2.daad.de/x', intakes: ['Winter'] };

test('reads a page and keeps unknown values unknown', () => {
  const d = readPage(page({
    'Application deadline': '<p>Winter semester: 15&nbsp;July</p>', 'Tuition fees per semester in EUR': 'None', 'Semester contribution': 'Approx. €312.50 per semester',
    'Academic admission requirements': 'BSc in <b>Mathematics</b> &amp; statistics', 'Language requirements': 'English: IELTS 6.5 or TOEFL iBT 90<br>German: A1 recommended', 'Submit application to': 'https://www.uni-assist.de',
  }), program, '2027-01-02');
  assert.equal(d.tuitionPerSemester, 0);
  assert.equal(d.semesterContribution, 313);
  assert.deepEqual([d.ieltsMin, d.toeflMin, d.englishLevel, d.applyVia, d.note], [6.5, 90, null, 'uni-assist', null]);
  assert.equal(d.background, 'BSc in Mathematics & statistics');
  assert.deepEqual([d.origin, d.source, d.lastChecked], ['daad', program.website, '2027-01-02']);
  const unclear = readPage(page({ 'Application deadline': 'See website', 'Tuition fees per semester in EUR': 'Varied', 'Language requirements': 'IELTS 6.0 or IELTS 6.5' }), program, '2027-01-02');
  assert.equal(unclear.tuitionPerSemester, null);
  assert.equal(unclear.ieltsMin, null);
  assert.match(unclear.note, /See website/);
  assert.equal(readPage('<h1>Maintenance</h1>', program, '2027-01-02'), null);
});
