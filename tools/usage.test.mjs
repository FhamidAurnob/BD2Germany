import assert from 'node:assert/strict';
import { test } from 'node:test';
import { readFileSync } from 'node:fs';
const { cleanMessage, ownPlace, pageName } = await import(`data:text/javascript,${encodeURIComponent(readFileSync(new URL('../docs/js/usage.js', import.meta.url), 'utf8'))}`);
const O = 'https://bd2germany.netlify.app';

test('private pages and typed addresses are not sent', () => {
  assert.equal(pageName('/admin', true), null);
  assert.equal(pageName('/my secret', false), '/not-found');
  assert.equal(pageName('/report/tum-x', true), '/report');
  assert.equal(pageName('/program/tum-x', true), '/program/tum-x');
});
test('error messages lose anything a student could have typed', () => {
  assert.equal(cleanMessage(`Unexpected token 'a', "my notes" is not valid JSON`), 'Unexpected token …, … is not valid JSON');
  assert.equal(cleanMessage('No user a.b@example.com at https://x.de/a?b=1 id 123456'), 'No user … at … id …');
});
test('only errors in our own code count', () => {
  assert.equal(ownPlace(`TypeError: x\n    at f (${O}/js/app.js:12:5)`, O), 'js/app.js:12');
  assert.equal(ownPlace(`f@${O}/js/app.js?v=2:7:1`, O), 'js/app.js:7');
  assert.equal(ownPlace('chrome-extension://abc/x.js:1', O), null);
  assert.equal(ownPlace(undefined, O), null);
});
