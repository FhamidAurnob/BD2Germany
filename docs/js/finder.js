// #/finder: students enter their background and see which programmes' stated requirements they meet.
import { factsFor, SUBJECTS, DETAILS_INFO, isPrivate, viaLabel, nextDates, daysBetween, iso, upcomingIntakes } from './facts.js';
import { AREAS, findPrograms } from './finder-logic.js';
import { convertGrade } from './logic.js';

const SCALES = {
  cgpa4: { label: 'CGPA out of 4.00', max: 4, min: 2 },
  cgpa5: { label: 'GPA out of 5.00', max: 5, min: 2 },
  percent: { label: 'Percentage', max: 100, min: 40 },
  german: { label: 'German grade (1.0 to 4.0)' },
};
const PAGE = 24;
const number = (v) => { const n = parseFloat(String(v ?? '').replace(',', '.')); return Number.isFinite(n) ? n : null; };

export const longDate = (s) => new Date(`${s}T12:00:00`).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });
export const inDays = (n) => (n === 0 ? 'today' : n === 1 ? 'tomorrow' : `in ${n} days`);

/** Where a fact comes from, in the same words everywhere. */
export function statusTag(f, esc) {
  if (f.status === 'verified') return `<span class="tag green">✓ Checked ${esc(longDate(f.lastChecked))}</span>`;
  if (f.status === 'estimate') return '<span class="tag gold">Unchecked estimate</span>';
  return '<span class="tag">Details not checked</span>';
}

export function tuitionText(f, euro) {
  if (f.tuitionPerSemester === 0) return 'No tuition';
  if (f.tuitionPerSemester != null) return `${euro(f.tuitionPerSemester)} per semester`;
  if (f.tuitionMin != null) return `From ${euro(f.tuitionMin)} per semester`;
  return 'Not known';
}

