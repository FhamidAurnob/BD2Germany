// Search, privacy and parsing helpers for the study assistant.
// Used by the page (docs/js/assistant.js) and by the server function (netlify/lib/assistant.mjs).

export const MODES = {
  ask: { label: 'Ask a question', needsDoc: false },
  cv: { label: 'Review my CV', needsDoc: true },
  letter: { label: 'Review my motivation letter', needsDoc: true },
  rejection: { label: 'Explain a rejection', needsDoc: true },
  programs: { label: 'Suggest programmes', needsDoc: false },
};
export const LIMITS = { question: 1000, doc: 12000, turns: 3, turnText: 1500 };

// ---------------------------------------------------------------- search
const STOP = new Set('a an and are as at be but by can do does for from germany german have how i if in into is it me my need of on or should so student students study that the their them there this to university want was what when where which who why will with would you your about get tell please much many long'.split(' '));

export function words(text) {
  return (String(text || '').toLowerCase().normalize('NFC').match(/[\p{L}\p{M}\p{N}]+/gu) || [])
    .map((w) => (/^[a-z]{4,}s$/.test(w) && !w.endsWith('ss') ? w.slice(0, -1) : w))
    .filter((w) => w.length > 1 && !STOP.has(w));
}

/** Ranks items by how many rare query words they contain. `fields` gives [text, weight] pairs. */
export function search(items, query, fields, limit) {
  const q = [...new Set(words(query))];
  if (!q.length) return [];
  const docs = items.map((item) => fields(item).map(([text, weight]) => [new Set(words(text)), weight]));
  const rarity = new Map(q.map((w) => {
    const n = docs.filter((d) => d.some(([set]) => set.has(w))).length;
    return [w, n ? Math.log(1 + items.length / n) : 0];
  }));
  return items
    .map((item, i) => ({ item, score: q.reduce((s, w) => s + rarity.get(w) * Math.max(0, ...docs[i].map(([set, weight]) => (set.has(w) ? weight : 0))), 0) }))
    .filter((r) => r.score > 0)
    .sort((a, b) => b.score - a.score)
    .slice(0, limit)
    .map((r) => r.item);
}

// Facts that always matter for a kind of request, whatever the student typed.
const PINNED = {
  cv: ['visa-cv'],
  letter: ['visa-motivation', 'visa-translations'],
  rejection: ['formal-rejection', 'ua-negative', 'ua-result', 'visa-refused-options', 'visa-refused-deadline'],
};

const ABOUT_VISA = /\bvisa|visum|embassy|botschaft|remonstrat|ভিসা|দূতাবাস/i;

export function findFacts(facts, mode, query, limit = 7) {
  // A university's rejection and a visa refusal have different rules and courts, so each gets only its own facts.
  const visa = ABOUT_VISA.test(query);
  const fits = (id) => (mode === 'cv' ? visa || !id.startsWith('visa-')
    : mode === 'rejection' ? (visa ? !/^(ua-|formal-)/.test(id) : !id.startsWith('visa-')) : true);
  const allowed = facts.filter((f) => fits(f.id));
  const pinned = (PINNED[mode] || []).map((id) => allowed.find((f) => f.id === id)).filter(Boolean);
  const found = search(allowed, query, (f) => [[f.title, 3], [f.keywords, 2], [f.text, 1]], limit);
  return [...new Set([...pinned, ...found])].slice(0, limit);
}

/** Guide steps, flattened so that one step can be found on its own. */
export function findGuideSteps(guides, query, limit = 4) {
  const steps = guides.flatMap((g) => g.steps.map((s) => ({ guideId: g.id, guide: g.title, title: s.title, body: s.body })));
  return search(steps, query, (s) => [[s.title, 2], [s.guide, 2], [s.body, 1]], limit);
}

// mygermanuniversity.com forbids reuse of its data without written consent, so entries from it never go to the AI.
// DAAD entries may: DAAD agreed to their use here (owner confirmed on 26 Dec 2026 that this covers the assistant).
const NO_AI = /(^|\.)mygermanuniversity\.com$/i;
export function aiPrograms(programs) {
  return programs.filter((p) => {
    try { return !NO_AI.test(new URL(p.website).hostname); } catch { return false; }
  });
}

