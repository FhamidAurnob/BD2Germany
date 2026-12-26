// Reads deadlines, fees and requirements from DAAD's International Programmes database for the
// programmes in programs.json that link to it, and writes them to program-details.json
// (docs/data and app/src/main/assets, always identical).
//
//   node tools/collect_daad.mjs               all DAAD programmes (about an hour)
//   node tools/collect_daad.mjs --limit 20    only the first 20
//   node tools/collect_daad.mjs --dry-run     read, but write nothing
//
// Behind a proxy: NODE_USE_ENV_PROXY=1 (Node 24 or later).
//
// Rules:
// - DAAD allows this use if it is named as the source and linked, and the data is kept accurate.
//   Every entry written here has origin "daad", a source link and the date it was read.
// - Entries without origin "daad" were checked by hand on university pages and are never changed.
// - programs.json is only read, so programme ids stay the same.
// - A value that isn't clear on the page is left out. The page's own wording goes in the note.
// - If DAAD can't be reached, or the pages no longer look as expected, nothing is written and the
//   script ends with exit code 1.
import { existsSync, readFileSync, renameSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const TARGETS = ['docs/data/program-details.json', 'app/src/main/assets/program-details.json'].map((f) => join(root, f));
const HOST = 'www2.daad.de';
const PAUSE = 1500; // milliseconds between requests
const TRIES = 3;
const MAX_FAILS_IN_A_ROW = 5;
const MIN_SUCCESS = 0.9; // of the requested programmes
const MIN_READABLE = 0.8; // of the pages that were found
const MAX_TEXT = 400;

const wait = (ms) => new Promise((r) => { setTimeout(r, ms); });
const pad = (n) => String(n).padStart(2, '0');

// ---------------------------------------------------------------- reading a page
const ENTITIES = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'", nbsp: ' ', euro: '€', ndash: '–', mdash: '–', auml: 'ä', ouml: 'ö', uuml: 'ü', Auml: 'Ä', Ouml: 'Ö', Uuml: 'Ü', szlig: 'ß', eacute: 'é', rsquo: '’', lsquo: '‘', ldquo: '“', rdquo: '”', bull: '•', hellip: '…' };
const decode = (s) => s.replace(/&(#x?[0-9a-f]+|[a-z]+);/gi, (all, e) => {
  if (e[0] !== '#') return ENTITIES[e] ?? all;
  const n = /^#x/i.test(e) ? parseInt(e.slice(2), 16) : +e.slice(1);
  return n > 0 && n <= 0x10ffff ? String.fromCodePoint(n) : ' ';
});
const plain = (html) => decode(html.replace(/<br\s*\/?>|<\/(p|li|div|dd|tr|ul|ol)>/gi, '\n').replace(/<[^>]+>/g, ' '))
  .split('\n').map((x) => x.replace(/\s+/g, ' ').trim()).filter(Boolean).join('\n');

/** Splits a page into { "application deadline": "text", … } by its headings (h1 to h6, dt, th). */
export function sections(html) {
  const out = {};
  const body = html.replace(/<(script|style|noscript)\b[\s\S]*?<\/\1>/gi, ' ').replace(/<!--[\s\S]*?-->/g, ' ');
  const parts = body.split(/<(h[1-6]|dt|th)\b[^>]*>([\s\S]*?)<\/\1>/i);
  for (let i = 1; i < parts.length; i += 3) {
    const key = plain(parts[i + 1]).replace(/\s+/g, ' ').replace(/:$/, '').toLowerCase();
    const text = plain(parts[i + 2]);
    if (key && text && !out[key]) out[key] = text;
  }
  return out;
}
const find = (s, start) => Object.entries(s).find(([k]) => k.startsWith(start))?.[1] ?? null;

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const MONTH = '(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sept?(?:ember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\\b\\.?';
const DATE = new RegExp(`(\\d{1,2})(?:st|nd|rd|th|\\.)?\\s+(?:of\\s+)?${MONTH}(?:,?\\s*(20\\d\\d))?|${MONTH}\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b(?:,?\\s*(20\\d\\d))?`, 'gi');

function datesIn(line) {
  return [...line.matchAll(DATE)].map((m) => {
    const day = +(m[1] ?? m[5]);
    const month = MONTHS.indexOf((m[2] ?? m[4]).slice(0, 3).toLowerCase()) + 1;
    const valid = day >= 1 && day <= new Date(Date.UTC(2024, month, 0)).getUTCDate();
    return valid ? { md: `${pad(month)}-${pad(day)}`, year: +(m[3] ?? m[6]) || null, start: m.index, end: m.index + m[0].length } : null;
  }).filter(Boolean);
}

const NON_EU = /non[- ]?(eu|eea|european)|outside (the )?(eu\b|european)|international (applicants|students)|third[- ]countr|visa/i;
const EU_ONLY = /\b(eu|eea|german|domestic)\b/i;

/** One closing date per semester, and only where the text leaves no doubt. */
export function readDeadlines(text, intakes, via) {
  const out = [];
  // Give every line the semester named in it, or in the heading line above it.
  let current = null;
  const lines = text.split(/\n|;|(?<=[a-z)0-9])\.\s+(?=[A-Z])/).map((x) => x.trim()).filter(Boolean).map((line) => {
    const named = ['Winter', 'Summer'].filter((s) => new RegExp(`\\b${s}`, 'i').test(line));
    if (named.length) current = named.length === 1 ? named[0] : 'both';
    return { line, semester: current ?? (intakes.length === 1 ? intakes[0] : null) };
  });
  for (const semester of intakes) {
    const own = lines.filter((l) => l.semester === semester && datesIn(l.line).length);
    const nonEu = own.filter((l) => NON_EU.test(l.line));
    const used = nonEu.length ? nonEu : own.filter((l) => !EU_ONLY.test(l.line));
    if (used.length !== 1) continue;
    const { line } = used[0];
    const dates = datesIn(line);
    let opens = null, closes = null;
    if (dates.length === 1 && !/\b(from|opens?|starts?|starting|begins?|beginning|after)\b/i.test(line)) [closes] = dates;
    else if (dates.length === 2 && /^\s*(–|-|to|until|till|through)\s*$/i.test(line.slice(dates[0].end, dates[1].start))) [opens, closes] = dates;
    if (!closes) continue;
    // The year on the page is the year of the closing date; "year" is the year the semester starts.
    const month = +closes.md.slice(0, 2);
    const year = closes.year && closes.year + (month >= (semester === 'Winter' ? 10 : 4) ? 1 : 0);
    out.push({ semester, opens: opens?.md ?? null, closes: closes.md, via: via === 'vpd' ? null : via, year });
  }
  return out;
}

