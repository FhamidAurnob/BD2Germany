import { BACHELOR_ECTS, convertGrade, ectsFactor, ectsMatch, ectsOverall, estimateChance, LEVELS } from './logic.js';
import { GUIDES } from './guides.js';
import { translate, speechSupported, listen, speak, readText, hasVoice } from './translator.js';
import { mapView } from './map.js';
import { costsView } from './costs.js';
import { $, $$, emptyState, esc, euro, hero, hostOf, icon, num, plural, renderPaged, routeParams, safeUrl, skeleton, store, toast } from './ui.js';
import { setDetails, factsFor, isSourced, iso, nextDates, nextMain, viaLabel } from './facts.js';
import { finderView } from './finder.js';
import { deadlinesView } from './deadlines.js';
import { bindSaves, DAAD_URL, daadCredit, fromDaad, hasDetails, programCard, saved, statusTag, toggleSaved, tuitionText } from './cards.js';
import { daysLabel, daysUntil, parseDeadline, formatDate, urgency } from './dates.js';
import { initNav } from './nav.js';
import { homeView } from './home.js';
import { dashboardView } from './dashboard.js';
import { countError, countPage, SITE_CODE, watchErrors } from './usage.js';
import { assistantView } from './assistant.js';
import { accountsOn, accountView, adminView, initAccount, keptWhere, reportView } from './account.js';

const VERSION = '0.6.0-web';
// Always the newest release: .github/workflows/release-apk.yml attaches BD2Germany.apk to each one.
const APK_URL = 'https://github.com/FhamidAurnob/BD2Germany/releases/latest/download/BD2Germany.apk';
const EMBASSY_URL = 'https://dhaka.diplo.de/bd-en/service/2685884-2685884';

const daadCard = (text = 'Looking for more programmes? Search the official DAAD International Programmes database (opens on daad.de).') => `
  <div class="card daad">
    ${icon('globe', 'lead')}
    <div class="grow"><b>DAAD International Programmes</b><p>${text}</p></div>
    <a class="btn secondary" href="${DAAD_URL}" target="_blank" rel="noopener">Open DAAD search ${icon('external-link')}</a>
  </div>`;

const apkButton = (cls = '') => `<a class="btn ${cls}" href="${APK_URL}" target="_blank" rel="noopener">${icon('download')} Download the Android app</a>`;

const apkCard = () => `
  <div class="card apk">
    ${icon('smartphone', 'lead')}
    <div class="grow"><b>Get BD2Germany on Android</b>
      <p>Free APK with the same tools, offline guides and camera translation. The button downloads the newest version: open the file to install it.</p>
      <p class="small apk-note">First time? Android may ask you to allow installs from this source: tap <b>Settings</b>, then turn on <b>Allow from this source</b> for your browser or Files app, then go back and tap <b>Install</b>. The app checks for updates by itself.</p></div>
    ${apkButton()}
  </div>`;

const dataWarning = (note) => `<div class="notice">${icon('triangle-alert')}<div><b>Check before you apply.</b> ${esc(note || 'Programme details are starter estimates compiled for this pilot, not verified data. Deadlines, fees and requirements change every year, so always confirm on the university\'s official page.')}</div></div>`;

// ---------------------------------------------------------------- data
const data = { programs: [], universities: [], phrases: [], notes: {}, updated: {} };
async function loadData() {
  const [p, u, ph, updated, details] = await Promise.all(['programs', 'universities', 'phrases', 'updated', 'program-details'].map((f) => fetch(`data/${f}.json`).then((r) => r.json())));
  setDetails(details);
  // An `updated` date inside a data file wins over updated.json.
  data.updated = { ...updated, ...(p.updated && { programs: p.updated }), ...(u.updated && { universities: u.updated }) };
  data.programs = p.programs;
  data.notes.programs = p.note;
  data.universities = u.universities;
  data.notes.universities = u.note;
  data.phrases = ph.categories;
  data.notes.phrases = ph.note;
  // Link programmes to universities by website domain, as the Android app does.
  for (const uni of data.universities) {
    const hosts = new Set([...(uni.domains || []), hostOf(uni.website)].filter(Boolean));
    uni.programs = data.programs.filter((pr) => hosts.has(hostOf(pr.website)));
  }
  data.fields = [...new Set(data.programs.map((x) => x.field))].sort();
  data.states = [...new Set(data.universities.map((x) => x.state).filter(Boolean))].sort();
  data.uniTypes = [...new Set(data.universities.map((x) => x.type))].sort();
}
const programById = (id) => data.programs.find((p) => p.id === id);
const uniForProgram = (p) => data.universities.find((u) => u.programs.includes(p));

// ---------- Programmes
function programsView() {
  const none = { q: '', degree: '', intake: '', field: '', free: false, saved: false };
  const params = routeParams();
  // A link such as #/programs?q=physics starts a fresh search instead of adding to the last one.
  const f = Object.keys(params).length ? { ...none, ...params, free: params.free === '1', saved: params.saved === '1' } : store.get('programFilters', none);
  return {
    html: hero({ title: 'Programmes for every subject', text: 'Search the starter list by name, university or city, then filter by degree, intake, field and fees.' }) +
      `<div class="wrap stack">
        <div class="search">${icon('search')}<input class="input" id="q" type="search" aria-label="Search programmes" placeholder="Search programmes, universities, cities…" value="${esc(f.q)}" autocomplete="off"></div>
        <div class="card stack filters">
          <div class="chips" id="degree">${['', 'Bachelor', 'Master'].map((d) => `<button class="chip ${f.degree === d ? 'on' : ''}" data-v="${d}">${d || 'All degrees'}</button>`).join('')}</div>
          <div class="chips" id="intake">${['', 'Winter', 'Summer'].map((d) => `<button class="chip ${f.intake === d ? 'on' : ''}" data-v="${d}">${d ? `${icon(d === 'Winter' ? 'snowflake' : 'sun')} ${d} intake` : 'Any intake'}</button>`).join('')}</div>
          <div class="row">
            <select class="input grow" id="field" aria-label="Field of study"><option value="">All fields</option>${data.fields.map((x) => `<option ${f.field === x ? 'selected' : ''}>${esc(x)}</option>`).join('')}</select>
            <label class="toggle">No tuition <input type="checkbox" id="free" ${f.free ? 'checked' : ''}></label>
            <label class="toggle">Saved only <input type="checkbox" id="savedOnly" ${f.saved ? 'checked' : ''}></label>
          </div>
        </div>
        ${dataWarning(data.notes.programs)}
        <p class="source">Most programmes on this list come from ${daadCredit}, the database of the German Academic Exchange Service.</p>
        <div class="result-count" id="count"></div>
        <div class="grid cols-2" id="list"></div>
        ${daadCard()}
      </div>`,
    mount(root) {
      const list = $('#list', root);
      const render = () => {
        store.set('programFilters', f);
        const s = saved();
        const q = f.q.trim().toLowerCase();
        const res = data.programs.filter((p) =>
          (!q || `${p.name} ${p.university} ${p.city} ${p.field} ${p.state}`.toLowerCase().includes(q)) &&
          (!f.degree || p.degree === f.degree) && (!f.intake || factsFor(p).intakes.includes(f.intake)) &&
          (!f.field || p.field === f.field) && (!f.free || tuitionText(p) === 'No tuition') && (!f.saved || s.has(p.id)));
        // Entries with admission details come first; the order is otherwise unchanged.
        res.sort((a, b) => hasDetails(b) - hasDetails(a));
        $('#count', root).textContent = plural(res.length, 'programme');
        renderPaged(list, res, (p) => programCard(p, s.has(p.id)), { empty: emptyState('search', 'No programmes match. Remove a filter, or search the DAAD database below.') });
      };
      $('#q', root).addEventListener('input', (e) => { f.q = e.target.value; render(); });
      for (const id of ['degree', 'intake']) {
        $(`#${id}`, root).addEventListener('click', (e) => {
          const b = e.target.closest('.chip'); if (!b) return;
          f[id] = b.dataset.v;
          $$('.chip', $(`#${id}`, root)).forEach((c) => c.classList.toggle('on', c === b));
          render();
        });
      }
      $('#field', root).addEventListener('change', (e) => { f.field = e.target.value; render(); });
      $('#free', root).addEventListener('change', (e) => { f.free = e.target.checked; render(); });
      $('#savedOnly', root).addEventListener('change', (e) => { f.saved = e.target.checked; render(); });
      bindSaves(list, () => { if (f.saved) render(); });
      render();
    },
  };
}