/** Plain word search. The server passes only aiPrograms(); the page may pass every programme. */
export function findPrograms(programs, query, limit = 8) {
  const q = String(query || '').toLowerCase();
  // "bachelor" usually describes the degree a student already has, so only trust it without "master".
  const degree = /\bmaster|\bm\.?sc\b|মাস্টার/.test(q) ? 'Master' : /\bafter hsc\b|\bbachelor'?s? (program|in)|ব্যাচেলর/.test(q) ? 'Bachelor' : '';
  const pool = programs.filter((p) => !degree || p.degree === degree);
  // Words about the student's level say nothing about the subject, but appear in many programme names.
  const topic = q.replace(/\b(bachelor|master|degree|graduated|graduate|programme|program|course|cgpa|gpa|ielts|toefl|intake|winter|summer|fit|suit|best)('?s)?\b|\b[bm]\.?\s?(sc|a|eng)\b\.?|[\d.]+/g, ' ');
  return search(pool, topic, (p) => [[p.name, 3], [p.field, 2], [`${p.city} ${p.state} ${p.university}`, 1], [p.requirements, 1]], limit);
}

// ---------------------------------------------------------------- privacy
const PRIVATE = [
  ['email address', /[\w.+-]+@[\w-]+(?:\.[\w-]+)+/g],
  ['link', /\b(?:https?:\/\/|www\.)\S+|\b(?:linkedin|facebook|github)\.com\/\S+/gi],
  ['personal detail', /^[ \t]*(?:full name|name|address|present address|permanent address|date of birth|dob|birth date|passport(?: no| number)?|nid(?: no| number)?|father'?s name|mother'?s name|phone|mobile|নাম|ঠিকানা|জন্ম তারিখ)[ \t]*[:：].*$/gimu],
  ['passport number', /\b[A-Z]{1,2}\d{7,8}\b/g],
  ['phone or ID number', /(?<![\d.])\+?\(?\d(?:[ ()-]?\d){9,16}(?![\d.])/g],
];

/** Removes contact and identity details before text leaves the browser. */
export function redact(text) {
  const removed = {};
  let out = String(text || '');
  for (const [label, re] of PRIVATE) {
    out = out.replace(re, () => { removed[label] = (removed[label] || 0) + 1; return `[${label} removed]`; });
  }
  return { text: out, removed };
}

// ---------------------------------------------------------------- reading the AI's reply
const latinDigits = (s) => s.replace(/[০-৯]/g, (d) => '০১২৩৪৫৬৭৮৯'.indexOf(d));
/** Numbers of two or more digits, with thousands separators removed: "€11,904" and "১১,৯০৪" both give 11904. */
export function figures(text) {
  const s = latinDigits(String(text || '')).replace(/(\d)[.,](?=\d{3}(?!\d))/g, '$1');
  return new Set((s.match(/\d+(?:\.\d+)?/g) || []).filter((n) => n.length > 1));
}

/**
 * The reply starts with "FACTS: F1, F3" and "PROGRAMS: P2" lines, then the advice.
 * The AI only picks labels. The page shows the stored fact itself, so the AI cannot word a "confirmed" requirement.
 */
export function parseReply(raw, facts, programs, known) {
  const text = String(raw || '').replace(/<think>[\s\S]*?(<\/think>|$)/g, '').trim();
  const pick = (name, letter, list) => {
    const line = text.match(new RegExp(`^[*\\s]*${name}[*\\s]*:(.*)$`, 'im'))?.[1] || '';
    const nums = [...line.matchAll(new RegExp(`${letter}(\\d+)`, 'gi'))].map((m) => +m[1] - 1);
    return [...new Set(nums)].map((n) => list[n]).filter(Boolean);
  };
  const advice = text
    .replace(/^[*\s]*(FACTS|PROGRAMS)[*\s]*:.*$/gim, '')
    .replace(/\s*[[(](?:[FGP]\d+(?:\s*,\s*)?)+[\])]/g, '')
    .replace(/^[*\s]*ANSWER[*\s]*:\s*/im, '')
    // The student never sees our labels, so a leftover "P1" becomes the programme's name.
    .replace(/\bP(\d+)\b/g, (m, n) => (programs[n - 1] ? `${programs[n - 1].name} (${programs[n - 1].university})` : m))
    .trim();
  const seen = figures(known);
  return {
    facts: pick('FACTS', 'F', facts),
    programs: pick('PROGRAMS', 'P', programs),
    advice,
    unmatched: [...figures(advice)].filter((n) => !seen.has(n)),
  };
}