const only = (values) => { const v = [...new Set(values)]; return v.length === 1 ? v[0] : null; };
const amount = (s) => +s.replace(/[.,](?=\d{3}\b)/g, '').replace(',', '.');
const short = (s) => { const t = s.replace(/\n/g, ' '); return t.length <= MAX_TEXT ? t : `${t.slice(0, MAX_TEXT).replace(/\s+\S*$/, '')}…`; };

/** Turns a DAAD page into an entry for program-details.json, or null if the page isn't readable. */
export function readPage(html, program, today) {
  const s = sections(html);
  const deadline = find(s, 'application deadline');
  const admission = find(s, 'academic admission requirements');
  const language = find(s, 'language requirements');
  const tuition = find(s, 'tuition fees per semester');
  if ([deadline, admission, language, tuition].filter(Boolean).length < 2) return null;

  const submit = find(s, 'submit application to') || '';
  const applyVia = /\bvpd\b|preliminary (review|documentation)/i.test(submit) ? 'vpd' : /uni-?assist/i.test(submit) ? 'uni-assist'
    : /https?:|www\.|@|portal|online/i.test(submit) ? 'direct' : null;
  const deadlines = deadline ? readDeadlines(deadline, program.intakes, applyVia) : [];

  const lang = language || '';
  const ielts = only([...lang.matchAll(/IELTS[^\d\n]{0,60}(\d(?:[.,]\d)?)(?![\d.,]*\d)/gi)].map((m) => +m[1].replace(',', '.')).filter((n) => n >= 4 && n <= 9));
  const toefl = only([...lang.matchAll(/TOEFL[^\d\n]{0,60}(\d{2,3})(?!\d)/gi)].map((m) => +m[1]).filter((n) => n >= 40 && n <= 120));
  const level = only(lang.split('\n').filter((l) => /english/i.test(l) && !/german/i.test(l)).flatMap((l) => l.match(/\b[ABC][12]\b/g) || []));

  const fee = (tuition || '').split('\n')[0];
  const feeNumber = /^(?:€|EUR)?\s*(\d[\d.,]*)\s*(?:€|EUR)?$/i.exec(fee);
  const tuitionPerSemester = /^(none|no tuition( fees?)?)\.?$/i.test(fee) ? 0 : feeNumber ? Math.round(amount(feeNumber[1])) : null;
  const contributions = [...(find(s, 'semester contribution') || '').matchAll(/(?:€|EUR)\s?(\d[\d.,]*\d)|(\d[\d.,]*\d)\s?(?:€|EUR\b)/gi)].map((m) => Math.round(amount(m[1] || m[2])));
  const contribution = only(contributions);

  const missing = program.intakes.filter((i) => !deadlines.some((d) => d.semester === i));
  const extra = find(s, 'additional information on tuition');
  return {
    id: program.id, origin: 'daad', source: program.website, lastChecked: today,
    applyVia, deadlines, ieltsMin: ielts, toeflMin: toefl, englishLevel: level,
    background: admission && short(admission),
    tuitionPerSemester,
    tuitionNote: tuition && tuitionPerSemester == null ? short(`Tuition on DAAD: ${extra || tuition}`) : null,
    semesterContribution: contribution >= 30 && contribution <= 1000 ? contribution : null,
    note: deadline && missing.length ? short(`Deadlines on DAAD: ${deadline}`) : null,
  };
}

