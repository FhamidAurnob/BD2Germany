// Admin dashboard (#/admin). Loaded only when opened. The access rules in firebase/firestore.rules
// decide who may use it; this page only hides what would be refused anyway.
//
// Edits are saved as drafts in Firestore (programs/<id>). "Publish" copies all of them to one
// document (published/programs) and starts a Netlify build, which adds them to the website, the
// Android app's data and the pages for Google (tools/apply_admin_edits.mjs).
import { $, $$, emptyState, esc, icon, plural, renderPaged, toast } from './ui.js';
import { BLANK_PROGRAM, problems } from './edits.js';

const slug = (s) => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-+|-+$/g, '').slice(0, 90);
const opt = (value, label, now) => `<option value="${value}" ${value === (now ?? '') ? 'selected' : ''}>${label}</option>`;
const VIA = [['', 'Not known'], ['direct', 'University portal'], ['uni-assist', 'uni-assist'], ['vpd', 'VPD, then university portal']];
const dateText = (ts) => ts?.toDate?.().toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' }) || '';

export async function mountAdmin(box, { fb, user }) {
  const { f, db } = fb;
  const doc = (...path) => f.doc(db, ...path);
  const uid = user.uid;

  const denied = () => {
    box.innerHTML = `<div class="card stack"><h2>${icon('lock')}This account is not an admin yet</h2>
      <p>Admins are added by hand in the Firebase console, so nobody can give themselves access:</p>
      <ol><li>Open <a href="https://console.firebase.google.com/project/${esc(db.app.options.projectId)}/firestore" target="_blank" rel="noopener">Firestore in the Firebase console</a>.</li>
        <li>Start a collection named <b>admins</b>.</li><li>As document ID, paste <code>${esc(uid)}</code>, then save it. It needs no other content.</li><li>Reload this page.</li></ol></div>`;
  };

  let base, details, edits, reports, live, hook;
  try {
    if (!(await f.getDoc(doc('admins', uid))).exists()) { denied(); return; }
    const json = (name) => fetch(`data/${name}.json`, { cache: 'no-cache' }).then((r) => r.json());
    const [p, d, e, r, l, h] = await Promise.all([json('programs'), json('program-details'), f.getDocs(f.collection(db, 'programs')),
      f.getDocs(f.collection(db, 'corrections')), f.getDoc(doc('published', 'programs')), f.getDoc(doc('settings', 'deploy'))]);
    base = new Map(p.programs.map((x) => [x.id, x]));
    details = new Map(d.details.map((x) => [x.id, x]));
    edits = new Map(e.docs.map((x) => [x.id, x.data()]));
    reports = r.docs.map((x) => ({ id: x.id, ...x.data() })).sort((a, b) => (b.createdAt?.toMillis() || 0) - (a.createdAt?.toMillis() || 0));
    live = l.exists() ? { edits: JSON.parse(l.data().json), at: l.data().updatedAt } : { edits: [], at: null };
    hook = h.exists() ? h.data().hook : '';
  } catch (err) {
    console.warn(err.code || err);
    box.innerHTML = `<div class="notice"><div><b>The dashboard could not load.</b> ${err.code === 'permission-denied' ? 'Publish the newest firebase/firestore.rules in the Firebase console, then reload.' : 'Check your connection, then reload the page.'}</div></div>`;
    return;
  }
  if (!box.isConnected) return;

  const plain = ([id, e]) => ({ id, data: e.data, details: e.details, hidden: e.hidden });
  // Firestore returns object keys in its own order, so compare with sorted keys.
  const sorted = (v) => (Array.isArray(v) ? v.map(sorted) : v && typeof v === 'object' ? Object.fromEntries(Object.keys(v).sort().map((k) => [k, sorted(v[k])])) : v);
  const same = (a, b) => JSON.stringify(sorted(a)) === JSON.stringify(sorted(b));
  const waiting = () => {
    const now = new Map([...edits].map((x) => [x[0], plain(x)]));
    const was = new Map(live.edits.map((x) => [x.id, x]));
    return [...new Set([...now.keys(), ...was.keys()])].filter((id) => !same(now.get(id) ?? null, was.get(id) ?? null));
  };
  // The files already contain what was live at the last build; an edit on top always wins.
  const current = (id) => ({ data: edits.get(id)?.data || base.get(id) || null, details: edits.get(id)?.details || details.get(id) || null, hidden: Boolean(edits.get(id)?.hidden) });
  const nameOf = (id) => current(id).data?.name || id;

  let tab = 'programs';
  let q = '';
  let only = false;

  function draw() {
    const open = reports.filter((r) => r.status === 'open').length;
    const n = waiting().length;
    box.innerHTML = `<div class="chips" role="tablist">${[['programs', 'Programmes'], ['reports', `Student reports (${open})`], ['publish', `Publish (${n})`]]
      .map(([id, label]) => `<button type="button" role="tab" class="chip ${tab === id ? 'on' : ''}" aria-selected="${tab === id}" data-tab="${id}">${label}</button>`).join('')}</div>
      <div id="pane" class="stack" style="margin-top:16px"></div>`;
    $$('[data-tab]', box).forEach((b) => b.addEventListener('click', () => { tab = b.dataset.tab; draw(); }));
    ({ programs: drawList, reports: drawReports, publish: drawPublish })[tab]($('#pane', box));
  }

  // ---------------------------------------------------------------- list
  function drawList(pane) {
    pane.innerHTML = `<div class="row"><div class="grow"><input class="input" id="aq" type="search" aria-label="Search programmes" placeholder="Search name, university, city or id" value="${esc(q)}"></div>
        <label class="toggle"><input type="checkbox" id="only" ${only ? 'checked' : ''}> Edited only</label>
        <button type="button" class="btn" id="add">${icon('plus')} Add a programme</button></div>
      <p class="muted small" id="acount"></p><div class="stack" id="alist"></div>`;
    const render = () => {
      const term = q.trim().toLowerCase();
      const ids = [...new Set([...edits.keys(), ...base.keys()])].filter((id) => {
        if (only && !edits.has(id)) return false;
        const p = current(id).data;
        return !term || `${id} ${p?.name} ${p?.university} ${p?.city}`.toLowerCase().includes(term);
      });
      $('#acount', pane).textContent = plural(ids.length, 'programme');
      renderPaged($('#alist', pane), ids, (id) => {
        const c = current(id);
        return `<div class="card row" style="justify-content:space-between"><div class="grow"><b>${esc(nameOf(id))}</b><div class="muted small">${esc([c.data?.university, c.data?.city].filter(Boolean).join(', '))}</div>
          <div class="chips" style="margin-top:6px">${edits.has(id) ? '<span class="tag gold">Edited</span>' : ''}${c.hidden ? '<span class="tag red">Hidden</span>' : ''}<span class="tag">${c.details ? `Checked ${esc(c.details.lastChecked || '')}` : 'Not checked'}</span></div></div>
          <button type="button" class="btn secondary small" data-edit="${esc(id)}">Edit</button></div>`;
      }, { empty: emptyState('search', 'No programmes match.') });
    };
    $('#aq', pane).addEventListener('input', (e) => { q = e.target.value; render(); });
    $('#only', pane).addEventListener('change', (e) => { only = e.target.checked; render(); });
    $('#add', pane).addEventListener('click', () => drawEditor(null));
    $('#alist', pane).addEventListener('click', (e) => { const b = e.target.closest('[data-edit]'); if (b) drawEditor(b.dataset.edit); });
    render();
  }

  // ---------------------------------------------------------------- editor
  function drawEditor(id) {
    const isNew = id == null;
    const c = isNew ? { data: { ...BLANK_PROGRAM }, details: null, hidden: false } : current(id);
    const p = c.data;
    const d = c.details || {};
    // Visitors see the checked name and intakes when there are any, so those are what the form shows.
    const shownName = d.currentName || p.name;
    const shownIntakes = d.intakes || p.intakes;
    const field = (name, label, value, attrs = '') => `<div class="field"><label for="f-${name}">${label}</label><input class="input" id="f-${name}" name="${name}" value="${esc(value ?? '')}" ${attrs}></div>`;
    const number = (name, label, value, step = 1) => field(name, label, value, `type="number" min="0" step="${step}" inputmode="decimal"`);
    const select = (name, label, options, value) => `<div class="field"><label for="f-${name}">${label}</label><select class="input" id="f-${name}" name="${name}">${options.map(([v, l]) => opt(v, l, value)).join('')}</select></div>`;
    const area = (name, label, value, rows = 3) => `<div class="field"><label for="f-${name}">${label}</label><textarea class="input" id="f-${name}" name="${name}" rows="${rows}">${esc(value ?? '')}</textarea></div>`;
    const deadlineRow = (x = {}) => `<div class="row deadline">
      <select class="input" data-k="semester" aria-label="Semester">${opt('Winter', 'Winter', x.semester)}${opt('Summer', 'Summer', x.semester)}</select>
      <input class="input" data-k="opens" aria-label="Opens, month-day" placeholder="Opens MM-DD" pattern="\\d{2}-\\d{2}" value="${esc(x.opens ?? '')}">
      <input class="input" data-k="closes" aria-label="Closes, month-day" placeholder="Closes MM-DD" pattern="\\d{2}-\\d{2}" value="${esc(x.closes ?? '')}">
      <input class="input" data-k="year" type="number" aria-label="Year the semester starts" placeholder="Year, if named" value="${esc(x.year ?? '')}">
      <select class="input" data-k="via" aria-label="Apply through">${VIA.map(([v, l]) => opt(v, l, x.via)).join('')}</select>
      <button type="button" class="icon-btn" data-remove aria-label="Remove this deadline">${icon('trash-2')}</button></div>`;
    const subjects = [...new Set([...base.values()].map((x) => x.field))].sort();
    box.innerHTML = `<form class="stack" id="editor" novalidate>
      <div class="row" style="justify-content:space-between"><h2 style="margin:0">${isNew ? 'Add a programme' : esc(shownName)}</h2><button type="button" class="btn ghost" id="back">Back to the list</button></div>
      <div class="card stack"><h3>Basics</h3><div class="split">
        ${field('name', 'Name', shownName)}${field('university', 'University', p.university)}${field('city', 'City', p.city)}${field('state', 'State', p.state)}
        ${select('uniType', 'University type', [...new Set(['University', 'University of Applied Sciences', 'Private University', p.uniType])].map((x) => [x, x]), p.uniType)}
        ${select('degree', 'Degree', [['Master', 'Master'], ['Bachelor', 'Bachelor']], p.degree)}
        ${field('field', 'Subject', p.field, 'list="subjects"')}<datalist id="subjects">${subjects.map((s) => `<option value="${esc(s)}">`).join('')}</datalist>
        ${field('language', 'Taught in', p.language)}${number('durationSemesters', 'Semesters (0 if unknown)', p.durationSemesters)}${number('ects', 'Total ECTS (0 if unknown)', p.ects)}</div>
        ${field('website', 'Programme page', p.website, 'type="url"')}
        <div class="row">${['Winter', 'Summer'].map((s) => `<label class="toggle"><input type="checkbox" name="intakes" value="${s}" ${shownIntakes.includes(s) ? 'checked' : ''}> ${s} intake</label>`).join('')}</div></div>
      <div class="card stack"><h3>Facts from the official page</h3>
        <p class="muted small">Fill in only what the university's own page says. Leave a field empty when you don't know it: the site then shows "Not known".${d.lastChecked ? ` Last checked ${esc(d.lastChecked)}.` : ''}</p>
        ${field('source', 'Link to the official page', d.source, 'type="url"')}
        <div><b>Deadlines for non-EU students</b><p class="muted small" style="margin:4px 0 0">For each: semester, opening day, closing day (month-day, for example 07-15), the year if the page names one, and how to apply.</p><div class="stack" id="deadlines" style="margin-top:8px">${(d.deadlines || []).map(deadlineRow).join('')}</div>
          <button type="button" class="btn secondary small" id="addDeadline" style="margin-top:8px">${icon('plus')} Add a deadline</button></div>
        <div class="split">${select('applyVia', 'Apply through', VIA, d.applyVia)}${number('ieltsMin', 'IELTS (minimum)', d.ieltsMin, 0.5)}${number('toeflMin', 'TOEFL iBT (minimum)', d.toeflMin)}${field('englishLevel', 'English level, for example B2', d.englishLevel)}
          ${number('minGermanGrade', 'Minimum grade, German scale', d.minGermanGrade, 0.1)}${number('tuitionPerSemester', 'Tuition per semester in € (0 = none)', d.tuitionPerSemester)}
          ${number('semesterContribution', 'Semester fee in €', d.semesterContribution)}${number('applicationFee', 'Application fee in € (0 = none)', d.applicationFee)}</div>
        ${area('background', 'Required background', d.background)}
        ${area('ectsRequired', 'Required ECTS, one per line, for example: 18 Mathematics', (d.ectsRequired || []).map((x) => `${x.ects} ${x.area}`).join('\n'))}
        ${area('note', 'Note for students', d.note, 2)}
        <label class="toggle"><input type="checkbox" name="discontinued" ${d.discontinued ? 'checked' : ''}> No longer offered</label>
        <label class="toggle"><input type="checkbox" name="checkedToday"> I checked these facts on the official page today</label></div>
      <div class="card stack"><label class="toggle"><input type="checkbox" name="hidden" ${c.hidden ? 'checked' : ''}> Hide this programme from the website and app</label>
        <ul class="form-error" id="problems" role="alert"></ul>
        <div class="row"><button class="btn">Save draft</button>${!isNew && edits.has(id) ? '<button type="button" class="btn secondary" id="undo">Remove my changes</button>' : ''}</div>
        <p class="muted small">Saved drafts go live when you publish.</p></div></form>`;
    window.scrollTo({ top: 0 });
    const form = $('#editor', box);
    const show = (list) => { $('#problems', form).innerHTML = list.map((x) => `<li>${esc(x)}</li>`).join(''); };
    $('#back', form).addEventListener('click', draw);
    $('#addDeadline', form).addEventListener('click', () => $('#deadlines', form).insertAdjacentHTML('beforeend', deadlineRow()));
    $('#deadlines', form).addEventListener('click', (e) => e.target.closest('[data-remove]')?.closest('.deadline').remove());
    $('#undo', form)?.addEventListener('click', async (e) => {
      e.currentTarget.disabled = true;
      try {
        await store(id, null);
        toast('Your changes are removed');
        draw();
      } catch (err) { failed(err, show); $('#undo', form).disabled = false; }
    });

    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const v = Object.fromEntries(new FormData(form));
      const str = (k) => (v[k] || '').trim();
      const numOr = (k, empty) => (str(k) === '' ? empty : Number(str(k)));
      const newId = isNew ? slug(`${str('university')} ${str('name')}`) : id;
      const data = { ...p, id: newId, intakes: $$('[name="intakes"]:checked', form).map((x) => x.value), durationSemesters: numOr('durationSemesters', 0), ects: numOr('ects', 0) };
      for (const k of ['name', 'university', 'city', 'state', 'uniType', 'degree', 'field', 'language', 'website']) data[k] = str(k);
      const newName = data.name !== shownName;
      const newIntakes = !same([...data.intakes].sort(), [...shownIntakes].sort());
      if (!newName) data.name = p.name;
      if (!newIntakes) data.intakes = p.intakes;
      const oldEcts = new Map((d.ectsRequired || []).map((x) => [x.area, x.group]));
      const badEcts = [];
      const facts = {
        ...d, id: newId, source: str('source'), applyVia: str('applyVia') || null, englishLevel: str('englishLevel') || null,
        background: str('background') || null, note: str('note') || null, discontinued: Boolean(v.discontinued),
        ...Object.fromEntries(['ieltsMin', 'toeflMin', 'minGermanGrade', 'tuitionPerSemester', 'semesterContribution', 'applicationFee'].map((k) => [k, numOr(k, null)])),
        deadlines: $$('.deadline', form).map((r, i) => {
          const g = (k) => $(`[data-k="${k}"]`, r).value.trim();
          const label = d.deadlines?.[i]?.closes === g('closes') ? d.deadlines[i].label : undefined;
          return { semester: g('semester'), opens: g('opens') || null, closes: g('closes'), via: g('via') || null, year: g('year') ? Number(g('year')) : null, ...(label && { label }) };
        }),
        ectsRequired: str('ectsRequired').split('\n').map((x) => x.trim()).filter(Boolean).map((line) => {
          const m = line.match(/^(\d+(?:\.\d+)?)\s+(.+)$/);
          if (!m) { badEcts.push(line); return null; }
          // "group" lets the finder match a student's courses; a new area has none yet.
          return { area: m[2], group: oldEcts.get(m[2]) || (/\btotal\b/i.test(m[2]) ? 'total' : 'other'), ects: Number(m[1]) };
        }).filter(Boolean),
      };
      if (newName) facts.currentName = null;
      if (newIntakes) facts.intakes = data.intakes;
      if (facts.tuitionPerSemester !== (d.tuitionPerSemester ?? null)) { facts.tuitionMin = null; facts.tuitionNote = null; }
      const factFields = Object.keys(facts).filter((k) => !['id', 'lastChecked', 'discontinued', 'deadlines', 'ectsRequired', 'sources', 'origin', 'intakes', 'currentName', 'tuitionMin', 'tuitionNote'].includes(k));
      const anyFacts = facts.discontinued || facts.deadlines.length || facts.ectsRequired.length || factFields.some((k) => facts[k] != null && facts[k] !== '');
      const norm = (x) => sorted({ tuitionMin: null, tuitionNote: null, ...x, currentName: null, intakes: null, deadlines: (x.deadlines || []).map((y) => ({ opens: null, via: null, year: null, ...y })) });
      const factsChanged = anyFacts && !same(norm(facts), norm({ ectsRequired: [], discontinued: false, ...d }));
      const wrong = [];
      if (badEcts.length) wrong.push(`Start this ECTS line with a number: ${badEcts[0]}`);
      if (isNew && current(newId).data) wrong.push('This university already has a programme with that name');
      if (factsChanged && !v.checkedToday) wrong.push('You changed facts: tick the box to confirm that you checked them on the official page today');
      if (v.checkedToday && anyFacts) {
        facts.lastChecked = new Date().toISOString().slice(0, 10);
        delete facts.savedCopy;
        // Facts read on the university's page no longer come from DAAD; facts read on DAAD's page still do.
        if (!/^https?:\/\/([^/]+\.)?daad\.de(\/|$)/i.test(facts.source)) delete facts.origin;
        if (!facts.sources?.includes(facts.source)) facts.sources = [facts.source];
      }
      const old = edits.get(id);
      const hidden = Boolean(v.hidden);
      const edit = {
        // A hidden programme leaves the website's files, so its edit keeps everything needed to bring it back.
        data: isNew || hidden || old?.data || !same(data, p) ? data : null,
        details: anyFacts && (factsChanged || v.checkedToday || hidden || old?.details || (c.details && (newName || newIntakes))) ? facts : null,
        hidden,
      };
      wrong.push(...problems({ id: newId, ...edit }));
      show(wrong);
      if (wrong.length) return;
      if (!edit.data && !edit.details && !edit.hidden && !old) { toast('Nothing changed'); return; }
      const button = e.submitter || $('.btn:not([type])', form);
      button.disabled = true;
      try {
        await store(newId, edit);
        toast('Draft saved');
        draw();
      } catch (err) { failed(err, show); button.disabled = false; }
    });
  }

  const failed = (err, show) => {
    console.warn(err.code || err);
    show([err.code === 'permission-denied' ? 'The database refused this. Publish the newest firestore.rules in the Firebase console.' : 'That was not saved. Check your connection and try again.']);
  };

  /** Saves or removes one edit and keeps the previous version in its history. */
  async function store(id, edit) {
    const batch = f.writeBatch(db);
    const old = edits.get(id);
    if (old) batch.set(f.doc(f.collection(db, 'programs', id, 'history')), { old: { data: old.data, details: old.details, hidden: old.hidden }, changedBy: uid, changedAt: f.serverTimestamp() });
    if (edit) batch.set(doc('programs', id), { ...edit, updatedAt: f.serverTimestamp(), updatedBy: uid });
    else batch.delete(doc('programs', id));
    await batch.commit();
    edit ? edits.set(id, edit) : edits.delete(id);
  }

  // ---------------------------------------------------------------- reports
  function drawReports(pane) {
    if (!reports.length) { pane.innerHTML = emptyState('messages-square', 'No reports yet. Signed-in students can report a mistake on any programme page.'); return; }
    pane.innerHTML = reports.map((r) => `<div class="card stack"><div><b>${esc(nameOf(r.programId))}</b> <span class="tag ${r.status === 'open' ? 'gold' : ''}">${{ open: 'Open', accepted: 'Fixed', rejected: 'Dismissed' }[r.status]}</span><div class="muted small">${dateText(r.createdAt)}</div></div>
      <p style="margin:0;white-space:pre-line">${esc(r.message)}</p>${/^https?:\/\//.test(r.sourceUrl || '') ? `<p class="small" style="margin:0">Student's link: <a href="${esc(r.sourceUrl)}" target="_blank" rel="noopener noreferrer">${esc(r.sourceUrl)}</a></p>` : ''}
      <div class="row">${current(r.programId).data ? `<button type="button" class="btn secondary small" data-edit="${esc(r.programId)}">Edit programme</button>` : ''}
        ${r.status === 'open' ? `<button type="button" class="btn small" data-set="accepted" data-id="${esc(r.id)}">Mark as fixed</button><button type="button" class="btn ghost small" data-set="rejected" data-id="${esc(r.id)}">Dismiss</button>` : ''}</div></div>`).join('');
    pane.addEventListener('click', async (e) => {
      const b = e.target.closest('button');
      if (!b) return;
      if (b.dataset.edit) { drawEditor(b.dataset.edit); return; }
      b.disabled = true;
      try {
        await f.updateDoc(doc('corrections', b.dataset.id), { status: b.dataset.set });
        reports.find((r) => r.id === b.dataset.id).status = b.dataset.set;
        draw();
      } catch (err) { console.warn(err.code || err); toast('That was not saved. Try again.'); b.disabled = false; }
    });
  }

  // ---------------------------------------------------------------- publish
  function drawPublish(pane) {
    const ids = waiting();
    pane.innerHTML = `<div class="card stack"><h2>${ids.length ? `${plural(ids.length, 'change')} ready to publish` : 'Everything is published'}</h2>
        ${ids.length ? `<ul>${ids.slice(0, 50).map((id) => `<li>${esc(nameOf(id))}: ${!edits.has(id) ? 'changes removed' : edits.get(id).hidden ? 'hidden' : 'edited'}</li>`).join('')}</ul>${ids.length > 50 ? `<p>and ${ids.length - 50} more</p>` : ''}` : ''}
        <p class="muted small">${live.at ? `Last published ${dateText(live.at)}. ` : ''}Publishing updates the website, the app's data and the pages for Google in about two minutes. Each time counts as one Netlify deploy, so publish several changes together.</p>
        <p class="form-error" role="alert"></p>
        <div class="row"><button type="button" class="btn" id="publish" ${hook && ids.length ? '' : 'disabled'}>Publish now</button>${hook && !ids.length ? '<button type="button" class="btn secondary" id="rebuild">Start the build again</button>' : ''}</div></div>
      <details class="card" ${hook ? '' : 'open'}><summary>${hook ? 'Change the Netlify build address' : 'One-time setup: connect the Publish button'}</summary>
        <form class="stack" id="hookForm" style="margin-top:12px"><ol><li>In Netlify, open the bd2germany project, then Project configuration, Build &amp; deploy, Build hooks.</li><li>Add a build hook named Admin for the branch main.</li><li>Paste its address here. Keep it private: anyone who has it can start builds.</li></ol>
          <div class="field"><label for="hook">Build hook address</label><input class="input" id="hook" type="url" autocomplete="off" placeholder="https://api.netlify.com/build_hooks/…" required></div>
          <p class="form-error" role="alert"></p><button class="btn secondary">Save address</button></form></details>`;
    const err = $('.form-error', pane);
    // no-cors: Netlify starts the build but doesn't let a web page read its answer.
    const build = () => fetch(hook, { method: 'POST', mode: 'no-cors' });
    $('#publish', pane).addEventListener('click', async (e) => {
      const b = e.currentTarget;
      const list = [...edits].map(plain);
      const bad = list.find((x) => problems(x).length);
      if (bad) { err.textContent = `${nameOf(bad.id)}: ${problems(bad)[0]}`; return; }
      const json = JSON.stringify(list);
      if (json.length >= 900000) { err.textContent = 'There are too many edits for one publish. Ask for the edits to be moved into the programme files first.'; return; }
      b.disabled = true;
      try {
        await f.setDoc(doc('published', 'programs'), { json, updatedAt: f.serverTimestamp() });
        live = { edits: list, at: { toDate: () => new Date() } };
      } catch (x) { console.warn(x.code || x); err.textContent = 'Nothing was published. Check your connection and try again.'; b.disabled = false; return; }
      try { await build(); toast('Published. The site updates in about two minutes.'); draw(); } catch {
        draw();
        $('.form-error', box).textContent = 'Your changes are saved, but the site build did not start. Use "Start the build again".';
      }
    });
    $('#rebuild', pane)?.addEventListener('click', () => build().then(() => toast('Build started'), () => { err.textContent = 'The build did not start. Check your connection.'; }));
    $('#hookForm', pane).addEventListener('submit', async (e) => {
      e.preventDefault();
      const value = $('#hook', pane).value.trim();
      const msg = $('.form-error', e.target);
      if (!/^https:\/\/api\.netlify\.com\/build_hooks\/[A-Za-z0-9]+$/.test(value)) { msg.textContent = 'The address should look like https://api.netlify.com/build_hooks/ followed by letters and numbers.'; return; }
      try { await f.setDoc(doc('settings', 'deploy'), { hook: value }); hook = value; toast('Saved'); draw(); } catch (x) { console.warn(x.code || x); msg.textContent = 'That was not saved. Try again.'; }
    });
  }

  draw();
}