const saveLabel = (on) => `${icon('bookmark', on ? 'filled' : '')} ${on ? 'Saved' : 'Save'}`;
function programDetailView(id) {
  const p = programById(id);
  if (!p) return notFound();
  const uni = uniForProgram(p);
  const s = saved();
  const f = factsFor(p);
  const today = iso(new Date());
  const day = (d) => formatDate(new Date(`${d}T00:00`));
  const unknown = '<span class="muted">Not known</span>';
  const deadline = (semester) => f.deadlines.filter((d) => d.semester === semester).map((d) => {
    const n = nextDates(d, today);
    const days = daysUntil(new Date(`${n.closes}T00:00`));
    const how = !isSourced(f) ? 'Unchecked estimate' : n.confirmed ? 'Named for this intake' : 'Expected from the yearly date';
    return `<div><small>${esc(d.label || 'Deadline')}, ${semester.toLowerCase()} ${n.startYear}</small><b>${day(n.closes)} <span class="due ${urgency(days)}">${daysLabel(days)}</span></b><div class="muted small">${n.opens ? `Opens ${day(n.opens)}. ` : ''}${how}</div></div>`;
  }).join('') || `<div><small>${semester} deadline</small><b>${unknown}</b></div>`;
  const row = (label, value) => (value == null || value === '' ? '' : `<div><small>${label}</small><b>${value}</b></div>`);
  return {
    html: hero({
      back: '#/programs', title: esc(f.currentName || p.name),
      text: `${uni ? `<a href="#/university/${encodeURIComponent(uni.id)}">${esc(p.university)}</a>` : esc(p.university)} · ${esc(p.city)}, ${esc(p.state)}`,
    }) + `<div class="wrap stack">
      <div class="card">
        <div class="row" style="justify-content:space-between;margin-bottom:16px">
          <div class="chips">${statusTag(f)}${f.intakes.map((x) => `<span class="tag gold">${icon(x === 'Winter' ? 'snowflake' : 'sun')} ${x} intake</span>`).join('')}<span class="tag">${esc(p.language)}</span><span class="tag">${esc(p.uniType)}</span></div>
          <div class="row">
            <button class="btn secondary small" id="save">${saveLabel(s.has(p.id))}</button>
            <button class="btn small" id="track">${icon('plus')} Add to My applications</button>
          </div>
        </div>
        <div class="kv">
          ${f.intakes.map(deadline).join('')}
          ${row('Tuition', tuitionText(p) ?? unknown)}
          ${row('Semester fee', f.semesterContribution != null ? `About ${euro(f.semesterContribution)}` : unknown)}
          ${row('Duration', p.durationSemesters ? `${p.durationSemesters} semesters` : unknown)}${row('ECTS', p.ects || unknown)}
          ${row('English', [f.ieltsMin != null && `IELTS ${f.ieltsMin}`, f.toeflMin != null && `TOEFL iBT ${f.toeflMin}`].filter(Boolean).join(' or ') || (f.englishLevel ? `Level ${esc(f.englishLevel)}` : unknown))}
          ${row('German', esc(p.germanLevel))}
          ${row('Minimum grade', f.minGermanGrade != null ? `${f.minGermanGrade.toFixed(1)} (German scale)` : unknown)}
          ${row('Typical grade', p.competitiveGrade ? `≈ ${p.competitiveGrade.toFixed(1)} (German)` : '')}
          ${row('Apply through', viaLabel(f.applyVia) || unknown)}
          ${f.applicationFee != null ? row('Application fee', f.applicationFee ? euro(f.applicationFee) : 'None') : ''}
        </div>
      </div>
      <div class="card"><h2>${icon('list-checks')}Requirements</h2><p style="margin:0">${esc(f.background) || 'Not known. See the official page.'}</p>
        ${f.ectsRequired.length ? `<ul>${f.ectsRequired.map((r) => `<li>${esc(r.area)}: ${r.ects} ECTS</li>`).join('')}</ul>` : ''}
        ${[f.note, f.tuitionNote].filter(Boolean).map((t) => `<p class="muted">${esc(t)}</p>`).join('')}
        <div class="row" style="margin-top:16px">
          ${safeUrl(f.source || p.website) ? `<a class="btn" href="${esc(safeUrl(f.source || p.website))}" target="_blank" rel="noopener">${fromDaad(p) ? 'Programme page on DAAD' : 'Official programme page'} ${icon('external-link')}</a>` : ''}
          ${p.degree === 'Master' ? '<a class="btn secondary" href="#/chances">Check my chances</a>' : ''}
          <a class="btn secondary" href="#/vpd">Convert my grade</a>
          <a class="btn secondary" href="#/deadlines">Deadlines and reminders</a>
        </div>
        ${accountsOn ? `<p class="small" style="margin:12px 0 0"><a href="#/report/${encodeURIComponent(p.id)}">Report a mistake</a></p>` : ''}</div>
      ${fromDaad(p) ? `<div class="notice info">${icon('info')}<div>Source: ${daadCredit}, German Academic Exchange Service.${f.lastChecked || p.lastChecked ? ` Copied on ${day(f.lastChecked || p.lastChecked)}.` : ''} The DAAD page has the current details.</div></div>` : dataWarning(f.status === 'verified' ? `${f.savedCopy ? "Read from a saved copy of the university's page, not the live one" : `We read the university's own page on ${day(f.lastChecked)}`}. Dates, fees and requirements change every year, so confirm them there.` : '')}
    </div>`,
    mount(root) {
      $('#save', root).addEventListener('click', (e) => { const on = toggleSaved(p.id); e.currentTarget.innerHTML = saveLabel(on); toast(on ? 'Saved to your dashboard' : 'Removed from saved'); });
      $('#track', root).addEventListener('click', () => {
        const apps = store.get('apps', []);
        if (apps.some((a) => a.programId === p.id)) { toast('Already in My applications'); return; }
        // The next deadline decides which intake to plan for. Estimated dates are left out.
        const next = nextMain(f, today);
        const intake = next?.semester || f.intakes[0] || 'Winter';
        apps.push(newApp({ university: p.university, program: p.name, programId: p.id, intake, deadline: next && isSourced(f) ? day(next.closes) : '' }));
        store.set('apps', apps);
        toast('Added to My applications');
      });
    },
  };
}

// ---------- Universities
function universitiesView() {
  const f = { q: '', state: '', type: '', withPrograms: false };
  return {
    html: hero({ title: 'German universities', text: 'Find universities by name, city or state. Those with programmes in this app are marked.' }) +
      `<div class="wrap stack">
        <div class="search">${icon('search')}<input class="input" id="q" type="search" aria-label="Search universities" placeholder="Search by name or city…" autocomplete="off"></div>
        <div class="card row">
          <select class="input grow" id="state" aria-label="State"><option value="">All states</option>${data.states.map((x) => `<option>${esc(x)}</option>`).join('')}</select>
          <select class="input grow" id="type" aria-label="Type of university"><option value="">All types</option>${data.uniTypes.map((x) => `<option>${esc(x)}</option>`).join('')}</select>
          <label class="toggle">With programmes here <input type="checkbox" id="wp"></label>
        </div>
        <div class="result-count" id="count"></div>
        <div class="grid cols-3" id="list"></div>
        <p class="muted small">${esc(data.notes.universities)}</p>
      </div>`,
    mount(root) {
      const render = () => {
        const q = f.q.trim().toLowerCase();
        const res = data.universities.filter((u) => (!q || `${u.name} ${u.city || ''} ${u.state || ''}`.toLowerCase().includes(q)) &&
          (!f.state || u.state === f.state) && (!f.type || u.type === f.type) && (!f.withPrograms || u.programs.length));
        $('#count', root).textContent = `${res.length} universit${res.length === 1 ? 'y' : 'ies'}`;
        renderPaged($('#list', root), res, (u) => `<a class="card lift" href="#/university/${encodeURIComponent(u.id)}">
          <h3>${esc(u.name)}</h3><p class="muted small place">${icon('map-pin')} ${esc([u.city, u.state].filter(Boolean).join(', ') || 'Germany')}</p>
          <div class="row tags"><span class="tag">${esc(u.type)}</span>${u.programs.length ? `<span class="tag green">${plural(u.programs.length, 'programme')}</span>` : ''}</div></a>`,
        { empty: emptyState('university', 'No universities match. Remove a filter or check the spelling.') });
      };
      $('#q', root).addEventListener('input', (e) => { f.q = e.target.value; render(); });
      $('#state', root).addEventListener('change', (e) => { f.state = e.target.value; render(); });
      $('#type', root).addEventListener('change', (e) => { f.type = e.target.value; render(); });
      $('#wp', root).addEventListener('change', (e) => { f.withPrograms = e.target.checked; render(); });
      render();
    },
  };
}