export function finderView({ data, esc, hero, store, euro, safeUrl }) {
  const saved = store.get('finder', {});
  const vpd = store.get('vpd', {});
  const scaleFromVpd = +vpd.max === 100 ? 'percent' : +vpd.max === 5 ? 'cgpa5' : 'cgpa4';
  const st = {
    scale: scaleFromVpd, grade: vpd.grade || '', pass: vpd.min || '', degree: 'Master', subject: '', test: 'ielts', score: '',
    credits: store.get('ects', {}).total || '160', areas: {}, intake: '', uniType: '', maxTuition: '', checkedOnly: true, ...saved,
  };
  const today = iso(new Date());
  const intakes = [...new Set(upcomingIntakes(today, 2).map((x) => x.semester))];
  const opt = (value, label, current) => `<option value="${esc(value)}" ${value === current ? 'selected' : ''}>${esc(label)}</option>`;

  return {
    html: hero({ eyebrow: 'Programme finder', title: 'Which programmes fit you?', text: 'Enter your background once. We compare it with the requirements each university states on its own page, and tell you what is missing or still unknown.' }) +
      `<div class="wrap stack planner">
        <form class="card reveal stack" id="finder">
          <h2>Your background</h2>
          <div class="pl-form">
            <div class="field"><label for="f-degree">I want to study a</label><select class="input" id="f-degree" name="degree">${opt('Master', "Master's", st.degree)}${opt('Bachelor', "Bachelor's", st.degree)}</select></div>
            <div class="field"><label for="f-subject">Subject area</label><select class="input" id="f-subject" name="subject"><option value="">All subjects</option>${SUBJECTS.map((s) => opt(s.id, s.label, st.subject)).join('')}</select></div>
            <div class="field"><label for="f-scale">Grading system</label><select class="input" id="f-scale" name="scale">${Object.entries(SCALES).map(([id, s]) => opt(id, s.label, st.scale)).join('')}</select></div>
            <div class="field"><label for="f-grade">Your result</label><input class="input" id="f-grade" name="grade" inputmode="decimal" placeholder="e.g. 3.45" value="${esc(st.grade)}"></div>
            <div class="field" id="passField"><label for="f-pass">Lowest passing grade</label><input class="input" id="f-pass" name="pass" inputmode="decimal" value="${esc(st.pass)}"></div>
            <div class="field"><label for="f-test">English test</label><select class="input" id="f-test" name="test">${opt('ielts', 'IELTS Academic', st.test)}${opt('toefl', 'TOEFL iBT (0 to 120)', st.test)}${opt('none', 'No test yet', st.test)}</select></div>
            <div class="field" id="scoreField"><label for="f-score">Score</label><input class="input" id="f-score" name="score" inputmode="decimal" placeholder="e.g. 6.5" value="${esc(st.score)}"></div>
            <div class="field"><label for="f-credits">Total credits of your bachelor's</label><input class="input" id="f-credits" name="credits" inputmode="decimal" value="${esc(st.credits)}"></div>
          </div>
          <p class="muted small" id="gradeNote" aria-live="polite"></p>
          <details ${Object.values(st.areas).some(Boolean) ? 'open' : ''}><summary>Add credits by subject to check ECTS requirements</summary>
            <p class="muted small">Enter the credits from your transcript. Germany counts your whole bachelor's as 180 ECTS, so we convert them for you.</p>
            <div class="pl-form">${AREAS.map((a) => `<div class="field"><label for="a-${a.id}">${a.label}</label><input class="input" id="a-${a.id}" data-area="${a.id}" inputmode="decimal" placeholder="credits" value="${esc(st.areas[a.id] || '')}"></div>`).join('')}</div>
          </details>
          <h2>Filters</h2>
          <div class="pl-form">
            <div class="field"><label for="f-intake">Semester</label><select class="input" id="f-intake" name="intake"><option value="">Winter or summer</option>${intakes.map((s) => opt(s, `${s} semester`, st.intake)).join('')}</select></div>
            <div class="field"><label for="f-type">University</label><select class="input" id="f-type" name="uniType"><option value="">Public or private</option>${opt('public', 'Public', st.uniType)}${opt('private', 'Private', st.uniType)}</select></div>
            <div class="field"><label for="f-tuition">Tuition per semester</label><select class="input" id="f-tuition" name="maxTuition"><option value="">Any amount</option>${opt('0', 'No tuition', st.maxTuition)}${opt('500', 'Up to €500', st.maxTuition)}${opt('1500', 'Up to €1,500', st.maxTuition)}${opt('5000', 'Up to €5,000', st.maxTuition)}</select></div>
            <label class="toggle">Only checked programmes <input type="checkbox" name="checkedOnly" ${st.checkedOnly ? 'checked' : ''}></label>
          </div>
        </form>
        <div class="pl-summary" id="summary" aria-live="polite"></div>
        <div class="grid cols-2" id="results"></div>
        <div style="text-align:center"><button class="btn secondary" id="more" hidden>Show more</button></div>
        <div class="notice reveal"><div><b>A match is not an offer.</b> ${esc(DETAILS_INFO.note)} We have checked ${DETAILS_INFO.count} programmes so far.</div></div>
      </div>`,
    mount(root) {
      const $ = (s) => root.querySelector(s);
      const form = $('#finder');
      let shown = PAGE;
      let results = [];

      const germanGrade = () => {
        const g = number(st.grade);
        if (g == null) return { grade: null, note: 'Add your result to compare it with minimum grades.' };
        if (st.scale === 'german') return g >= 1 && g <= 4 ? { grade: g, note: '' } : { grade: null, note: 'A German grade is between 1.0 and 4.0.' };
        const s = SCALES[st.scale];
        const r = convertGrade(g, s.max, number(st.pass) ?? s.min);
        return r.error ? { grade: null, note: `${r.error}.` } : { grade: r.truncated, note: `Your result is about ${r.truncated.toFixed(1)} on the German scale, where 1.0 is best.` };
      };

      const card = ({ p, f, checks, verdict }) => {
        const next = f.deadlines.filter((d) => !d.label && (!st.intake || d.semester === st.intake)).map((d) => nextDates(d, today)).sort((a, b) => a.closes.localeCompare(b.closes))[0];
        const label = { fits: 'Meets what we could compare', gap: 'Something is missing', unknown: f.status === 'verified' ? 'Check the points below' : 'Not enough checked data' }[verdict];
        const icon = { ok: '✓', no: '✕', ask: '?' };
        const word = { ok: 'Met', no: 'Missing', ask: 'Check yourself' };
        return `<article class="card pl-card">
          <div class="pl-verdict ${verdict}">${label}</div>
          <h3><a href="#/program/${encodeURIComponent(p.id)}">${esc(f.currentName || p.name)}</a></h3>
          <div class="muted small">${esc(p.university)}, ${esc(p.city)}</div>
          <dl class="pl-facts">
            <div><dt>Apply by</dt><dd>${next ? `${longDate(next.closes)} <span class="muted small">${inDays(daysBetween(today, next.closes))}, for ${next.semester.toLowerCase()} ${next.startYear}${next.confirmed ? '' : ', expected'}</span>` : 'Not known'}</dd></div>
            <div><dt>Tuition</dt><dd>${tuitionText(f, euro)}</dd></div>
            <div><dt>Semester fee</dt><dd>${f.semesterContribution != null ? `About ${euro(f.semesterContribution)}` : 'Not known'}</dd></div>
            <div><dt>Apply through</dt><dd>${viaLabel(f.applyVia) || 'Not known'}</dd></div>
          </dl>
          ${checks.length ? `<ul class="pl-checks">${checks.map((c) => `<li class="${c.state}"><span aria-hidden="true">${icon[c.state]}</span><span><span class="sr-only">${word[c.state]}: </span><b>${c.label}.</b> ${esc(c.text)}</span></li>`).join('')}</ul>` : ''}
          ${f.background && f.status === 'verified' ? `<p class="small"><b>Background.</b> ${esc(f.background)}</p>` : ''}
          ${f.note ? `<p class="small muted">${esc(f.note)}</p>` : ''}
          <div class="row pl-foot">${statusTag(f, esc)}${isPrivate(p) ? '<span class="tag">Private</span>' : ''}<span class="grow"></span>
            ${safeUrl(f.source || p.website) ? `<a class="small" href="${esc(safeUrl(f.source || p.website))}" target="_blank" rel="noopener">${f.source ? 'Official source' : 'Programme link'} ↗</a>` : ''}</div>
        </article>`;
      };

      const draw = () => {
        $('#results').innerHTML = results.slice(0, shown).map(card).join('') ||
          `<div class="card empty" style="grid-column:1/-1">No programme matches these filters. ${st.checkedOnly ? 'Turn off "Only checked programmes" to see the rest of the list.' : 'Try another subject or remove a filter.'}</div>`;
        $('#more').hidden = results.length <= shown;
      };

      const run = () => {
        store.set('finder', st);
        $('#passField').hidden = st.scale === 'german';
        $('#scoreField').hidden = st.test === 'none';
        $('#f-pass').placeholder = String(SCALES[st.scale].min ?? '');
        const g = germanGrade();
        $('#gradeNote').textContent = g.note;
        const credits = Object.fromEntries(Object.entries(st.areas).map(([k, v]) => [k, number(v)]).filter(([, v]) => v != null));
        const student = { germanGrade: g.grade, test: st.test, score: number(st.score), totalCredits: number(st.credits), credits };
        const all = findPrograms(data.programs, factsFor, student, {
          degree: st.degree, subject: SUBJECTS.find((s) => s.id === st.subject)?.match, intake: st.intake, uniType: st.uniType,
          maxTuition: st.maxTuition === '' ? null : +st.maxTuition,
        });
        const checked = all.filter((r) => r.f.status === 'verified');
        results = st.checkedOnly ? checked : all;
        shown = PAGE;
        const count = (v) => checked.filter((r) => r.verdict === v).length;
        $('#summary').innerHTML = `<div><b>${count('fits')}</b><span>meet what we could compare</span></div><div><b>${count('gap')}</b><span>have something missing</span></div><div><b>${count('unknown')}</b><span>you need to check</span></div><div><b>${all.length - checked.length}</b><span>more without checked details</span></div>`;
        draw();
      };

      let timer;
      const read = (e) => {
        const el = e.target;
        if (el.dataset.area) st.areas = { ...st.areas, [el.dataset.area]: el.value };
        else if (el.name === 'scale') { st.scale = el.value; st.pass = ''; $('#f-pass').value = ''; } else if (el.name) st[el.name] = el.type === 'checkbox' ? el.checked : el.value;
        clearTimeout(timer);
        timer = setTimeout(run, e.type === 'input' && el.tagName === 'INPUT' ? 200 : 0);
      };
      form.addEventListener('input', read);
      form.addEventListener('submit', (e) => { e.preventDefault(); run(); });
      $('#more').addEventListener('click', () => { shown += PAGE; draw(); });
      run();
      return () => clearTimeout(timer);
    },
  };
}
