// Personal dashboard: saved programmes, application progress and reminders.
// Everything comes from `store`, so it follows whatever storage the site uses.
import { $, emptyState, esc, hero, icon, plural, store, toast } from './ui.js';
import { bindSaves, programCard, saved } from './cards.js';
import { daysLabel, daysUntil, formatDate, parseDeadline, programDeadlines, urgency } from './dates.js';
import { keptWhere } from './account.js';
import { REMINDER_EMAILS } from './firebase-config.js';
import { journey } from './journey.js';

const STAGES = ['Shortlisted', 'Preparing', 'Applied', 'Admitted', 'Rejected'];
const today = () => { const d = new Date(); return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`; };

/** Reminders the student wrote, deadlines of open applications, and the next deadline of each saved programme. */
function agenda(data) {
  const apps = store.get('apps', []);
  const tracked = new Set(apps.map((a) => a.programId).filter(Boolean));
  const own = store.get('reminders', []).map((r) => ({ id: r.id, title: r.text, sub: 'Your reminder', date: parseDeadline(r.date) }));
  const fromApps = apps.filter((a) => ['Shortlisted', 'Preparing'].includes(a.status))
    .map((a) => ({ title: a.program, sub: `${a.university}, application deadline`, date: parseDeadline(a.deadline), href: '#/applications' }));
  const ids = saved();
  const fromSaved = data.programs.filter((p) => ids.has(p.id) && !tracked.has(p.id)).flatMap((p) => programDeadlines(p).slice(0, 1))
    .map((d) => ({ title: d.program.name, sub: `${d.program.university}, ${d.semester}`, date: d.date, href: `#/program/${encodeURIComponent(d.program.id)}` }));
  const listed = new Set([...fromApps, ...fromSaved].filter((x) => x.date).map((x) => `${x.title}|${x.date.getTime()}`));
  const fromTracker = store.get('deadlineReminders', []).map((r) => ({ title: r.title, sub: 'Deadline reminder', date: parseDeadline(r.date), href: '#/deadlines' }))
    .filter((x) => x.date && daysUntil(x.date) >= 0 && ![...listed].some((k) => k.endsWith(`|${x.date.getTime()}`) && x.title.startsWith(k.slice(0, k.lastIndexOf('|')))));
  return [...own, ...fromApps, ...fromSaved, ...fromTracker].filter((x) => x.date)
    .map((x) => ({ ...x, days: daysUntil(x.date) })).sort((a, b) => a.days - b.days);
}