function universityDetailView(id) {
  const u = data.universities.find((x) => x.id === id);
  if (!u) return notFound();
  const s = saved();
  return {
    html: hero({ back: '#/universities', title: esc(u.name), text: `${esc([u.city, u.state].filter(Boolean).join(', ') || 'Germany')}` }) +
      `<div class="wrap stack">
        <div class="card row" style="justify-content:space-between">
          <div><b>Official website</b><div class="muted small">${esc(hostOf(u.website))}</div></div>
          <div class="row" style="gap:8px"><a class="btn secondary" href="#/map/uni/${encodeURIComponent(u.id)}">${icon('map')} On the map</a>
          ${safeUrl(u.website) ? `<a class="btn" href="${esc(safeUrl(u.website))}" target="_blank" rel="noopener">Visit website ${icon('external-link')}</a>` : ''}</div>
        </div>
        ${u.programs.length ? `<h2>Programmes in this app</h2><div class="grid cols-2">${u.programs.map((p) => programCard(p, s.has(p.id))).join('')}</div>`
          : daadCard('This app has no detailed programmes for this university yet. Search its English-taught programmes in the official DAAD database.')}
      </div>`,
    mount(root) {
      return bindSaves(root);
    },
  };
}

// ---------- Tools hub
function toolsView() {
  const tools = [
    { href: '#/vpd', icon: 'calculator', title: 'VPD calculator', text: 'Convert your CGPA to the German grade' },
    { href: '#/ects', icon: 'scale', title: 'ECTS matcher', text: 'Turn your credits into ECTS and check subject fit' },
    { href: '#/chances', icon: 'chart-line', title: 'Admission chances', text: 'A transparent estimate for each master\'s programme' },
    { href: '#/costs', icon: 'wallet', title: 'Cost calculator', text: 'Your full Germany budget in taka and euros' },
  ];
  return {
    html: hero({ title: 'Calculators', text: 'Convert your grade, match your credits, see where you stand and plan your budget. Use them in this order for the best estimate.' }) +
      `<div class="wrap"><div class="grid cols-3">${tools.map((f, i) => `<a class="card tile lift" href="${f.href}">${icon(f.icon, 'lead')}<h3>${i + 1}. ${f.title}</h3><p>${f.text}</p></a>`).join('')}</div></div>`,
  };
}

// ---------- VPD
const PRESETS = [
  { label: 'CGPA out of 4.00', max: '4.00', min: '2.00' },
  { label: 'GPA out of 5.00 (SSC/HSC)', max: '5.00', min: '1.00' },
  { label: 'Percentage', max: '100', min: '40' },
];
function vpdView() {
  const st = store.get('vpd', { grade: '', max: '4.00', min: '2.00' });
  return {
    html: hero({ back: '#/tools', title: 'Convert your grade to the German scale', text: 'uni-assist and most German universities use the modified Bavarian formula. 1.0 is the best German grade and 4.0 the lowest pass.' }) +
      `<div class="wrap grid cols-2 start">
        <div class="card gauge-card">
          <div class="gauge">
            <svg viewBox="0 0 200 120"><path class="track" d="M20 110 A80 80 0 0 1 180 110" fill="none" stroke-width="16" stroke-linecap="round"/>
              <defs><linearGradient id="gg" x1="0" x2="1"><stop offset="0" stop-color="var(--danger)"/><stop offset=".5" stop-color="var(--gold)"/><stop offset="1" stop-color="var(--ok)"/></linearGradient></defs>
              <path class="bar" id="bar" d="M20 110 A80 80 0 0 1 180 110" fill="none" stroke="url(#gg)" stroke-width="16" stroke-linecap="round" pathLength="100" stroke-dasharray="100" stroke-dashoffset="100"/></svg>
            <div class="value"><b id="gv">–</b><span id="gb">Enter your grade</span></div>
          </div>
          <p class="muted small" id="exact" style="text-align:center;margin:0"></p>
        </div>
        <div class="card stack">
          <h2>${icon('calculator')}Your grades</h2>
          <div class="chips" id="presets">${PRESETS.map((p, i) => `<button class="chip" data-i="${i}">${p.label}</button>`).join('')}</div>
          <div class="field"><label for="g">Your CGPA / grade</label><input class="input" id="g" inputmode="decimal" value="${esc(st.grade)}" placeholder="e.g. 3.45"></div>
          <div class="row"><div class="field grow"><label for="mx">Best possible</label><input class="input" id="mx" inputmode="decimal" value="${esc(st.max)}"></div>
            <div class="field grow"><label for="mn">Lowest pass</label><input class="input" id="mn" inputmode="decimal" value="${esc(st.min)}"></div></div>
          <p class="muted small" style="margin:0">Check your transcript for the lowest passing grade. Many Bangladeshi universities use 2.00 on a 4.00 scale, but some differ.</p>
        </div>
        <div class="card" style="grid-column:1/-1">
          <h2>How it's calculated</h2>
          <div class="formula">German grade = 1 + 3 × (Best − Yours) ÷ (Best − Lowest pass)</div>
          <p class="muted" style="margin-bottom:0">uni-assist cuts the result after the first decimal (2.37 becomes 2.3). Your official VPD from uni-assist is what counts; this is a preview. Next: <a href="#/chances">check your chances</a>.</p>
        </div>
      </div>`,
    mount(root) {
      const g = $('#g', root), mx = $('#mx', root), mn = $('#mn', root);
      const update = () => {
        Object.assign(st, { grade: g.value, max: mx.value, min: mn.value });
        store.set('vpd', st);
        $$('#presets .chip', root).forEach((c) => { const p = PRESETS[c.dataset.i]; c.classList.toggle('on', p.max === mx.value && p.min === mn.value); });
        const r = convertGrade(num(g.value), num(mx.value), num(mn.value));
        const bar = $('#bar', root);
        if (r.error) {
          bar.style.strokeDashoffset = 100;
          $('#gv', root).textContent = '–';
          $('#gb', root).textContent = g.value ? r.error : 'Enter your grade';
          $('#exact', root).textContent = '';
          return;
        }
        bar.style.strokeDashoffset = 100 - ((4 - r.truncated) / 3) * 100;
        $('#gv', root).textContent = r.truncated.toFixed(1);
        $('#gb', root).textContent = `${r.band.english} (${r.band.german})`;
        $('#exact', root).textContent = `Exact: ${r.exact.toFixed(3)}`;
        store.set('germanGrade', r.truncated);
      };
      [g, mx, mn].forEach((el) => el.addEventListener('input', update));
      $('#presets', root).addEventListener('click', (e) => { const c = e.target.closest('.chip'); if (!c) return; const p = PRESETS[c.dataset.i]; mx.value = p.max; mn.value = p.min; update(); });
      requestAnimationFrame(update);
    },
  };
}

