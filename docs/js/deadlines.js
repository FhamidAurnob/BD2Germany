// #/deadlines: upcoming application deadlines with countdown, month calendar and reminders.
import { factsFor, nextDates, datesFor, daysBetween, addDays, iso, isSourced, upcomingIntakes, parseDate, viaLabel, SUBJECTS } from './facts.js';
import { longDate, inDays } from './finder.js';
import { emptyState, esc, hero, icon, store, toast } from './ui.js';
import { daadCredit, fromDaad, statusTag } from './cards.js';
import { REMINDER_EMAILS } from './firebase-config.js';
import { calendarFile, dueReminders, listReminders, toggleReminder } from './reminders.js';

const PAGE = 30;
const intakeId = (i) => `${i.semester}-${i.year}`;
const intakeName = (semester, year) => `${semester} ${year}`;
// uni-assist asks for documents early: checking takes 4 to 6 weeks and it advises 8 weeks before the deadline.
const UNI_ASSIST_LEAD = 56;

export function deadlinesView({ data }) {
  const today = iso(new Date());
  const intakes = upcomingIntakes(today, 3);
  const f = { intake: '', via: '', degree: '', subject: '', mine: false, estimates: false, ...store.get('deadlineFilters', {}) };
  if (f.intake && !intakes.some((i) => intakeId(i) === f.intake)) f.intake = '';
  const opt = (value, label, current) => `<option value="${esc(value)}" ${value === current ? 'selected' : ''}>${esc(label)}</option>`;

  return {
    html: hero({ title: 'Never miss an application deadline', text: 'Opening dates, closing dates and countdowns for non-EU applicants, read from official pages.' }) +
      `<div class="wrap stack planner">
        <div class="card"><div class="pl-form">
          <div class="field"><label for="d-intake">Start semester</label><select class="input" id="d-intake" data-f="intake"><option value="">All upcoming</option>${intakes.map((i) => opt(intakeId(i), intakeName(i.semester, i.year), f.intake)).join('')}</select></div>
          <div class="field"><label for="d-via">Deadline type</label><select class="input" id="d-via" data-f="via"><option value="">All types</option>${opt('uni-assist', 'uni-assist deadline', f.via)}${opt('direct', 'Direct application deadline', f.via)}</select></div>
          <div class="field"><label for="d-degree">Degree</label><select class="input" id="d-degree" data-f="degree"><option value="">All degrees</option>${opt('Master', "Master's", f.degree)}${opt('Bachelor', "Bachelor's", f.degree)}</select></div>
          <div class="field"><label for="d-subject">Subject area</label><select class="input" id="d-subject" data-f="subject"><option value="">All subjects</option>${SUBJECTS.map((s) => opt(s.id, s.label, f.subject)).join('')}</select></div>
          <label class="toggle">Only saved and my applications <input type="checkbox" data-f="mine" ${f.mine ? 'checked' : ''}></label>
          <label class="toggle">Include unchecked estimates <input type="checkbox" data-f="estimates" ${f.estimates ? 'checked' : ''}></label>
        </div></div>
        <div id="due"></div>
        <div class="pl-split">
          <div class="card pl-cal"><div class="row pl-calhead"><button class="btn ghost small" id="prev" aria-label="Previous month">${icon('arrow-left')}</button><b id="month" class="grow" aria-live="polite"></b><button class="btn ghost small" id="next" aria-label="Next month">${icon('arrow-right')}</button></div>
            <div id="cal"></div><p class="muted small" id="calNote"></p></div>
          <div class="card stack"><h2>Reminders</h2><p id="remCount" class="small"></p>
            <button class="btn" id="ics">Add my reminders to a calendar</button>
            <p class="muted small">The calendar file works with Google Calendar, Apple Calendar and Outlook, and alerts you 30, 14, 7 and 1 days before each date. ${REMINDER_EMAILS ? 'For reminders by email, <a href="#/account">sign in and turn them on</a>.' : 'This website can only remind you while you have it open.'}</p></div>
        </div>
        <div class="row"><div class="result-count grow" id="count" aria-live="polite"></div><button class="btn ghost small" id="clearDay" hidden>Show all dates</button></div>
        <div class="stack" id="list"></div>
        <div style="text-align:center"><button class="btn secondary" id="more" hidden>Show more</button></div>
        <div class="notice"><div><b>Confirm every date before you rely on it.</b> "Expected" means the university publishes this date every year but has not named your intake. For uni-assist, send your documents about 8 weeks before the deadline, because checking usually takes 4 to 6 weeks. Programmes whose dates we don't know yet are not listed here; the <a href="#/finder">programme finder</a> shows them all.</div></div>
      </div>`,
    mount(root) {
      const $ = (s) => root.querySelector(s);
      let day = null, shown = PAGE, items = [];
      let month = today.slice(0, 7);

      const build = () => {
        const apps = store.get('apps', []);
        const mine = new Set([...store.get('saved', []), ...apps.map((a) => a.programId).filter(Boolean)]);
        const match = SUBJECTS.find((s) => s.id === f.subject)?.match;
        const re = match ? new RegExp(match) : null;
        const out = [];
        for (const p of data.programs) {
          const x = factsFor(p);
          if (!x.deadlines.length || x.discontinued) continue;
          if (!isSourced(x) && !f.estimates) continue;
          if (f.degree && p.degree !== f.degree) continue;
          if (f.mine && !mine.has(p.id)) continue;
          const name = x.currentName || p.name;
          if (re && !re.test(`${p.field} ${name}`.toLowerCase())) continue;
          for (const d of x.deadlines) {
            if (f.via && d.via !== f.via) continue;
            let r;
            if (f.intake) {
              const [semester, year] = f.intake.split('-');
              if (d.semester !== semester) continue;
              r = datesFor(d, +year);
              if (r.closes < today) continue;
            } else r = nextDates(d, today);
            out.push({ ...r, key: `${p.id}|${r.semester}${r.startYear}|${r.closes}`, id: p.id, name, university: p.university, city: p.city, f: x, url: x.source || p.website, daad: fromDaad(p) });
          }
        }
        // Dates the student typed in My applications.
        if (!f.degree && !f.subject && !f.via) for (const a of apps) {
          if (['Applied', 'Admitted', 'Rejected'].includes(a.status)) continue;
          const date = parseDate(a.deadline, today);
          if (!date || date < today || out.some((o) => o.id === a.programId && o.closes === date)) continue;
          if (f.intake && a.intake !== f.intake.split('-')[0]) continue;
          out.push({ key: `app|${a.id}|${date}`, id: a.programId, name: a.program || a.university, university: a.university, semester: a.intake, closes: date, opens: null, own: true });
        }
        return out.sort((a, b) => a.closes.localeCompare(b.closes) || a.name.localeCompare(b.name));
      };

      const row = (r) => {
        const left = daysBetween(today, r.closes);
        const wait = r.opens && r.opens > today ? daysBetween(today, r.opens) : null;
        const on = listReminders(store).some((x) => x.key === r.key);
        const lead = r.via === 'uni-assist' ? addDays(r.closes, -UNI_ASSIST_LEAD) : null;
        return `<article class="card pl-row">
          <div class="pl-count ${left <= 14 ? 'hot' : left <= 45 ? 'warm' : ''}"><b>${left}</b><span>day${left === 1 ? '' : 's'} left</span></div>
          <div class="pl-main">
            <h3>${r.id ? `<a href="#/program/${encodeURIComponent(r.id)}">${esc(r.name)}</a>` : esc(r.name)}</h3>
            <div class="muted small">${esc(r.university)}${r.city ? `, ${esc(r.city)}` : ''}</div>
            <div class="pl-dates">
              <span><small>Opens</small><b>${r.opens ? longDate(r.opens) : 'Not known'}</b></span>
              <span><small>${r.label ? esc(r.label) : r.via === 'uni-assist' ? 'uni-assist deadline' : r.via === 'direct' ? 'Direct application deadline' : 'Closes'}</small><b>${longDate(r.closes)}</b></span>
              <span><small>For</small><b>${r.startYear ? intakeName(r.semester, r.startYear) : esc(r.semester || '')}</b></span>
            </div>
            <div class="row pl-tags">
              ${r.own ? '<span class="tag">Your own date</span>' : `<span class="tag ${wait != null ? '' : 'green'}">${wait != null ? `Opens ${inDays(wait)}` : r.opens ? 'Open now' : 'Opening date not stated'}</span>${isSourced(r.f) ? `<span class="tag ${r.confirmed ? 'green' : 'gold'}">${r.confirmed ? 'Named for this intake' : 'Expected'}</span>` : ''}${statusTag(r.f)}`}
              ${lead && left <= 120 ? `<span class="small muted">${lead >= today ? `Send documents to uni-assist by about ${longDate(lead)}` : 'Send documents to uni-assist now'}</span>` : ''}
              ${r.f?.applyVia === 'vpd' ? '<span class="small muted">Request your VPD from uni-assist about 8 weeks earlier</span>' : ''}
            </div>
            ${r.daad ? `<p class="source">Source: ${daadCredit}</p>` : ''}
          </div>
          <button class="btn ${on ? '' : 'secondary'} small" data-remind="${esc(r.key)}" aria-pressed="${on}">${on ? 'Reminder on' : 'Remind me'}</button>
        </article>`;
      };

      const drawCalendar = () => {
        const [y, m] = month.split('-').map(Number);
        const first = (new Date(y, m - 1, 1).getDay() + 6) % 7; // weeks start on Monday
        const count = new Date(y, m, 0).getDate();
        const by = {};
        for (const r of items) if (r.closes.startsWith(month)) (by[r.closes] ||= []).push(r);
        $('#month').textContent = new Date(y, m - 1, 1).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' });
        $('#prev').disabled = month <= today.slice(0, 7);
        const cells = [...Array(first).fill('<span></span>')];
        for (let d = 1; d <= count; d++) {
          const date = `${month}-${String(d).padStart(2, '0')}`;
          const n = by[date]?.length;
          const cls = `${date === today ? 'today' : ''} ${date === day ? 'on' : ''}`;
          cells.push(n ? `<button class="has ${cls}" data-day="${date}" aria-pressed="${date === day}" aria-label="${longDate(date)}, ${n} deadline${n > 1 ? 's' : ''}">${d}<i>${n}</i></button>` : `<span class="${cls}">${d}</span>`);
        }
        $('#cal').innerHTML = `<div class="pl-grid head">${['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'].map((x) => `<span>${x}</span>`).join('')}</div><div class="pl-grid">${cells.join('')}</div>`;
        const total = Object.values(by).reduce((s, x) => s + x.length, 0);
        $('#calNote').textContent = total ? `${total} deadline${total > 1 ? 's' : ''} this month. Choose a marked day to see them.` : 'No deadlines this month.';
      };

      const drawReminders = () => {
        const list = listReminders(store).filter((r) => r.date >= today);
        $('#remCount').textContent = list.length ? `${list.length} reminder${list.length > 1 ? 's' : ''} set. Next: ${[...list].sort((a, b) => a.date.localeCompare(b.date))[0].title}.` : 'No reminders yet. Choose "Remind me" on a deadline below.';
        $('#ics').disabled = !list.length;
        const due = dueReminders(store, today);
        $('#due').innerHTML = due.length ? `<div class="notice"><div><b>Coming up:</b> ${due.map((r) => `${esc(r.title)} closes ${inDays(r.days)}`).join('; ')}.</div></div>` : '';
      };

      const drawList = () => {
        const list = day ? items.filter((r) => r.closes === day) : items;
        $('#count').textContent = `${list.length} deadline${list.length === 1 ? '' : 's'}${day ? ` on ${longDate(day)}` : ''}`;
        $('#clearDay').hidden = !day;
        let head = '';
        $('#list').innerHTML = list.slice(0, shown).map((r) => {
          const h = new Date(`${r.closes}T12:00:00`).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' });
          const title = h === head ? '' : `<h2 class="pl-month">${h}</h2>`;
          head = h;
          return title + row(r);
        }).join('') || emptyState('calendar', `No upcoming deadlines match.${f.estimates ? '' : ' Unchecked estimates are hidden.'}`);
        $('#more').hidden = list.length <= shown;
      };
      const refresh = () => {
        items = build(); day = null; shown = PAGE;
        month = (items[0]?.closes || today).slice(0, 7);
        drawCalendar(); drawList();
      };

      root.addEventListener('change', (e) => {
        const k = e.target.dataset.f; if (!k) return;
        f[k] = e.target.type === 'checkbox' ? e.target.checked : e.target.value;
        store.set('deadlineFilters', f);
        refresh();
      });
      root.addEventListener('click', (e) => {
        const d = e.target.closest('[data-day]');
        if (d) { day = day === d.dataset.day ? null : d.dataset.day; shown = PAGE; drawCalendar(); drawList(); return; }
        const b = e.target.closest('[data-remind]');
        if (!b) return;
        const r = items.find((x) => x.key === b.dataset.remind);
        const on = toggleReminder(store, { key: r.key, title: `${r.name}, ${r.university}`, date: r.closes, via: viaLabel(r.via), url: r.url || '', expected: !r.own && !r.confirmed });
        b.textContent = on ? 'Reminder on' : 'Remind me';
        b.setAttribute('aria-pressed', on);
        b.classList.toggle('secondary', !on);
        toast(on ? 'Reminder set. Add it to your calendar to be alerted.' : 'Reminder removed');
        drawReminders();
      });
      const shift = (n) => { const [y, m] = month.split('-').map(Number); month = iso(new Date(y, m - 1 + n, 1)).slice(0, 7); drawCalendar(); };
      $('#prev').addEventListener('click', () => shift(-1));
      $('#next').addEventListener('click', () => shift(1));
      $('#clearDay').addEventListener('click', () => { day = null; drawCalendar(); drawList(); });
      $('#more').addEventListener('click', () => { shown += PAGE; drawList(); });
      $('#ics').addEventListener('click', () => {
        const url = URL.createObjectURL(new Blob([calendarFile(listReminders(store).filter((r) => r.date >= today))], { type: 'text/calendar;charset=utf-8' }));
        const a = Object.assign(document.createElement('a'), { href: url, download: 'bd2germany-deadlines.ics' });
        a.click();
        setTimeout(() => URL.revokeObjectURL(url), 10000);
      });
      refresh();
      drawReminders();
    },
  };
}
