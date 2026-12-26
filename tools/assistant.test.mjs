import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';
import { aiPrograms, figures, findFacts, findPrograms, parseReply, redact } from '../docs/js/assistant-core.js';
import { GUIDES } from '../docs/js/guides.js';
import { factsFor, setDetails } from '../docs/js/facts.js';
import { describeProgram, handle, providers } from '../netlify/lib/assistant.mjs';

const load = (f) => JSON.parse(readFileSync(new URL(`../docs/data/${f}.json`, import.meta.url)));
const { facts } = load('official-facts');
const { programs } = load('programs');
setDetails(load('program-details'));
const data = { facts, programs, guides: GUIDES };
const env = { CLOUDFLARE_ACCOUNT_ID: 'acc', CLOUDFLARE_AI_TOKEN: 'tok' };
const post = (body, origin = 'https://site.test') => new Request('https://site.test/api/assistant', { method: 'POST', headers: origin ? { origin } : {}, body: JSON.stringify(body) });
const aiSays = (content, calls = []) => async (url, init) => { calls.push({ url, body: JSON.parse(init.body) }); return Response.json({ choices: [{ message: { content } }] }); };

test('every official fact has a source, a date and a unique id', () => {
  assert.equal(new Set(facts.map((f) => f.id)).size, facts.length);
  for (const f of facts) { assert.match(f.url, /^https:\/\//); assert.match(f.checked, /^\d{4}-\d\d-\d\d$/); assert.ok(f.text && f.publisher && f.title); }
});

test('common questions find the right fact first or second', () => {
  const cases = {
    'How much money do I need in the blocked account?': 'visa-money',
    'What is a VPD and how long does it take?': 'vpd-what',
    'What documents do I need for the student visa?': 'visa-documents',
    'My visa was refused. What can I do?': 'visa-refused-options',
    'Can I work part time during my studies?': 'work',
    'uni-assist fee koto?': 'ua-fee',
    'Do I need an APS certificate?': 'aps-bd',
    'ব্লক অ্যাকাউন্টে কত টাকা লাগবে?': 'visa-money',
    'আমি কি পড়াশোনার পাশাপাশি কাজ করতে পারব?': 'work',
    'How much is tuition at TUM?': 'tuition-tum',
  };
  for (const [q, id] of Object.entries(cases)) assert.ok(findFacts(facts, 'ask', q).slice(0, 2).some((f) => f.id === id), `${q} -> ${findFacts(facts, 'ask', q).map((f) => f.id)}`);
});

test('DAAD programmes can reach the AI, mygermanuniversity.com ones cannot', async () => {
  const query = 'BSc in Computer Science, CGPA 3.4, master in data science';
  const daad = programs.filter((p) => /daad\.de/.test(p.website));
  const sent = async (list) => {
    const calls = [];
    await handle(post({ mode: 'programs', question: query }), { env, data: { ...data, programs: list }, fetchFn: aiSays('ANSWER: ok', calls) });
    return calls[0].body.messages[0].content;
  };
  assert.match(await sent(daad), /PROGRAMMES\nP1\. /);
  const banned = daad.map((p) => ({ ...p, website: 'https://www.mygermanuniversity.com/x' }));
  assert.equal(aiPrograms(banned).length, 0);
  assert.match(await sent(banned), /PROGRAMMES\nnone found/);
});

test('a university rejection gets no visa facts, a visa refusal does', () => {
  const ids = (text) => findFacts(facts, 'rejection', text).map((f) => f.id);
  assert.ok(!ids('Ihre Bewerbung wurde abgelehnt. Klage beim Verwaltungsgericht innerhalb eines Monats').some((id) => id.startsWith('visa-')));
  assert.deepEqual(ids('Your application for a national visa has been refused').slice(0, 2), ['visa-refused-options', 'visa-refused-deadline']);
});

test('programme lines say what is checked and never turn unknown into 0', () => {
  const line = (id) => describeProgram(programs.find((p) => p.id === id));
  assert.match(line('ubonn-cs'), /Winter deadline: 1 May.*IELTS at least 7.*university's page on 2026-/);
  const listing = programs.find((p) => factsFor(p).status === 'listing');
  assert.match(describeProgram(listing), /not known/);
  assert.doesNotMatch(describeProgram(listing), /Tuition 0|IELTS at least/);
  for (const p of programs) assert.doesNotMatch(describeProgram(p), /undefined|null|Invalid/);
});

test('contact details are removed, study details are kept', () => {
  const cv = 'Name: Rahim Uddin\nEmail rahim.u@gmail.com, +880 1712-345678\nPassport no: BX0123456\nBUET, 2018 - 2022, CGPA 3.45 of 4.00, 160 credits\nJob 01.10.2022 - 30.09.2024, EUR 11,904';
  const { text, removed } = redact(cv);
  for (const s of ['Rahim', 'gmail', '1712', 'BX0123456']) assert.ok(!text.includes(s), s);
  for (const s of ['2018 - 2022', '3.45', '160 credits', '01.10.2022 - 30.09.2024', '11,904']) assert.ok(text.includes(s), s);
  assert.equal(removed['email address'], 1);
});

test('figures ignore separators and read Bangla digits', () => {
  assert.deepEqual([...figures('€11,904 or 11.904 or ১১,৯০৪, 2.3 and 5')], ['11904', '2.3']);
});

test('invented facts are dropped and unknown figures are flagged', () => {
  const r = parseReply('**FACTS:** F1, F9\nPROGRAMS: none\nANSWER: You need €11,904 [F1]. The fee is €555.', [facts[0]], [], 'You need €11,904');
  assert.deepEqual(r.facts, [facts[0]]);
  assert.equal(r.advice, 'You need €11,904. The fee is €555.');
  assert.deepEqual(r.unmatched, ['555']);
});

test('leftover programme labels become names', () => {
  const p = { name: 'M.Sc. X', university: 'Uni Y' };
  assert.equal(parseReply('PROGRAMS: P1\nANSWER: P1 fits.', [], [p], '').advice, 'M.Sc. X (Uni Y) fits.');
});

test('the function answers with labelled parts', async () => {
  const calls = [];
  const res = await handle(post({ mode: 'ask', question: 'How much money do I need in the blocked account?' }), { env, data, fetchFn: aiSays('FACTS: F1\nPROGRAMS: none\nANSWER: Open the account early.', calls) });
  const out = await res.json();
  assert.equal(res.status, 200);
  assert.deepEqual(out.facts, ['visa-money']);
  assert.equal(out.advice, 'Open the account early.');
  assert.match(calls[0].url, /accounts\/acc\/ai\/v1\/chat\/completions$/);
  assert.match(calls[0].body.messages[0].content, /11,904/);
});

test('the function refuses other sites, bad input and a missing key', async () => {
  const q = { mode: 'ask', question: 'visa?' };
  const status = async (req, e = env) => (await handle(req, { env: e, data, fetchFn: aiSays('x') })).status;
  assert.equal(await status(post(q, 'https://evil.test')), 403);
  assert.equal(await status(post(q, null)), 403);
  assert.equal(await status(post(q), {}), 503);
  assert.equal(await status(post({ mode: 'cv', question: 'look' })), 400);
  assert.equal(await status(post({ mode: 'ask', question: 'x'.repeat(1001) })), 400);
});

test('a used-up allowance is reported, and a backup service is tried', async () => {
  const q = post({ mode: 'ask', question: 'visa fee?' });
  const full = async () => new Response('you have used up your daily free allocation of 10,000 neurons', { status: 429 });
  assert.deepEqual(await (await handle(q, { env, data, fetchFn: full })).json(), { error: 'limit' });
  const both = { ...env, BD2G_GROQ_KEY: 'g' };
  const mixed = async (url, init) => (url.includes('cloudflare') ? full() : aiSays('FACTS: none\nPROGRAMS: none\nANSWER: ok')(url, init));
  const out = await (await handle(post({ mode: 'ask', question: 'visa fee?' }), { env: both, data, fetchFn: mixed })).json();
  assert.equal(out.service, 'Groq');
});

test('a wrong key is reported as such, so a setup mistake is easy to find', async () => {
  const wrong = async () => new Response('{"errors":[{"code":10000,"message":"Authentication error"}]}', { status: 401 });
  assert.deepEqual(await (await handle(post({ mode: 'ask', question: 'visa fee?' }), { env, data, fetchFn: wrong })).json(), { error: 'key' });
});

test('the status names a missing setting without showing any value', async () => {
  const status = async (e) => (await handle(new Request('https://site.test/api/assistant'), { env: e, data })).json();
  assert.deepEqual(await status({ CLOUDFLARE_ACCOUNT_ID: 'acc' }), { ready: false, service: null, missing: ['CLOUDFLARE_AI_TOKEN'] });
  assert.deepEqual(await status(env), { ready: true, service: 'Cloudflare Workers AI', missing: [] });
});

test('keys that Netlify fills in by itself are not used', () => {
  assert.equal(providers({ GEMINI_API_KEY: 'x', OPENAI_API_KEY: 'x', GROQ_API_KEY: 'x' }).length, 0);
});
