// Homepage: search, next deadlines, what the site covers and the route to Germany.
import { $, esc, icon, plural } from './ui.js';
import { daadCredit } from './cards.js';
import { daysLabel, formatDate, programDeadlines, urgency } from './dates.js';
import { factsFor, isSourced } from './facts.js';
import { journeyLine } from './journey.js';

// One row per date and intake, so a day shared by many programmes doesn't fill the board.
function boardRows(programs, size = 5) {
  const groups = new Map();
  for (const d of programs.flatMap((p) => programDeadlines(p)).filter((d) => !d.estimate)) {
    const key = `${d.date.getTime()}-${d.intake}`;
    groups.has(key) ? groups.get(key).push(d) : groups.set(key, [d]);
  }
  return [...groups.values()].sort((a, b) => a[0].days - b[0].days).slice(0, size);
}

function board(programs) {
  const rows = boardRows(programs);
  if (!rows.length) return '';
  return `<section class="board" aria-labelledby="boardTitle">
    <div class="board-head"><h2 id="boardTitle">Next deadlines</h2><span>${formatDate(new Date())}</span></div>
    <ol>${rows.map((g, i) => {
      const d = g[0];
      return `<li style="--i:${i}"><a href="#/program/${encodeURIComponent(d.program.id)}">
        <time>${formatDate(d.date, false)}</time>
        <span class="to"><b>${esc(d.program.name)}</b><small>${esc(d.program.university)}, ${d.semester}${g.length > 1 ? ` (+${g.length - 1} more)` : ''}</small></span>
        <span class="in ${urgency(d.days)}">${daysLabel(d.days)}</span></a></li>`;
    }).join('')}</ol>
    <p>For non-EU applicants. Confirm each date on the university's page. <a href="#/deadlines">See all deadlines</a></p>
  </section>`;
}

const topFields = (programs, size = 8) => {
  const n = new Map();
  programs.forEach((p) => n.set(p.field, (n.get(p.field) || 0) + 1));
  return [...n].sort((a, b) => b[1] - a[1]).slice(0, size);
};

export function homeView({ data, guides, apkCard }) {
  const { programs, universities } = data;
  // Only dates read from an official page count here, never our unchecked starter values.
  const withDeadline = programs.map(factsFor).filter((f) => isSourced(f) && !f.discontinued && f.deadlines.length).length;
  const fields = topFields(programs);
  const most = fields[0]?.[1] || 1;
  const cities = new Set(universities.map((u) => u.city).filter(Boolean)).size;
  const updated = (key) => (data.updated[key] ? `Updated ${formatDate(new Date(`${data.updated[key]}T00:00`))}` : 'Update date not recorded');
  const stat = (href, n, label, note) => `<a href="${href}"><b>${n.toLocaleString('en-US')}</b><span>${label}</span><small>${note}</small></a>`;
  return {
    html: `<section class="home-hero"><div class="home-hero-in">
      <div class="home-search">
        <h1>From Bangladesh to a German university</h1>
        <p>Search programmes, check your grade and follow every step to your visa. Free for every subject.</p>
        <form id="homeSearch" role="search">
          <label class="sr" for="hq">Search programmes, universities or cities</label>
          ${icon('search')}<input id="hq" name="q" type="search" placeholder="Subject, university or city" autocomplete="off" enterkeyhint="search">
          <button class="btn accent">Search</button>
        </form>
        <div class="quick"><a href="#/programs?degree=Master">Master's</a><a href="#/programs?degree=Bachelor">Bachelor's</a><a href="#/programs?intake=Winter">Winter intake</a><a href="#/programs?intake=Summer">Summer intake</a></div>
      </div>
      ${board(programs)}
    </div></section>
    <div class="wrap home">
      <section class="stat-strip" aria-label="What is on this site">
        ${stat('#/programs', programs.length, 'programmes', updated('programs'))}
        ${stat('#/programs', withDeadline, 'with checked deadlines', 'Read from official university pages')}
        ${stat('#/universities', universities.length, 'universities', updated('universities'))}
        ${stat('#/map', cities, 'cities', 'Each with a university on our list')}
      </section>
      <section><h2>Your route to Germany</h2>${journeyLine(guides)}</section>
      <div class="split">
        <section class="card"><h2>Most common subjects</h2>
          <ul class="bars">${fields.map(([f, n]) => `<li><a href="#/programs?field=${encodeURIComponent(f)}"><span>${esc(f)}</span><i style="--w:${(n / most) * 100}%"></i><b>${n}</b></a></li>`).join('')}</ul>
          <p class="source">Programme source: mostly ${daadCredit}</p>
          <a href="#/programs">See all ${plural(data.fields.length, 'subject')}</a></section>
        <section class="card"><h2>Tools for today</h2><ul class="links">
          ${[['#/assistant', 'bot', 'Study assistant', 'Ask about admission and visas, or get feedback on your CV'],
            ['#/chances', 'chart-line', 'Admission chances', 'Compare your profile with master\'s programmes'],
            ['#/finder', 'compass', 'Programme finder', 'See which programmes fit your grades'],
            ['#/deadlines', 'calendar-clock', 'Deadline tracker', 'Countdown, calendar and reminders'],
            ['#/ects', 'scale', 'ECTS matcher', 'Turn your credits into ECTS'],
            ['#/costs', 'wallet', 'Cost calculator', 'Your full Germany budget in taka and euros'],
            ['#/translator', 'languages', 'Translator', 'German to English or Bangla by text, voice or camera'],
            ['#/phrases', 'messages-square', 'German phrases', 'Everyday German with pronunciation'],
            ['#/guides', 'book-open', 'Guides', 'uni-assist, blocked account, visa and arrival']]
            .map(([h, ic, t, d]) => `<li><a href="${h}">${icon(ic)}<span><b>${t}</b><small>${d}</small></span>${icon('chevron-right')}</a></li>`).join('')}
        </ul></section>
      </div>
      ${apkCard()}
    </div>`,
    mount(root) {
      $('#homeSearch', root).addEventListener('submit', (e) => {
        e.preventDefault();
        location.hash = `#/programs?q=${encodeURIComponent(e.target.q.value.trim())}`;
      });
    },
  };
}