export function dashboardView({ data, guides, appSteps }) {
  return {
    html: hero({ title: 'Your dashboard', text: `Your saved programmes, applications and dates. ${keptWhere()}` }) + '<div class="wrap dash" id="dash"></div>',
    mount(root) {
      const box = $('#dash', root);
      const render = () => {
        const apps = store.get('apps', []);
        const ids = saved();
        const savedPrograms = data.programs.filter((p) => ids.has(p.id));
        const items = agenda(data);
        const upcoming = items.filter((x) => x.days >= 0);
        const docs = guides.find((g) => g.id === 'documents')?.checklist || [];
        const ticked = new Set(store.get('checklist', []));
        const docsDone = docs.filter((c) => ticked.has(c.id)).length;
        const grade = store.get('germanGrade', null);
        const profile = store.get('profile', {});
        const next = journey(guides).find((s) => !s.done);
        const count = (s) => apps.filter((a) => a.status === s).length;
        const tile = (href, value, label, note = '') => `<a href="${href}"><b>${value}</b><span>${label}</span><small>${note}</small></a>`;

        box.innerHTML = `
          ${next ? `<a class="next-step" href="${next.href}"><span><small>Next step</small><b>${next.title}</b>${next.text}</span>${icon('arrow-right')}</a>` : ''}
          <section class="stat-strip" aria-label="Summary">
            ${tile('#/programs?saved=1', savedPrograms.length, 'saved programmes')}
            ${tile('#/applications', apps.length, apps.length === 1 ? 'application' : 'applications', apps.length ? `${plural(count('Admitted'), 'offer')} so far` : 'None yet')}
            ${tile('#/guide/documents', `${docsDone}/${docs.length}`, 'documents ready')}
            ${upcoming.length ? tile(upcoming[0].href || '#/dashboard', daysLabel(upcoming[0].days), 'until your next date', esc(upcoming[0].title)) : tile('#/programs', 'None', 'dates coming up', 'Save a programme to see its deadline')}
          </section>
          <div class="split wide-left">
            <section class="card"><div class="card-head"><h2>Application progress</h2><a href="#/applications">Open tracker</a></div>
              ${apps.length ? `<ul class="stages">${STAGES.map((s) => `<li class="${s} ${count(s) ? '' : 'zero'}"><b>${count(s)}</b><span>${s}</span></li>`).join('')}</ul>
                <ul class="app-rows">${[...apps].sort((a, b) => (b.favourite - a.favourite) || (b.createdAt - a.createdAt)).slice(0, 5).map((a) => {
                  const done = a.doneSteps.length;
                  return `<li><div><b>${esc(a.program)}</b><small>${esc(a.university)}</small></div><span class="status ${a.status}">${a.status}</span>
                    <div class="progress" role="img" aria-label="${done} of ${appSteps} steps done"><i style="width:${(done / appSteps) * 100}%"></i></div><small>${done} of ${appSteps} steps</small></li>`;
                }).join('')}</ul>${apps.length > 5 ? `<a href="#/applications">See all ${apps.length}</a>` : ''}`
                : `<div class="empty">${icon('clipboard-list', 'big')}<p>Track each application from shortlist to offer.</p><a class="btn" href="#/applications">Add an application</a></div>`}
            </section>
            <section class="card"><div class="card-head"><h2>Reminders</h2></div>
              ${items.length ? `<ul class="agenda">${items.slice(0, 8).map((x) => `<li><time>${formatDate(x.date, false)}</time><div>${x.href ? `<a href="${x.href}">${esc(x.title)}</a>` : `<b>${esc(x.title)}</b>`}<small>${esc(x.sub)}</small></div>
                <span class="due ${urgency(x.days)}">${daysLabel(x.days)}</span>${x.id ? `<button type="button" class="icon-btn" data-done="${esc(x.id)}" aria-label="Remove reminder ${esc(x.title)}">${icon('x')}</button>` : ''}</li>`).join('')}</ul>`
                : '<p class="muted">Deadlines of your saved programmes and applications appear here. You can also add your own.</p>'}
              <form id="remind" class="remind"><label class="sr" for="rt">Reminder</label><input class="input" id="rt" name="text" required maxlength="120" placeholder="Book IELTS test">
                <label class="sr" for="rd">Date</label><input class="input" id="rd" name="date" type="date" required min="${today()}"><button class="btn secondary">Add reminder</button></form>
              <p class="muted small">Reminders show here when you open the site. ${REMINDER_EMAILS ? 'To get them by email too, <a href="#/account">sign in and turn on reminder emails</a>. The' : "They don't send notifications, but the"} <a href="#/deadlines">deadline tracker</a> can put deadlines in your calendar.</p>
            </section>
          </div>
          <section><div class="card-head"><h2>Saved programmes</h2>${savedPrograms.length > 4 ? `<a href="#/programs?saved=1">See all ${savedPrograms.length}</a>` : ''}</div>
            <div class="grid cols-2">${savedPrograms.length ? savedPrograms.slice(0, 4).map((p) => programCard(p, true)).join('')
              : emptyState('bookmark', 'Tap the bookmark on a programme to keep it here.', '<a class="btn" href="#/programs">Find programmes</a>')}</div></section>
          <section class="card"><h2>Your profile</h2><dl class="facts wide">
            <div><dt>German grade</dt><dd>${grade != null ? esc(grade) : '<a href="#/vpd">Calculate it</a>'}</dd></div>
            <div><dt>IELTS</dt><dd>${profile.ielts ? esc(profile.ielts) : '<a href="#/chances">Add it</a>'}</dd></div>
            <div><dt>Subject match</dt><dd>${profile.ects != null ? `${esc(profile.ects)}%` : '<a href="#/ects">Match your credits</a>'}</dd></div>
          </dl><a href="#/chances">Compare with master's programmes</a></section>`;
      };
      bindSaves(box, render);
      box.addEventListener('submit', (e) => {
        e.preventDefault();
        const text = e.target.text.value.trim();
        if (!text) return;
        store.set('reminders', [...store.get('reminders', []), { id: String(Date.now()), text, date: e.target.date.value }]);
        render(); toast('Reminder added');
      });
      box.addEventListener('click', (e) => {
        const b = e.target.closest('[data-done]'); if (!b) return;
        store.set('reminders', store.get('reminders', []).filter((r) => r.id !== b.dataset.done));
        render(); toast('Reminder removed');
      });
      render();
    },
  };
}
