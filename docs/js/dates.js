// Turns deadline text such as "15 Jul", "15 Jan 2027" or "2027-01-15" into real dates.
import { factsFor, iso, nextDates } from './facts.js';

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const DAY = 86400000;
const startOfDay = (d) => new Date(d.getFullYear(), d.getMonth(), d.getDate());

/** Date for the text, or null. Without a year it is the next time that day comes round. */
export function parseDeadline(text, now = new Date()) {
  const s = String(text || '').trim();
  const make = (y, m, d) => { const x = new Date(y, m, d); return x.getMonth() === m && x.getDate() === d ? x : null; };
  let m = s.match(/^(\d{4})-(\d{2})-(\d{2})/);
  if (m) return make(+m[1], m[2] - 1, +m[3]);
  m = s.match(/^(\d{1,2})\.?\s+([a-z]{3})[a-z]*\.?,?\s*(\d{4})?/i);
  const month = m ? MONTHS.indexOf(m[2].toLowerCase()) : -1;
  if (month < 0) return null;
  if (m[3]) return make(+m[3], month, +m[1]);
  const today = startOfDay(now);
  const d = make(today.getFullYear(), month, +m[1]);
  return d && d < today ? make(today.getFullYear() + 1, month, +m[1]) : d;
}

export const daysUntil = (date, now = new Date()) => Math.round((startOfDay(date) - startOfDay(now)) / DAY);
export const daysLabel = (n) => (n < 0 ? 'Passed' : n === 0 ? 'Today' : n === 1 ? 'Tomorrow' : `${n} days`);
/** Colour class for a countdown: under 2 weeks is urgent, under 6 weeks is soon. */
export const urgency = (n) => (n < 0 ? 'past' : n <= 14 ? 'urgent' : n <= 42 ? 'soon' : 'later');
export const formatDate = (d, year = true) => d.toLocaleDateString('en-GB', { day: 'numeric', month: 'short', ...(year && { year: 'numeric' }) });

/** The semester an application with this deadline is for. */
export function semesterFor(intake, deadline) {
  const y = deadline.getFullYear(), m = deadline.getMonth();
  if (intake === 'Summer') return `Summer ${m < 4 ? y : y + 1}`;
  const start = m < 10 ? y : y + 1;
  return `Winter ${start}/${String(start + 1).slice(2)}`;
}

/**
 * Upcoming deadlines of a programme, soonest first. `estimate` marks dates nobody has checked,
 * `expected` a yearly date that the university has not named for this intake yet.
 */
export function programDeadlines(p, now = new Date()) {
  const facts = factsFor(p);
  if (facts.discontinued) return [];
  return facts.deadlines.filter((d) => !d.label).map((d) => {
    const n = nextDates(d, iso(now));
    const date = new Date(`${n.closes}T00:00`);
    return { program: p, intake: n.semester, text: formatDate(date), date, days: daysUntil(date, now), semester: semesterFor(n.semester, date), estimate: facts.status === 'estimate', expected: !n.confirmed };
  }).sort((a, b) => a.days - b.days);
}
