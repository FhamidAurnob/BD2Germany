// Deadline reminders kept in this browser, and calendar files that remind students outside it.
import { addDays, daysBetween } from './facts.js';

export const REMIND_DAYS = [30, 14, 7, 1];

/** item: { key, title, date, via, url } */
export const listReminders = (store) => store.get('deadlineReminders', []);
export function toggleReminder(store, item) {
  const list = listReminders(store);
  const on = !list.some((r) => r.key === item.key);
  store.set('deadlineReminders', on ? [...list, item] : list.filter((r) => r.key !== item.key));
  return on;
}
/** Reminders that are close enough to mention when the student opens the site. */
export const dueReminders = (store, today) => listReminders(store)
  .map((r) => ({ ...r, days: daysBetween(today, r.date) }))
  .filter((r) => r.days >= 0 && r.days <= REMIND_DAYS[0])
  .sort((a, b) => a.days - b.days);

const text = (s) => String(s || '').replace(/\\/g, '\\\\').replace(/;/g, '\\;').replace(/,/g, '\\,').replace(/\r?\n/g, '\\n');
// Calendar files allow at most 75 bytes per line; longer lines continue after a space.
function fold(line) {
  const bytes = new TextEncoder();
  let out = '', size = 0;
  for (const ch of line) {
    const n = bytes.encode(ch).length;
    if (size + n > 73) { out += '\r\n '; size = 1; }
    out += ch; size += n;
  }
  return out;
}

/** An .ics file with an all-day event per deadline and an alert 30, 14, 7 and 1 days before, at 9:00. */
export function calendarFile(items, now = new Date()) {
  const stamp = now.toISOString().replace(/[-:]/g, '').replace(/\.\d+/, '');
  const lines = ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//BD2Germany//Deadlines//EN', 'CALSCALE:GREGORIAN'];
  for (const r of items) {
    lines.push('BEGIN:VEVENT', `UID:${encodeURIComponent(r.key)}@bd2germany`, `DTSTAMP:${stamp}`,
      `DTSTART;VALUE=DATE:${r.date.replace(/-/g, '')}`, `DTEND;VALUE=DATE:${addDays(r.date, 1).replace(/-/g, '')}`,
      `SUMMARY:${text(`Deadline: ${r.title}`)}`,
      `DESCRIPTION:${text(`${r.via ? `Apply through: ${r.via}\n` : ''}${r.expected ? 'Expected date, not confirmed for this intake. ' : ''}Confirm the date on the official page.${r.url ? `\n${r.url}` : ''}`)}`);
    for (const d of REMIND_DAYS) lines.push('BEGIN:VALARM', 'ACTION:DISPLAY', `DESCRIPTION:${text(`${r.title}: ${d} day${d > 1 ? 's' : ''} left`)}`, `TRIGGER:-P${d - 1}DT15H`, 'END:VALARM');
    lines.push('END:VEVENT');
  }
  return `${[...lines, 'END:VCALENDAR'].map(fold).join('\r\n')}\r\n`;
}