// ---------- ECTS
const ECTS_TEMPLATES = [
  { name: 'Computer Science', cats: [['Mathematics', 30], ['Programming & Software', 30], ['Theoretical CS', 15], ['Systems & Networks', 15]] },
  { name: 'Electrical Eng.', cats: [['Mathematics', 30], ['Circuits & Electronics', 30], ['Signals & Systems', 15], ['Physics', 10]] },
  { name: 'Mechanical Eng.', cats: [['Mathematics', 25], ['Mechanics', 25], ['Thermodynamics & Fluids', 15], ['Design & Manufacturing', 15]] },
  { name: 'Data Science', cats: [['Mathematics & Statistics', 40], ['Programming', 20], ['Databases & Data', 10]] },
];
function ectsView() {
  const st = store.get('ects', { total: '160', categories: [], courses: [], nextId: 1 });
  return {
    html: hero({ back: '#/tools', title: 'Do your credits match the programme?', text: 'German universities count your bachelor\'s as 180 ECTS, whether it took 3 or 4 years. Add the programme\'s required subject areas, then your courses, and see how much is covered.' }) +
      `<div class="wrap stack">
        <div class="grid cols-2">
          <div class="card stack">
            <h2>${icon('graduation-cap')}Your degree</h2>
            <div class="row"><div class="field grow"><label for="tc">Total credits of your bachelor's</label><input class="input" id="tc" inputmode="decimal" value="${esc(st.total)}"></div></div>
            <div class="notice info" id="factor"></div>
          </div>
          <div class="card" style="text-align:center">
            <h2 style="justify-content:center">Overall subject match</h2>
            <div style="font-size:3.4rem;font-weight:800" id="overall">0%</div>
            <div class="progress"><i id="overallBar"></i></div>
            <p class="muted small" id="overallHint"></p>
            <button class="btn small" id="useIt">Use in chance checker</button>
          </div>
        </div>
        <div class="card stack">
          <h2>${icon('scale')}Required subject areas</h2>
          <div><span class="muted small">Start from a template:</span> <div class="chips" id="tpl" style="margin-top:6px">${ECTS_TEMPLATES.map((t, i) => `<button class="chip" data-i="${i}">${t.name}</button>`).join('')}</div></div>
          <form class="row" id="catForm"><input class="input grow" name="name" placeholder="Area, e.g. Mathematics" required><input class="input" style="width:130px" name="ects" inputmode="decimal" placeholder="Req. ECTS" required><button class="btn">Add area</button></form>
          <div id="cats"></div>
        </div>
        <div class="card stack">
          <h2>${icon('book-open')}Your courses</h2>
          <form class="row" id="courseForm"><input class="input grow" name="name" placeholder="Course name" required><input class="input" style="width:110px" name="credits" inputmode="decimal" placeholder="Credits" required>
            <select class="input grow" name="cat" id="catSelect"></select><button class="btn">Add course</button></form>
          <div id="courses"></div>
        </div>
      </div>`,
    mount(root) {
      const save = () => store.set('ects', st);
      const render = () => {
        save();
        const factor = ectsFactor(num(st.total));
        $('#factor', root).innerHTML = factor ? `${icon('info')}<div>1 of your credits = <b>${factor.toFixed(3)} ECTS</b>. Your bachelor's = <b>${BACHELOR_ECTS} ECTS</b> (Germany counts it as 180, whether it took 3 or 4 years)</div>` : `${icon('triangle-alert')}<div>Enter your bachelor's total credits.</div>`;
        const matches = factor ? ectsMatch(st.categories, st.courses, factor) : [];
        const pct = ectsOverall(matches);
        $('#overall', root).textContent = `${pct}%`;
        requestAnimationFrame(() => { $('#overallBar', root).style.width = `${pct}%`; });
        $('#overallHint', root).textContent = st.categories.length ? (pct >= 90 ? 'Great fit for this programme.' : pct >= 70 ? 'Mostly covered: check the missing areas.' : 'Big gaps: the programme may reject or ask for extra courses.') : 'Add subject areas to see your match.';
        $('#cats', root).innerHTML = matches.length ? matches.map((m) => `<div style="margin:12px 0">
            <div class="row" style="justify-content:space-between"><b>${icon(m.met ? 'check' : 'clock')} ${esc(m.category.name)}</b><span class="muted small">${m.matched.toFixed(1)} / ${m.category.required} ECTS <button class="icon-btn" data-delcat="${m.category.id}" aria-label="Remove">${icon('x')}</button></span></div>
            <div class="progress ${m.met ? '' : 'gold'}"><i style="width:${m.progress * 100}%"></i></div></div>`).join('')
          : st.categories.length ? '' : '<p class="muted">No areas yet. Copy them from the programme\'s requirements, or pick a template.</p>';
        $('#catSelect', root).innerHTML = `<option value="">No area</option>${st.categories.map((c) => `<option value="${c.id}">${esc(c.name)}</option>`).join('')}`;
        $('#courses', root).innerHTML = st.courses.length ? `<table class="list"><tr><th>Course</th><th>Credits</th><th>ECTS</th><th>Area</th><th></th></tr>${st.courses.map((c) => `<tr><td>${esc(c.name)}</td><td>${c.credits}</td><td>${factor ? (c.credits * factor).toFixed(1) : '–'}</td><td>${esc(st.categories.find((k) => k.id === c.categoryId)?.name || '–')}</td><td><button class="icon-btn" data-delcourse="${c.id}" aria-label="Remove">${icon('x')}</button></td></tr>`).join('')}</table>`
          : '<p class="muted">Add the courses from your transcript that fit the areas above.</p>';
        st.lastPercent = pct;
        save();
      };
      $('#tc', root).addEventListener('input', (e) => { st.total = e.target.value; render(); });
      $('#tpl', root).addEventListener('click', (e) => {
        const c = e.target.closest('.chip'); if (!c) return;
        st.categories = ECTS_TEMPLATES[c.dataset.i].cats.map(([name, required]) => ({ id: st.nextId++, name, required }));
        st.courses = st.courses.map((x) => ({ ...x, categoryId: null }));
        render();
      });
      $('#catForm', root).addEventListener('submit', (e) => {
        e.preventDefault();
        const fd = new FormData(e.target); const req = num(fd.get('ects'));
        if (req == null || req <= 0) { toast('Enter the required ECTS as a number'); return; }
        st.categories.push({ id: st.nextId++, name: fd.get('name').trim(), required: req });
        e.target.reset(); render();
      });
      $('#courseForm', root).addEventListener('submit', (e) => {
        e.preventDefault();
        const fd = new FormData(e.target); const cr = num(fd.get('credits'));
        if (cr == null || cr <= 0) { toast('Enter credits as a number'); return; }
        st.courses.push({ id: st.nextId++, name: fd.get('name').trim(), credits: cr, categoryId: fd.get('cat') ? +fd.get('cat') : null });
        const keep = fd.get('cat'); e.target.reset(); $('#catSelect', root).value = keep; render(); $('#catSelect', root).value = keep;
      });
      root.addEventListener('click', (e) => {
        const dc = e.target.closest('[data-delcat]');
        if (dc) { const id = +dc.dataset.delcat; st.categories = st.categories.filter((c) => c.id !== id); st.courses = st.courses.map((c) => (c.categoryId === id ? { ...c, categoryId: null } : c)); render(); }
        const dk = e.target.closest('[data-delcourse]');
        if (dk) { st.courses = st.courses.filter((c) => c.id !== +dk.dataset.delcourse); render(); }
      });
      $('#useIt', root).addEventListener('click', () => {
        const prof = store.get('profile', {}); prof.ects = st.lastPercent || 0; store.set('profile', prof);
        location.hash = '#/chances';
      });
      render();
    },
  };
}

// ---------- Chances
function chancesView() {
  const st = { grade: String(store.get('germanGrade', '2.5')), ielts: '6.5', ects: 80, work: 0, gre: false, pub: false, field: '', ...store.get('profile', {}) };
  const masters = data.programs.filter((p) => p.degree === 'Master');
  const fields = [...new Set(masters.map((p) => p.field))].sort();
  return {
    html: hero({ back: '#/tools', title: 'Where do you stand?', text: 'A transparent, rule-based estimate that compares your profile with each master\'s programme\'s typical grade, language requirement and subject fit. It is a rough guide, not a prediction.' }) +
      `<div class="wrap stack">
        <div class="card stack">
          <h2>${icon('user')}Your profile</h2>
          <div class="row">
            <div class="field grow"><label for="cg">German grade (1.0–4.0)</label><input class="input" id="cg" inputmode="decimal" value="${esc(st.grade)}"></div>
            <div class="field grow"><label for="ci">IELTS (leave empty if none)</label><input class="input" id="ci" inputmode="decimal" value="${esc(st.ielts)}"></div>
            <div class="field grow"><label for="cf">Field</label><select class="input" id="cf"><option value="">All fields</option>${fields.map((x) => `<option ${st.field === x ? 'selected' : ''}>${esc(x)}</option>`).join('')}</select></div>
          </div>
          <p class="muted small" style="margin:0">Don't know your German grade? Use the <a href="#/vpd">VPD calculator</a> first.</p>
          <div class="field"><label>Subject match (from <a href="#/ects">ECTS matcher</a>): <b id="ev">${st.ects}%</b></label><input type="range" id="ce" min="0" max="100" step="5" value="${st.ects}"></div>
          <div class="field"><label>Work experience: <b id="wv"></b></label><input type="range" id="cw" min="0" max="5" step="1" value="${st.work}"></div>
          <div class="row"><label class="toggle grow">GRE score <input type="checkbox" id="cgre" ${st.gre ? 'checked' : ''}></label><label class="toggle grow">Research publication <input type="checkbox" id="cpub" ${st.pub ? 'checked' : ''}></label></div>
        </div>
        <div class="row" style="justify-content:space-between"><div class="result-count" id="count"></div><div class="chips">${Object.entries(LEVELS).reverse().map(([, l]) => `<span class="tag level-tag" style="--c:${l.color}">${l.label}</span>`).join('')}</div></div>
        <div class="grid cols-2" id="list"></div>
        <p class="source">Many of these programmes come from ${daadCredit}.</p>
      </div>`,
    mount(root) {
      const render = () => {
        Object.assign(st, { grade: $('#cg', root).value, ielts: $('#ci', root).value, ects: +$('#ce', root).value, work: +$('#cw', root).value, gre: $('#cgre', root).checked, pub: $('#cpub', root).checked, field: $('#cf', root).value });
        store.set('profile', st);
        $('#ev', root).textContent = `${st.ects}%`;
        $$('input[type=range]', root).forEach((r) => r.style.setProperty('--p', `${((r.value - r.min) / (r.max - r.min)) * 100}%`));
        $('#wv', root).textContent = st.work ? `${st.work} year${st.work > 1 ? 's' : ''}` : 'None';
        const g = num(st.grade);
        if (g == null || g < 1 || g > 4) { $('#list', root).innerHTML = emptyState('chart-line', 'Enter a German grade between 1.0 and 4.0 to see estimates.'); $('#count', root).textContent = ''; return; }
        const profile = { germanGrade: g, ielts: num(st.ielts), ectsMatchPercent: st.ects, workYears: st.work, hasGre: st.gre, hasPublication: st.pub };
        const res = masters.filter((p) => !st.field || p.field === st.field)
          .map((p) => ({ p, e: estimateChance(profile, p.competitiveGrade, factsFor(p).ieltsMin ?? p.ieltsMin, p.germanLevel) }))
          .sort((a, b) => b.e.score - a.e.score);
        $('#count', root).textContent = `${plural(res.length, "master's programme")}, best match first`;
        renderPaged($('#list', root), res, ({ p, e }) => {
          const l = LEVELS[e.level];
          return `<a class="card chance lift" href="#/program/${encodeURIComponent(p.id)}">
            <div class="row" style="justify-content:space-between;align-items:flex-start;flex-wrap:nowrap"><div><h3 style="margin:0">${esc(p.name)}</h3><div class="muted small">${esc(p.university)}</div></div><span class="level" style="color:${l.color}">${l.label}</span></div>
            <div class="bar-wrap" style="margin-top:10px"><div class="progress"><i style="width:${Math.round(e.score * 100)}%;background:${l.color}"></i></div><b class="small">${Math.round(e.score * 100)}%</b></div>
            ${e.reasons.length ? `<ul>${e.reasons.map((r) => `<li>${esc(r)}</li>`).join('')}</ul>` : ''}</a>`;
        });
      };
      $$('input, select', root).forEach((el) => el.addEventListener('input', render));
      render();
    },
  };
}

