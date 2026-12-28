// Compares a student with a programme's stated requirements. Pure functions, no page code.
// Same rules as the Android app (domain/ProgramMatcher.kt).
import { ectsFactor } from './logic.js';
import { isPrivate, isSourced, knownPoints, tuitionFloor } from './facts.js';

/** Subject areas a student can enter credits for. Other areas are shown for the student to check. */
export const AREAS = [
  { id: 'math', label: 'Mathematics and statistics' },
  { id: 'cs', label: 'Programming and computing' },
  { id: 'cs-theory', label: 'Algorithms and theory of computing' },
  { id: 'cs-hw', label: 'Computer hardware and engineering' },
  { id: 'ee', label: 'Electrical and electronics' },
  { id: 'physics', label: 'Physics' },
  { id: 'subject', label: 'Your main subject' },
];

const fmt = (n) => String(Math.round(n * 10) / 10);

/**
 * student: { germanGrade, test: 'ielts'|'toefl'|'none', score, totalCredits, credits: {area: number} }
 * Returns checks of { state: 'ok'|'no'|'ask', label, text }. "ask" means the student has to check it.
 */
export function checkRequirements(student, f) {
  const checks = [];
  if (f.status === 'listing') return checks;

  if (f.minGermanGrade != null) {
    if (student.germanGrade == null) checks.push({ state: 'ask', label: 'Grade', text: `Needs ${f.minGermanGrade.toFixed(1)} or better on the German scale` });
    else {
      const ok = student.germanGrade <= f.minGermanGrade + 1e-9;
      checks.push({ state: ok ? 'ok' : 'no', label: 'Grade', text: `Needs ${f.minGermanGrade.toFixed(1)} or better; yours is about ${student.germanGrade.toFixed(1)}` });
    }
  }

  const need = student.test === 'toefl' ? f.toeflMin : f.ieltsMin;
  const name = student.test === 'toefl' ? 'TOEFL iBT' : 'IELTS';
  if (student.test === 'none') {
    const wanted = [f.ieltsMin != null && `IELTS ${fmt(f.ieltsMin)}`, f.toeflMin != null && `TOEFL iBT ${f.toeflMin}`].filter(Boolean).join(' or ') || (f.englishLevel && `English at ${f.englishLevel}`);
    if (wanted) checks.push({ state: 'no', label: 'English', text: `Needs ${wanted}` });
  } else if (need != null) {
    if (student.score == null) checks.push({ state: 'ask', label: 'English', text: `Needs ${name} ${fmt(need)}` });
    else checks.push({ state: student.score >= need ? 'ok' : 'no', label: 'English', text: `Needs ${name} ${fmt(need)}; yours is ${fmt(student.score)}` });
  } else if (f.englishLevel) {
    checks.push({ state: 'ask', label: 'English', text: `Needs level ${f.englishLevel}; check which scores the university accepts` });
  } else if (f.ieltsMin != null || f.toeflMin != null) {
    checks.push({ state: 'ask', label: 'English', text: `Needs ${f.ieltsMin != null ? `IELTS ${fmt(f.ieltsMin)}` : `TOEFL iBT ${f.toeflMin}`}; no ${name} score is given` });
  }

  const factor = ectsFactor(student.totalCredits);
  for (const r of f.ectsRequired) {
    if (r.group === 'total') {
      // Germany counts a Bangladeshi bachelor's as 180 ECTS whatever its length.
      checks.push(r.ects <= 180
        ? { state: 'ok', total: true, label: 'ECTS', text: `${r.area}: ${r.ects} ECTS; your bachelor's counts as 180` }
        : { state: 'ask', label: 'ECTS', text: `${r.area}: ${r.ects} ECTS; your bachelor's counts as 180` });
      continue;
    }
    const own = student.credits?.[r.group];
    const inCredits = factor ? ` (about ${fmt(r.ects / factor)} of your credits)` : '';
    if (own == null || !factor) checks.push({ state: 'ask', label: 'ECTS', text: `${r.area}: ${r.ects} ECTS${inCredits}` });
    else checks.push({ state: own * factor + 1e-9 >= r.ects ? 'ok' : 'no', label: 'ECTS', text: `${r.area}: ${r.ects} ECTS${inCredits}; you have ${fmt(own * factor)}` });
  }
  return checks;
}

/** "fits": nothing stated is missing. "gap": something is. "unknown": no checked requirement to compare. */
export function verdict(f, checks) {
  if (!isSourced(f)) return 'unknown';
  if (checks.some((c) => c.state === 'no')) return 'gap';
  // Every bachelor's meets a 180 ECTS total, so that alone says nothing about the fit.
  return checks.some((c) => c.state === 'ok' && !c.total) ? 'fits' : 'unknown';
}

/** filters: { degree, subject (regex source), intake, uniType: ''|'public'|'private', maxTuition } */
export function passesFilters(p, f, filters) {
  if (f.discontinued) return false;
  if (filters.degree && p.degree !== filters.degree) return false;
  if (filters.subject && !new RegExp(filters.subject).test(`${p.field} ${f.currentName || p.name}`.toLowerCase())) return false;
  if (filters.intake && !f.intakes.includes(filters.intake)) return false;
  if (filters.uniType && isPrivate(p) !== (filters.uniType === 'private')) return false;
  // Unknown tuition stays in the list and is labelled, so a missing value never hides a programme.
  const floor = tuitionFloor(f);
  return filters.maxTuition == null || floor == null || floor <= filters.maxTuition;
}

const ORDER = { fits: 0, unknown: 1, gap: 2 };
const STATUS = { verified: 0, daad: 1, estimate: 2, listing: 3 };

export function findPrograms(programs, factsFor, student, filters) {
  return programs.map((p) => ({ p, f: factsFor(p) }))
    .filter(({ p, f }) => passesFilters(p, f, filters))
    .map(({ p, f }) => {
      const checks = checkRequirements(student, f);
      return { p, f, checks, verdict: verdict(f, checks), ok: checks.filter((c) => c.state === 'ok').length, gaps: checks.filter((c) => c.state === 'no').length };
    })
    .sort((a, b) => STATUS[a.f.status] - STATUS[b.f.status] || ORDER[a.verdict] - ORDER[b.verdict] || a.gaps - b.gaps || b.ok - a.ok || knownPoints(b.f) - knownPoints(a.f) || a.p.name.localeCompare(b.p.name));
}