// ---------------------------------------------------------------- collecting
class Stop extends Error {}

async function getPage(url) {
  for (let i = 1; ; i++) {
    let problem;
    try {
      const r = await fetch(url, { redirect: 'manual', headers: { 'user-agent': 'BD2Germany programme refresh' }, signal: AbortSignal.timeout(30000) });
      if (r.status === 404 || r.status === 410) return { gone: true };
      if (r.status >= 300 && r.status < 400) {
        const to = new URL(r.headers.get('location') || '/', url);
        if (to.hostname !== HOST) throw new Stop(`DAAD's database is offline: it sends visitors to ${to.origin}`);
        return { gone: true }; // the programme's page no longer exists
      }
      if (r.ok) return { html: await r.text() };
      problem = `HTTP ${r.status}`;
    } catch (e) {
      if (e instanceof Stop) throw e;
      problem = e.cause?.message || e.message;
    }
    if (i === TRIES) return { problem };
    await wait(PAUSE * 4 * i);
  }
}

async function main(args) {
  const limit = args.includes('--limit') ? Number(args[args.indexOf('--limit') + 1]) : Infinity;
  if (!(limit > 0)) throw new Stop('--limit needs a number above 0');
  const today = new Date().toISOString().slice(0, 10);
  const { programs } = JSON.parse(readFileSync(join(root, 'docs/data/programs.json'), 'utf8'));
  const file = JSON.parse(readFileSync(TARGETS[0], 'utf8'));
  const byHand = new Set(file.details.filter((d) => d.origin !== 'daad').map((d) => d.id));
  const old = new Map(file.details.filter((d) => d.origin === 'daad').map((d) => [d.id, d]));
  const todo = programs.filter((p) => {
    try { return new URL(p.website).hostname === HOST && !byHand.has(p.id); } catch { return false; }
  }).slice(0, limit);
  if (!todo.length) throw new Stop('programs.json has no programmes that link to DAAD');

  const found = new Map();
  let failsInARow = 0, failed = 0, unreadable = 0, gone = 0;
  for (const [i, p] of todo.entries()) {
    if (i) await wait(PAUSE);
    const { html, gone: isGone, problem } = await getPage(p.website);
    if (problem) {
      failed++;
      console.warn(`${p.id}: ${problem}`);
      if (++failsInARow >= MAX_FAILS_IN_A_ROW) throw new Stop(`DAAD's database can't be reached (${problem})`);
      continue;
    }
    failsInARow = 0;
    if (isGone) {
      gone++;
      found.set(p.id, { ...(old.get(p.id) || { id: p.id, origin: 'daad', source: p.website, deadlines: [] }), lastChecked: today, discontinued: true });
      continue;
    }
    const entry = readPage(html, p, today);
    if (entry) found.set(p.id, entry); else { unreadable++; console.warn(`${p.id}: page not understood`); }
    if ((i + 1) % 100 === 0) console.log(`${i + 1} of ${todo.length}`);
  }

  const seen = todo.length - failed - gone;
  const read = seen - unreadable;
  const dated = [...found.values()].filter((d) => d.deadlines.length).length;
  console.log(`${read} read (${dated} with a clear deadline), ${gone} no longer in DAAD's database, ${unreadable} not understood, ${failed} failed.`);
  if (read / todo.length < MIN_SUCCESS) throw new Stop('Too few programmes came back, so nothing was written');
  if (read / seen < MIN_READABLE) throw new Stop('DAAD has probably changed its pages, so nothing was written');
  if (args.includes('--dry-run')) { console.log(JSON.stringify([...found.values()].slice(0, 5), null, 1)); return; }

  // Entries that failed this time keep their earlier facts and their earlier date.
  const details = [...file.details.filter((d) => d.origin !== 'daad'), ...programs.filter((p) => !byHand.has(p.id)).map((p) => found.get(p.id) || old.get(p.id)).filter(Boolean)];
  const { details: _, ...head } = file;
  const text = `${JSON.stringify({ ...head, updated: today }, null, 1).slice(0, -2)},\n "details": [\n${details.map((d) => `  ${JSON.stringify(d)}`).join(',\n')}\n ]\n}\n`;
  JSON.parse(text);
  for (const t of TARGETS) writeFileSync(`${t}.tmp`, text);
  for (const t of TARGETS) renameSync(`${t}.tmp`, t);
  console.log(`program-details.json now has ${details.length} programmes.`);
}

if (process.argv[1] && existsSync(process.argv[1]) && fileURLToPath(import.meta.url) === process.argv[1]) {
  main(process.argv.slice(2)).catch((e) => { console.error(e instanceof Stop ? e.message : e); process.exitCode = 1; });
}