// ---------- Guides
const GUIDE_ICON = { map: 'compass', school: 'school', graduation: 'graduation-cap', checklist: 'list-checks', assignment: 'file-text', translate: 'languages', money: 'wallet', flight: 'plane', home: 'house', voice: 'volume-2', transport: 'bus' };
function guidesView() {
  return {
    html: hero({ title: 'Step-by-step guides', text: 'From your first shortlist to your first week in Germany. Rules and amounts change, so each guide links to the official source.' }) +
      `<div class="wrap"><div class="grid cols-3">${GUIDES.map((g, i) => {
        const done = checklistDone();
        const total = g.checklist.length;
        const ticked = g.checklist.filter((c) => done.has(c.id)).length;
        return `<a class="card tile lift" href="#/guide/${g.id}">${icon(GUIDE_ICON[g.iconKey] || 'book-open', 'lead')}<h3>${esc(g.title)}</h3><p>${esc(g.subtitle)}</p>
          ${total ? `<div class="progress" style="margin-top:12px"><i style="width:${(ticked / total) * 100}%"></i></div><p class="small" style="margin-top:4px">${ticked} of ${total} done</p>` : ''}</a>`;
      }).join('')}</div></div>`,
  };
}
const checklistDone = () => new Set(store.get('checklist', []));
function guideDetailView(id) {
  const g = GUIDES.find((x) => x.id === id);
  if (!g) return notFound();
  const done = checklistDone();
  return {
    html: hero({ back: '#/guides', title: esc(g.title), text: esc(g.subtitle) }) +
      `<div class="wrap stack">
        ${g.checklist.length ? `<div class="card"><div class="row" style="justify-content:space-between"><h2 style="margin:0">${icon('list-checks')}Checklist</h2><b id="cnt"></b></div>
          <div class="progress" style="margin:12px 0"><i id="cbar"></i></div>
          ${g.checklist.map((c) => `<label class="check"><input type="checkbox" data-id="${esc(c.id)}" ${done.has(c.id) ? 'checked' : ''}><span>${esc(c.text)}</span></label>`).join('')}</div>` : ''}
        ${g.steps.length ? `<div class="timeline">${g.steps.map((s, i) => `<div class="card step" data-n="${i + 1}"><h3>${esc(s.title)}</h3><p>${esc(s.body)}</p></div>`).join('')}</div>` : ''}
        ${g.source ? `<div class="notice info">${icon('link')}<div>Official source: <a href="${esc(g.source)}" target="_blank" rel="noopener">${esc(hostOf(g.source))}</a>. Always confirm current rules there before you act.</div></div>` : ''}
      </div>`,
    mount(root) {
      const count = () => {
        const boxes = $$('.check input', root); if (!boxes.length) return;
        const n = boxes.filter((b) => b.checked).length;
        $('#cnt', root).textContent = `${n} / ${boxes.length}`;
        $('#cbar', root).style.width = `${(n / boxes.length) * 100}%`;
        if (n === boxes.length) toast('All done');
      };
      root.addEventListener('change', (e) => {
        const b = e.target.closest('.check input'); if (!b) return;
        const s = checklistDone(); b.checked ? s.add(b.dataset.id) : s.delete(b.dataset.id);
        store.set('checklist', [...s]); count();
      });
      requestAnimationFrame(count);
    },
  };
}

// Help for students whose device reads German badly. Shown near every speaker button.
const voiceHelp = () => `<details class="notice info voice-help"><summary>${icon('volume-2')} Pronunciation sounds wrong or silent? Fix your device's voice</summary>
  <div class="stack" style="margin-top:8px">
    <p class="voice-warn hidden"><b>Your browser has no German voice yet</b>, so the speaker buttons may read German like English or stay silent.</p>
    <p>The speaker buttons use your device's own text-to-speech voice. Add a German voice once and it sounds right everywhere:</p>
    <ul>
      <li><b>Android:</b> install <a href="https://play.google.com/store/apps/details?id=com.google.android.tts" target="_blank" rel="noopener">Speech Recognition &amp; Synthesis by Google</a>, then Settings › Text-to-speech output › Preferred engine › choose it. Tap its gear icon › Install voice data › Deutsch (and বাংলা) and download. Restart Chrome.</li>
      <li><b>Windows:</b> Settings › Time &amp; language › Speech › Add voices › German (Germany). Microsoft Edge also has natural online voices.</li>
      <li><b>iPhone, iPad, Mac:</b> Settings › Accessibility › Spoken Content › Voices › German, and download one.</li>
    </ul>
    <p class="muted small">After adding a voice, reload this page.</p>
  </div></details>`;
const mountVoiceHelp = (root) => hasVoice('de-DE').then((ok) => {
  if (ok) return;
  const d = $('.voice-help', root); if (!d) return;
  d.classList.remove('info'); d.open = true; $('.voice-warn', d).classList.remove('hidden');
});

// ---------- Phrases
const CAT_ICON = { waving: 'hand', flight: 'plane', hotel: 'hotel', home: 'house', badge: 'id-card', bank: 'landmark', school: 'graduation-cap', work: 'briefcase', restaurant: 'utensils', cart: 'shopping-cart', train: 'train-front', health: 'stethoscope', emergency: 'siren', phone: 'smartphone', people: 'users', mail: 'mail' };
function phrasesView() {
  let cat = data.phrases[0]?.id;
  let q = '';
  return {
    html: hero({ title: 'Speak German from day one', text: 'Everyday phrases for the airport, flat hunting, offices, university, work and more, with pronunciation, English and Bangla. Tap the speaker to hear them.' }) +
      `<div class="wrap stack">
        <div class="search">${icon('search')}<input class="input" id="q" type="search" aria-label="Search phrases" placeholder="Search German, English or Bangla…" autocomplete="off"></div>
        <div class="cat-tabs" id="tabs">${data.phrases.map((c) => `<button class="chip" data-id="${c.id}">${icon(CAT_ICON[c.icon] || 'messages-square')} ${esc(c.title)}</button>`).join('')}</div>
        ${voiceHelp()}
        <div class="card" id="list"></div>
        <p class="muted small">${esc(data.notes.phrases)}</p>
      </div>`,
    mount(root) {
      const render = () => {
        const term = q.trim().toLowerCase();
        $$('#tabs .chip', root).forEach((c) => c.classList.toggle('on', !term && c.dataset.id === cat));
        const items = term ? data.phrases.flatMap((c) => c.phrases.filter((p) => `${p.de} ${p.en} ${p.bn}`.toLowerCase().includes(term)))
          : data.phrases.find((c) => c.id === cat).phrases;
        $('#list', root).innerHTML = items.length ? items.map((p, i) => `<div class="phrase">
          <div class="de" lang="de">${esc(p.de)}</div><div class="pron">${esc(p.pron)}</div><div class="en">${esc(p.en)}</div><div class="bn" lang="bn">${esc(p.bn)}</div>
          <button class="icon-btn" data-say="${esc(p.de)}" aria-label="Listen">${icon('volume-2')}</button></div>`).join('')
          : `<div class="empty">${icon('messages-square', 'big')}<p>No phrases found. Try another word.</p></div>`;
      };
      $('#tabs', root).addEventListener('click', (e) => { const c = e.target.closest('.chip'); if (!c) return; cat = c.dataset.id; q = ''; $('#q', root).value = ''; render(); });
      $('#q', root).addEventListener('input', (e) => { q = e.target.value; render(); });
      $('#list', root).addEventListener('click', (e) => { const b = e.target.closest('[data-say]'); if (!b) return; if (!speak(b.dataset.say.split('/')[0])) toast('Your browser cannot speak German text'); });
      render();
      mountVoiceHelp(root);
    },
  };
}

