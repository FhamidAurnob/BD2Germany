// What we actually know about a programme, and where it comes from. Pure functions, no page code.
// Same rules as the Android app (data/programs/ProgramFacts.kt and domain/Deadlines.kt).
//
// status  "verified"  read from the university's own page (program-details.json), with source and date
//         "daad"      read from the programme's page in DAAD's database (tools/collect_daad.mjs), with source and date
//         "estimate"  starter value that nobody has checked yet
//         "listing"   only the name and a link are known; the zeros in programs.json are placeholders
// Anything unknown is null. Show it as unknown, never as 0 or "none".

let details = new Map();
export let SUBJECTS = [];
export let DETAILS_INFO = { updated: '', note: '', count: 0 };

export function setDetails(json) {
  details = new Map((json?.details || []).map((d) => [d.id, d]));
  SUBJECTS = json?.subjects || [];
  DETAILS_INFO = { updated: json?.updated || '', note: json?.note || '', count: [...details.values()].filter((d) => d.origin !== 'daad').length };
}

const UNKNOWN = {
  currentName: null, applyVia: null, deadlines: [], ieltsMin: null, toeflMin: null, englishLevel: null, minGermanGrade: null,
  ectsRequired: [], background: null, tuitionPerSemester: null, tuitionMin: null, tuitionNote: null,
  semesterContribution: null, applicationFee: null, note: null, discontinued: false, source: null, lastChecked: null, savedCopy: false,
};

export function factsFor(p) {
  const d = details.get(p.id);
  if (d) return { ...UNKNOWN, ...d, status: d.origin === 'daad' ? 'daad' : 'verified', intakes: d.intakes || p.intakes || [] };
  if (!p.ects && !p.requirements) return { ...UNKNOWN, status: 'listing', intakes: p.intakes || [] };
  const via = p.uniAssist ? 'uni-assist' : 'direct';
  return {
    ...UNKNOWN, status: 'estimate', intakes: p.intakes || [], applyVia: via, ieltsMin: p.ieltsMin ?? null,
    tuitionPerSemester: p.tuitionPerSemester ?? null, semesterContribution: p.semesterContribution || null, background: p.requirements || null,
    deadlines: [['Winter', p.winterDeadline], ['Summer', p.summerDeadline]].map(([semester, text]) => {
      const closes = monthDay(text);
      return closes && (p.intakes || []).includes(semester) ? { semester, opens: null, closes, via, year: null } : null;
    }).filter(Boolean),
  };
}

/** True when the facts were read from a page we can link to, not estimated or missing. */
export const isSourced = (f) => f.status === 'verified' || f.status === 'daad';

/** The next main deadline; optional early rounds don't count. */
export const nextMain = (f, today, semester = '') => f.deadlines.filter((d) => !d.label && (!semester || d.semester === semester))
  .map((d) => nextDates(d, today)).sort((a, b) => a.closes.localeCompare(b.closes))[0];

/** How many of the main points are known. Among equal matches, the finder shows fuller entries first. */
export const knownPoints = (f) => [f.deadlines[0], tuitionFloor(f) ?? f.tuitionNote, f.semesterContribution, f.applyVia, f.ieltsMin ?? f.toeflMin ?? f.englishLevel]
  .filter((x) => x != null).length;

export const isPrivate = (p) => /private/i.test(p.uniType || '');

/** Lowest tuition a non-EU student can expect, or null when unknown. */
export const tuitionFloor = (f) => f.tuitionPerSemester ?? f.tuitionMin ?? null;

// ---------------------------------------------------------------- dates (all "YYYY-MM-DD" strings)
const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const pad = (n) => String(n).padStart(2, '0');
export const iso = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
const utc = (s) => Date.UTC(+s.slice(0, 4), +s.slice(5, 7) - 1, +s.slice(8, 10));
export const daysBetween = (from, to) => Math.round((utc(to) - utc(from)) / 86400000);
export const addDays = (s, n) => new Date(utc(s) + n * 86400000).toISOString().slice(0, 10);
const realDate = (y, m, d) => { const t = new Date(Date.UTC(y, m - 1, d)); return t.getUTCMonth() === m - 1 && t.getUTCDate() === d; };

/** "15 Jul", "15 July 2027" or "2027-07-15" -> "07-15"; anything else -> null. */
export function monthDay(text) {
  const full = parseDate(text, '2024-01-01');
  return full ? full.slice(5) : null;
}

/** Reads a deadline a student typed. Without a year it means the next time that day comes round. */
export function parseDate(text, today) {
  const s = String(text || '').trim().toLowerCase();
  let y = null, m, d;
  let r = s.match(/^(\d{4})-(\d{1,2})-(\d{1,2})$/);
  if (r) [, y, m, d] = r.map(Number);
  else if ((r = s.match(/^(\d{1,2})[./-](\d{1,2})[./-](\d{4})$/))) { d = +r[1]; m = +r[2]; y = +r[3]; }
  else if ((r = s.match(/^(\d{1,2})(?:st|nd|rd|th|\.)?\s+([a-z]{3,9})\.?,?\s*(\d{4})?$/))) { d = +r[1]; m = MONTHS.indexOf(r[2].slice(0, 3)) + 1; y = r[3] ? +r[3] : null; }
  else if ((r = s.match(/^([a-z]{3,9})\.?\s+(\d{1,2})(?:st|nd|rd|th)?,?\s*(\d{4})?$/))) { d = +r[2]; m = MONTHS.indexOf(r[1].slice(0, 3)) + 1; y = r[3] ? +r[3] : null; }
  else return null;
  if (!m || !realDate(y ?? 2024, m, d)) return null;
  if (y) return `${y}-${pad(m)}-${pad(d)}`;
  const thisYear = `${today.slice(0, 4)}-${pad(m)}-${pad(d)}`;
  return thisYear >= today ? thisYear : `${+today.slice(0, 4) + 1}-${pad(m)}-${pad(d)}`;
}

/** Winter semesters start on 1 October and summer semesters on 1 April. */
export const semesterStart = (semester, year) => `${year}-${semester === 'Winter' ? '10' : '04'}-01`;

/** The last time this month and day comes before the semester starts. */
export function closingDate(deadline, year) {
  const start = semesterStart(deadline.semester, year);
  const same = `${year}-${deadline.closes}`;
  return same < start ? same : `${year - 1}-${deadline.closes}`;
}

export function datesFor(deadline, year) {
  const closes = closingDate(deadline, year);
  let opens = null;
  if (deadline.opens) {
    const same = `${closes.slice(0, 4)}-${deadline.opens}`;
    opens = same <= closes ? same : `${+closes.slice(0, 4) - 1}-${deadline.opens}`;
  }
  // The page names one intake; any other year is that date carried over.
  return { ...deadline, startYear: year, opens, closes, confirmed: deadline.year === year };
}

/** The next closing date on or after today, whichever intake it belongs to. */
export function nextDates(deadline, today) {
  for (let year = +today.slice(0, 4); ; year++) {
    const r = datesFor(deadline, year);
    if (r.closes >= today) return r;
  }
}

/** The next intakes that have not started yet, soonest first. */
export function upcomingIntakes(today, count = 3) {
  const out = [];
  for (let year = +today.slice(0, 4); out.length < count; year++) {
    for (const semester of ['Summer', 'Winter']) if (semesterStart(semester, year) > today && out.length < count) out.push({ semester, year });
  }
  return out;
}

export const viaLabel = (via) => ({ 'uni-assist': 'uni-assist', direct: 'University portal', vpd: 'VPD from uni-assist, then university portal' })[via] || null;
