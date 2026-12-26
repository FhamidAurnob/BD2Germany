// Decides which reminders a student gets today and writes the email. No network here, so it can be tested alone.
import { datesFor, daysBetween, parseDate, viaLabel } from '../../docs/js/facts.js';
import { REMIND_DAYS } from '../../docs/js/reminders.js';

export const SITE = 'https://bd2germany.netlify.app';
const OPEN = ['Shortlisted', 'Preparing'];
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const list = (v) => (Array.isArray(v) ? v.filter((x) => x && typeof x === 'object') : []);
const line = (v, max = 200) => String(v ?? '').replace(/[\s\u0000-\u001f\u007f]+/g, ' ').trim().slice(0, max);
export const longDate = (s) => new Date(`${s}T00:00Z`).toLocaleDateString('en-GB', { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' });

/** The date now known for a "Remind me" entry. Its key is "programme id|Winter2027|2027-07-15". */
function currentDate(r, facts) {
  const [id, intake] = String(r.key).split('|');
  const d = facts.get(id);
  const m = /^(Winter|Summer)(\d{4})$/.exec(intake || '');
  if (!d || !m) return { date: r.date };
  if (d.discontinued) return { date: r.date, note: 'This programme is marked as no longer offered. Check the official page.' };
  const known = (d.deadlines || []).filter((x) => x.semester === m[1]).map((x) => ({ label: x.label, closes: datesFor(x, +m[2]).closes }));
  if (known.some((x) => x.closes === r.date)) return { date: r.date };
  const main = known.filter((x) => !x.label);
  return main.length === 1 ? { date: main[0].closes, note: `The date changed. It was ${longDate(r.date)} when you set this reminder.` } : { date: r.date };
}

/**
 * Deadlines that reached one of the student's reminder days since the last run, soonest first.
 *   data   what the account holds: { deadlineReminders, apps, reminders }
 *   facts  Map of programme id -> entry of program-details.json
 *   since  date of the last run, so a skipped day is made up for and a second run sends nothing twice
 */
export function dueItems({ data, daysBefore, facts, today, since }) {
  const gap = daysBetween(since, today);
  const days = Array.isArray(daysBefore) && daysBefore.length ? daysBefore : REMIND_DAYS;
  const items = [];
  // Dates typed in My applications are read from there, so entries made from them ("app|…") are skipped.
  for (const r of list(data.deadlineReminders)) {
    if (!DATE.test(r.date) || String(r.key).startsWith('app|')) continue;
    items.push({ title: line(r.title), via: line(r.via), url: /^https?:\/\/\S+$/.test(r.url || '') ? r.url : '', ...currentDate(r, facts) });
  }
  for (const a of list(data.apps)) {
    const date = OPEN.includes(a.status) ? parseDate(a.deadline, today) : null;
    if (!date) continue;
    const same = list(data.deadlineReminders).some((r) => a.programId && String(r.key).startsWith(`${a.programId}|`) && r.date === date);
    if (!same) items.push({ title: line([a.program, a.university].filter(Boolean).join(', ')), date, note: 'Your own date from My applications.' });
  }
  for (const r of list(data.reminders)) if (DATE.test(r.date)) items.push({ title: line(r.text), date: r.date, note: 'Your own reminder.' });
  return items.map((x) => ({ ...x, days: daysBetween(today, x.date) }))
    .filter((x) => x.title && x.days >= 0 && days.some((d) => x.days <= d && d < x.days + gap))
    .sort((a, b) => a.days - b.days);
}

const left = (n) => (n === 0 ? 'today' : n === 1 ? 'tomorrow' : `in ${n} days`);

export function email(items) {
  const [first] = items;
  const subject = items.length === 1 ? `${left(first.days).replace(/^./, (c) => c.toUpperCase())}: ${line(first.title, 90)}` : `${items.length} deadlines coming up, the first ${left(first.days)}`;
  const text = `${items.map((x) => [
    `${x.title}`, `${longDate(x.date)} (${left(x.days)})`, x.via && `Apply through: ${viaLabel(x.via) || x.via}`, x.note, x.url,
  ].filter(Boolean).join('\n')).join('\n\n')}

Dates can change, so confirm each one on the official page before you rely on it.
Your deadlines: ${SITE}/#/deadlines

You get this email because you turned on reminder emails on BD2Germany.
Turn them off: ${SITE}/#/account
`;
  return { subject, text };
}