// ---------- Translator
function translatorView() {
  let mode = 'type';
  let target = store.get('target', 'en');
  let rec = null;
  let stream = null;
  return {
    html: hero({ title: 'German to English or বাংলা', text: 'Type, speak or point your camera at German text: letters, signs, forms, menus.' }) +
      `<div class="wrap stack">
        <div class="card stack">
          <div class="row" style="justify-content:space-between">
            <div class="modes" id="modes"><button data-m="type" class="on">${icon('keyboard')} Type</button><button data-m="listen">${icon('mic')} Listen</button><button data-m="camera">${icon('camera')} Camera</button></div>
            <div class="chips" id="target"><button class="chip" data-t="en">English</button><button class="chip bn" data-t="bn">বাংলা</button></div>
          </div>
          <div id="pane"></div>
        </div>
        <div class="grid cols-2">
          <div class="card"><div class="row" style="justify-content:space-between"><h3 style="margin:0">German</h3><button class="icon-btn" id="sayDe" aria-label="Listen">${icon('volume-2')}</button></div>
            <textarea class="input" id="src" lang="de" placeholder="Deutschen Text hier eingeben…" style="margin-top:10px"></textarea>
            <div class="row" style="margin-top:10px"><button class="btn" id="go">Translate</button><button class="btn ghost" id="clear">Clear</button></div></div>
          <div class="card"><div class="row" style="justify-content:space-between"><h3 style="margin:0" id="tgtLabel"></h3><button class="icon-btn" id="copy" aria-label="Copy">${icon('copy')}</button></div>
            <div class="out" id="out" style="margin-top:10px"></div><p class="muted small" id="engine" style="margin:8px 0 0"></p></div>
        </div>
        ${voiceHelp()}
        <div class="notice info">${icon('lock')}<div>Chrome on desktop can translate on your device. Other browsers use the free MyMemory service, which receives the text you translate and allows a limited amount per day. Don't translate passwords or personal documents there. Camera text reading runs in your browser.</div></div>
      </div>`,
    mount(root) {
      const src = $('#src', root), out = $('#out', root);
      // Bumped on Clear, so a translation, voice result or scan that finishes later can't bring old text back.
      let session = 0;
      // Phone keyboards keep their own copy of the word being typed. Blurring first makes them
      // let go of it, otherwise the old text reappears on the next key press.
      const setSrc = (text) => { if (document.activeElement === src) src.blur(); src.value = text; };
      const setTarget = (t) => {
        target = t; store.set('target', t);
        $$('#target .chip', root).forEach((c) => c.classList.toggle('on', c.dataset.t === t));
        $('#tgtLabel', root).innerHTML = t === 'bn' ? '<span class="bn">বাংলা</span>' : 'English';
        out.classList.toggle('bn', t === 'bn');
      };
      let runId = 0;
      const run = async () => {
        const id = ++runId;
        const text = src.value.trim();
        if (!text) { out.classList.remove('loading'); out.textContent = ''; $('#engine', root).textContent = ''; return; }
        out.classList.add('loading'); out.textContent = 'Translating…';
        let msg, engine = '';
        try {
          const r = await translate(text, target);
          msg = r.text; engine = `Translated by ${r.engine}`;
        } catch (e) { msg = e.message; }
        if (id !== runId) return; // a newer translation or Clear happened meanwhile
        out.textContent = msg; $('#engine', root).textContent = engine;
        out.classList.remove('loading');
      };
      const stopAll = () => {
        if (rec) { rec.abort(); rec = null; }
        if (stream) { stream.getTracks().forEach((t) => t.stop()); stream = null; }
      };
      const panes = {
        type: () => '<p class="muted" style="margin:0">Type or paste German text below and press Translate.</p>',
        listen: () => (speechSupported()
          ? `<div style="text-align:center;padding:10px"><button class="mic" id="mic" aria-label="Start listening">${icon('mic')}</button><p class="muted" id="micHint">Tap and speak German. Tap again to stop.</p></div>`
          : `<div class="notice">${icon('triangle-alert')}<div>Speech recognition isn't available in this browser. Try Chrome or Edge, or use Type or Camera.</div></div>`),
        camera: () => `<div class="stack"><div class="cam" id="cam"><video id="video" playsinline muted></video></div>
          <div class="row"><button class="btn" id="startCam">${icon('camera')} Start camera</button><button class="btn hidden" id="snap">${icon('camera')} Capture and read</button>
          <label class="btn secondary">${icon('image')} Upload photo<input type="file" accept="image/*" id="file" hidden></label></div>
          <p class="muted small" id="ocrHint" style="margin:0">The first scan downloads the German text reader (about 5 MB).</p></div>`,
      };
      const showPane = () => {
        stopAll();
        $$('#modes button', root).forEach((b) => b.classList.toggle('on', b.dataset.m === mode));
        const pane = $('#pane', root);
        pane.innerHTML = panes[mode]();
        pane.classList.remove('page-enter'); void pane.offsetWidth; pane.classList.add('page-enter');
        if (mode === 'listen' && speechSupported()) {
          const mic = $('#mic', root);
          mic.addEventListener('click', () => {
            if (rec) { rec.stop(); return; }
            mic.classList.add('live'); $('#micHint', root).textContent = 'Listening… speak German now.';
            const s = session;
            const me = listen({
              onText: (t) => { if (s === session) setSrc(t); },
              onError: (msg) => { if (msg) toast(msg); },
              onEnd: () => {
                if (rec === me) rec = null;
                mic.classList.remove('live'); $('#micHint', root).textContent = 'Tap and speak German. Tap again to stop.';
                if (s === session) run();
              },
            });
            rec = me;
          });
        }
        if (mode === 'camera') {
          const cam = $('#cam', root), video = $('#video', root);
          const ocr = async (img) => {
            const line = document.createElement('div'); line.className = 'scanline'; cam.appendChild(line);
            const hint = $('#ocrHint', root);
            hint.textContent = 'Reading text…';
            const s = session;
            try {
              const text = await readText(img, (p) => { hint.textContent = `Reading text… ${Math.round(p * 100)}%`; });
              if (s !== session) { line.remove(); hint.textContent = 'Scan cancelled.'; return; }
              setSrc(text);
              hint.textContent = text ? 'Done. Edit the text below if needed.' : 'No text found. Try a sharper, closer photo.';
              if (text) run();
            } catch (e) { hint.textContent = e.message; }
            line.remove();
          };
          $('#startCam', root).addEventListener('click', async () => {
            try {
              stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
              video.srcObject = stream; await video.play();
              $('#snap', root).classList.remove('hidden'); $('#startCam', root).classList.add('hidden');
            } catch { toast('Camera not available. Upload a photo instead.'); }
          });
          $('#snap', root).addEventListener('click', () => {
            const c = document.createElement('canvas'); c.width = video.videoWidth; c.height = video.videoHeight;
            c.getContext('2d').drawImage(video, 0, 0);
            ocr(c);
          });
          $('#file', root).addEventListener('change', (e) => {
            const file = e.target.files[0]; if (!file) return;
            e.target.value = ''; // lets the same photo be picked again
            stopAll();
            const url = URL.createObjectURL(file);
            cam.innerHTML = `<img src="${url}" alt="Your photo">`;
            $('#snap', root).classList.add('hidden'); $('#startCam', root).classList.remove('hidden');
            ocr(file);
          });
        }
      };
      $('#modes', root).addEventListener('click', (e) => { const b = e.target.closest('button'); if (!b) return; mode = b.dataset.m; showPane(); });
      $('#target', root).addEventListener('click', (e) => { const c = e.target.closest('.chip'); if (!c) return; setTarget(c.dataset.t); if (src.value.trim()) run(); });
      $('#go', root).addEventListener('click', run);
      src.addEventListener('keydown', (e) => { if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) run(); });
      $('#clear', root).addEventListener('click', () => {
        session++; runId++;
        if (rec) { rec.abort(); rec = null; }
        const mic = $('#mic', root);
        if (mic) { mic.classList.remove('live'); $('#micHint', root).textContent = 'Tap and speak German. Tap again to stop.'; }
        setSrc('');
        out.classList.remove('loading'); out.textContent = ''; $('#engine', root).textContent = '';
      });
      $('#sayDe', root).addEventListener('click', () => src.value.trim() && speak(src.value));
      $('#copy', root).addEventListener('click', async () => { if (!out.textContent) return; try { await navigator.clipboard.writeText(out.textContent); toast('Copied'); } catch { toast('Copy failed'); } });
      setTarget(target);
      showPane();
      mountVoiceHelp(root);
      return stopAll;
    },
  };
}

// ---------- My applications
const STATUSES = ['Shortlisted', 'Preparing', 'Applied', 'Admitted', 'Rejected'];
const APP_STEPS = ['Checked requirements and deadline', 'Documents and translations ready', 'VPD / uni-assist (if needed)', 'Motivation letter and CV written', 'Language certificate ready', 'Application submitted', 'Application fee paid', 'Interview or test (if any)', 'Decision received'];
function newApp({ university, program, programId = null, intake = 'Winter', deadline = '' }) {
  return { id: crypto.randomUUID ? crypto.randomUUID() : String(Date.now() + Math.random()), university: university.trim(), program: program.trim(), programId, intake, deadline: deadline.trim(), status: 'Shortlisted', favourite: false, notes: '', doneSteps: [], createdAt: Date.now() };
}
const deadlineTag = (text) => {
  const d = parseDeadline(text);
  const days = d && daysUntil(d);
  return `<span class="tag ${d ? urgency(days) : ''}">${icon('clock')} ${esc(text)}${d ? ` (${daysLabel(days).toLowerCase()})` : ''}</span>`;
};
function applicationsView() {
  return {
    html: hero({ title: 'Your application tracker', text: `Keep your shortlist in one place: favourite the ones you love, move each through its status and tick off the steps. ${keptWhere()}` }) +
      `<div class="wrap stack">
        <div class="row"><button class="btn" id="add">${icon('plus')} Add application</button><a class="btn secondary" href="#/programs">Add from Find programmes</a><span class="grow"></span><span class="muted" id="summary"></span></div>
        <div class="grid cols-2" id="list"></div>
        <dialog id="dlg"><form method="dialog" id="form" class="stack">
          <h2>Add application</h2>
          <div class="field"><label>University</label><input class="input" name="university" required list="uniNames"></div>
          <div class="field"><label>Programme</label><input class="input" name="program" required></div>
          <div class="row"><div class="field grow"><label>Intake</label><select class="input" name="intake"><option>Winter</option><option>Summer</option></select></div>
            <div class="field grow"><label>Deadline</label><input class="input" name="deadline" placeholder="e.g. 15 Jan 2027"></div></div>
          <div class="row" style="justify-content:flex-end"><button class="btn ghost" value="cancel" formnovalidate>Cancel</button><button class="btn" value="ok">Add</button></div>
        </form></dialog>
        <datalist id="uniNames">${data.universities.map((u) => `<option value="${esc(u.name)}">`).join('')}</datalist>
      </div>`,
    mount(root) {
      const list = $('#list', root);
      const render = () => {
        const apps = store.get('apps', []).sort((a, b) => (b.favourite - a.favourite) || ((a.status === 'Rejected') - (b.status === 'Rejected')) || (a.createdAt - b.createdAt));
        const admitted = apps.filter((a) => a.status === 'Admitted').length;
        $('#summary', root).textContent = apps.length ? `${apps.length} tracked · ${admitted} admitted` : '';
        list.innerHTML = apps.length ? apps.map((a, i) => `<div class="card app-card" data-id="${a.id}">
          <div class="top"><div><h3 style="margin:0">${esc(a.program)}</h3><div class="muted small">${esc(a.university)}</div></div>
            <button class="icon-btn" data-act="fav" aria-label="Favourite">${icon('star', a.favourite ? 'filled' : '')}</button></div>
          <div class="row" style="margin:12px 0;gap:8px">
            <button class="status ${a.status}" data-act="status" title="Change status">${a.status} ${icon('chevron-down')}</button>
            <span class="tag gold">${icon(a.intake === 'Winter' ? 'snowflake' : 'sun')} ${esc(a.intake)}</span>
            ${a.deadline ? `${deadlineTag(a.deadline)}` : ''}
            ${a.programId && programById(a.programId) ? `<a class="tag green" href="#/program/${encodeURIComponent(a.programId)}">View programme</a>` : ''}
          </div>
          <div class="bar-wrap row" style="flex-wrap:nowrap"><div class="progress" style="flex:1"><i style="width:${(a.doneSteps.length / APP_STEPS.length) * 100}%"></i></div><span class="small muted">${a.doneSteps.length}/${APP_STEPS.length}</span></div>
          <details><summary>Steps, deadline & notes</summary>
            ${APP_STEPS.map((s, k) => `<label class="check"><input type="checkbox" data-step="${k}" ${a.doneSteps.includes(k) ? 'checked' : ''}><span>${s}</span></label>`).join('')}
            <div class="field" style="margin-top:10px"><label>Deadline</label><input class="input" data-field="deadline" value="${esc(a.deadline)}"></div>
            <div class="field" style="margin-top:10px"><label>Notes</label><textarea class="input" data-field="notes" placeholder="Portal login, contact person, documents to send…">${esc(a.notes)}</textarea></div>
            <button class="btn ghost small" data-act="del" style="margin-top:8px;color:var(--danger)">${icon('trash-2')} Remove</button>
          </details></div>`).join('')
          : emptyState('clipboard-list', 'No applications yet. Add one here or from any programme page.');
      };
      const update = (id, fn, rerender = true) => { const apps = store.get('apps', []); const a = apps.find((x) => x.id === id); if (!a) return; fn(a); store.set('apps', apps); if (rerender) render(); };
      list.addEventListener('click', (e) => {
        const card = e.target.closest('[data-id]'); const b = e.target.closest('[data-act]'); if (!card || !b) return;
        const id = card.dataset.id;
        if (b.dataset.act === 'fav') update(id, (a) => { a.favourite = !a.favourite; });
        if (b.dataset.act === 'status') update(id, (a) => { a.status = STATUSES[(STATUSES.indexOf(a.status) + 1) % STATUSES.length]; if (a.status === 'Admitted') toast('Congratulations!'); });
        if (b.dataset.act === 'del' && confirmDelete(b)) { store.set('apps', store.get('apps', []).filter((a) => a.id !== id)); render(); toast('Removed'); }
      });
      list.addEventListener('change', (e) => {
        const card = e.target.closest('[data-id]'); if (!card) return;
        const step = e.target.dataset.step;
        if (step != null) {
          update(card.dataset.id, (a) => { const k = +step; a.doneSteps = e.target.checked ? [...new Set([...a.doneSteps, k])] : a.doneSteps.filter((x) => x !== k); }, false);
          const a = store.get('apps', []).find((x) => x.id === card.dataset.id);
          card.querySelector('.progress i').style.width = `${(a.doneSteps.length / APP_STEPS.length) * 100}%`;
          card.querySelector('.bar-wrap .small').textContent = `${a.doneSteps.length}/${APP_STEPS.length}`;
        }
        const field = e.target.dataset.field;
        if (field) update(card.dataset.id, (a) => { a[field] = e.target.value; }, field === 'deadline');
      });
      const dlg = $('#dlg', root);
      $('#add', root).addEventListener('click', () => { $('#form', root).reset(); dlg.showModal(); });
      dlg.addEventListener('close', () => {
        if (dlg.returnValue !== 'ok') return;
        const fd = new FormData($('#form', root));
        const apps = store.get('apps', []);
        apps.push(newApp({ university: fd.get('university'), program: fd.get('program'), intake: fd.get('intake'), deadline: fd.get('deadline') }));
        store.set('apps', apps); render(); toast('Added');
      });
      render();
    },
  };
}
// Two-tap delete instead of a blocking confirm() dialog.
function confirmDelete(btn) {
  if (btn.dataset.armed) return true;
  btn.dataset.armed = '1'; btn.textContent = 'Tap again to remove';
  setTimeout(() => { delete btn.dataset.armed; btn.innerHTML = `${icon('trash-2')} Remove`; }, 3000);
  return false;
}

// ---------- About
function aboutView() {
  const feats = ['Programme and university search with winter/summer intakes', 'Interactive Germany map with your location, nearest universities and city costs', 'VPD grade calculator and ECTS matcher', 'Admission chance estimate', 'Germany cost calculator in taka and euros', 'Step-by-step guides, including the visa portal (CSP)', 'German for daily life with pronunciation, English and Bangla', 'My applications: your list of favourites and progress', 'Live translator by typing, voice and camera'];
  return {
    html: hero({ title: 'Made by Fhamid', text: 'Applying to Germany from Bangladesh means juggling uni-assist, VPD, ECTS, blocked accounts, the visa portal and a new language. BD2Germany puts the tools and steps in one place, for every subject: engineering, business, environmental science, languages, social sciences and more.' }) +
      `<div class="wrap grid cols-2">
        <div class="card"><h2>${icon('sparkles')}What's inside</h2><ul>${feats.map((f) => `<li>${f}</li>`).join('')}</ul><p class="muted small">BD2Germany website, version ${VERSION}. Also available as an Android app.</p></div>
        <div class="span-all">${apkCard()}</div>
        <div class="card"><h2>${icon('book-open')}Data & credits</h2><ul>
          <li>University list: Hipolabs world universities list (MIT licence)</li><li>City data: GeoNames (CC BY 4.0)</li>
          <li>Map: <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">© OpenStreetMap contributors</a> (ODbL), drawn with Leaflet (BSD-2-Clause); public transport map: ÖPNVKarte by memomaps.de (CC BY-SA)</li>
          <li>Translation: Chrome's on-device Translator where available, otherwise MyMemory (free online service)</li>
          <li>Text recognition: Tesseract.js, in your browser</li>
          <li>Icons: <a href="https://lucide.dev" target="_blank" rel="noopener">Lucide</a> (ISC licence)</li>
          <li>Visa information: <a href="${EMBASSY_URL}" target="_blank" rel="noopener">German Embassy Dhaka</a>, plus tips shared by students in the SiGBa community</li>
          <li>Programme details were compiled for this pilot and must be checked on each university's website</li>
          <li><a href="${DAAD_URL}" target="_blank" rel="noopener">DAAD International Programmes database</a>: source of ${data.programs.filter(fromDaad).length.toLocaleString('en-US')} programme entries, used with DAAD's permission</li></ul></div>
        <div class="card"><h2>${icon('lock')}Privacy</h2><p style="margin:0">${accountsOn ? 'Without an account, your' : 'There are no accounts. Your'} saved programmes, reminders, checklist ticks, calculator inputs and application list stay in this browser's storage and are never uploaded. Clearing your browser data removes them.${accountsOn ? ' If you sign in, most of them are also stored in your account: the <a href="#/account">account page</a> lists what is kept, where, and how to delete it. A mistake you report is stored with your account id so that an admin can check it.' : ''} If you use My location on the map, your position is used only on your device to measure distances. Text you translate outside Chrome's on-device translator is sent to MyMemory. What you send to the study assistant goes through our server to the AI service named on that page; we don't store it.${SITE_CODE ? ' We count page views and technical errors with GoatCounter, without cookies and without names, notes or search words. Browsers that send a "do not track" signal are not counted.' : ''}</p></div>
        <div class="card"><h2>${icon('scale')}Disclaimer</h2><p style="margin:0">BD2Germany is an independent student project. It is not affiliated with DAAD, uni-assist, the German Embassy or any university. Rules, fees and deadlines change often: always confirm on the official websites before you act. Admission chance estimates are a rough guide, not a prediction.</p></div>
      </div>`,
  };
}

function notFound() {
  return { html: hero({ back: '#/', title: 'Page not found', text: 'That page doesn\'t exist. Head back home.' }) };
}

// ---------------------------------------------------------------- router
const routes = [
  [/^\/?$/, () => homeView({ data, guides: GUIDES, apkCard })], [/^\/dashboard$/, () => dashboardView({ data, guides: GUIDES, appSteps: APP_STEPS.length })], [/^\/programs$/, programsView],
  [/^\/finder$/, () => finderView({ data })], [/^\/deadlines$/, () => deadlinesView({ data })], [/^\/program\/(.+)$/, programDetailView],
  [/^\/universities$/, universitiesView], [/^\/university\/(.+)$/, universityDetailView], [/^\/tools$/, toolsView],
  [/^\/vpd$/, vpdView], [/^\/ects$/, ectsView], [/^\/chances$/, chancesView], [/^\/guides$/, guidesView],
  [/^\/guide\/(.+)$/, guideDetailView], [/^\/phrases$/, phrasesView], [/^\/translator$/, translatorView],
  [/^\/assistant$/, () => assistantView(data)],
  [/^\/applications$/, applicationsView], [/^\/about$/, aboutView],
  ...(accountsOn ? [[/^\/account$/, accountView], [/^\/admin$/, adminView], [/^\/report\/(.+)$/, (id) => { const p = programById(id); return p ? reportView(p) : notFound(); }]] : []),
  [/^\/costs$/, () => costsView()],
  [/^\/map(?:\/(.+))?$/, (target) => mapView({ data, esc, hero, store, toast, safeUrl }, target || '')],
];
const markActive = initNav();
let cleanup = null;
let counted = null;

function router() {
  const path = decodeURIComponent(location.hash.replace(/^#/, '').split('?')[0] || '/');
  let view = null;
  for (const [re, fn] of routes) { const m = path.match(re); if (m) { view = fn(...m.slice(1)); break; } }
  const known = Boolean(view);
  view ??= notFound();
  if (typeof cleanup === 'function') cleanup();
  const app = $('#app');
  app.innerHTML = `<div class="page-enter">${view.html}</div>`;
  cleanup = view.mount?.(app) || null;
  markActive(path);
  window.scrollTo({ top: 0, behavior: 'instant' in window ? 'instant' : 'auto' });
  const title = $('h1', app)?.textContent.trim();
  document.title = title && path !== '/' ? `${title} | BD2Germany` : 'BD2Germany | Your path from Bangladesh to German universities';
  // The router also runs again when synced data arrives; that is not a new visit.
  if (path !== counted) countPage(path, known);
  counted = path;
}

// ---------------------------------------------------------------- splash
function splash() {
  const el = $('#splash');
  if (sessionStorage.getItem('bd2g.splash') || matchMedia('(prefers-reduced-motion: reduce)').matches) { el.remove(); return; }
  sessionStorage.setItem('bd2g.splash', '1');
  const canvas = $('#stars');
  const ctx = canvas.getContext('2d');
  const stars = Array.from({ length: 140 }, () => ({ x: Math.random(), y: Math.random() * 0.85, r: Math.random() * 1.4 + 0.3, p: Math.random() * Math.PI * 2 }));
  let alive = true;
  const draw = (t) => {
    if (!alive) return;
    const w = (canvas.width = canvas.offsetWidth * devicePixelRatio), h = (canvas.height = canvas.offsetHeight * devicePixelRatio);
    ctx.clearRect(0, 0, w, h);
    for (const s of stars) {
      ctx.globalAlpha = 0.35 + 0.65 * Math.abs(Math.sin(t / 900 + s.p));
      ctx.fillStyle = '#fff';
      ctx.beginPath(); ctx.arc(s.x * w, s.y * h, s.r * devicePixelRatio, 0, Math.PI * 2); ctx.fill();
    }
    requestAnimationFrame(draw);
  };
  requestAnimationFrame(draw);
  const close = () => { if (!alive) return; alive = false; el.classList.add('done'); setTimeout(() => el.remove(), 800); };
  $('.splash-skip', el).addEventListener('click', close);
  setTimeout(close, 3400);
}

// ---------------------------------------------------------------- start
$('#app').innerHTML = skeleton('page');
watchErrors();
splash();
loadData().then(() => {
  addEventListener('hashchange', router);
  router();
  initAccount({ refresh: router });
}).catch((e) => {
  console.warn(e);
  countError('The data did not load', 'start');
  $('#app').innerHTML = hero({ title: 'The data did not load', text: 'Check your connection, then reload the page.', extra: '<button class="btn" onclick="location.reload()">Reload</button>' });
});
