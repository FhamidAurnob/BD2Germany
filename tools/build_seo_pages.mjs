// Writes one plain HTML page per programme so Google can index them (the main site is a
// single page with #/ links, which search engines treat as one page).
//
//   docs/programs/index.html                   all subjects
//   docs/programs/subjects/<name>/index.html   the programmes in one subject
//   docs/programs/<id>/index.html              one programme
//   docs/sitemap.xml                  the list search engines read
//
// Netlify runs this on every deploy (see netlify.toml), so the pages always match
// docs/data/programs.json (estimates) and docs/data/program-details.json (facts checked on an
// official page, optional). They are not committed. Run locally:  node tools/build_seo_pages.mjs
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const docs = join(root, 'docs');
const SITE = 'https://bd2germany.netlify.app';

const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
const httpUrl = (u) => (/^https?:\/\//i.test(u || '') ? u : '');
// JSON inside <script> must not be able to close the tag.
const jsonLd = (o) => `<script type="application/ld+json">${JSON.stringify(o).replace(/</g, '\\u003c')}</script>`;
const byName = (a, b) => a.localeCompare(b, 'en');

// Rows listed from DAAD's database hold only name, place, language, intake and duration. Their
// tuition, fee, ECTS and uni-assist values are 0/false fillers, so they are shown as unknown.
const isDaad = (p) => /^https?:\/\/([a-z0-9-]+\.)*daad\.de\//i.test(p.website || '');

const all = JSON.parse(readFileSync(join(docs, 'data', 'programs.json'), 'utf8')).programs;
const programs = all.filter((p) => p.id !== 'subjects' && /^[a-z0-9][a-z0-9-]*$/i.test(p.id));

/** Checked facts by programme id. An entry counts only with an official source and a check date. */
const detailsFile = join(docs, 'data', 'program-details.json');
const checked = new Map((existsSync(detailsFile) ? JSON.parse(readFileSync(detailsFile, 'utf8')).details : [])
  .filter((d) => httpUrl(d.source) && /^\d{4}-\d{2}-\d{2}$/.test(d.lastChecked || ''))
  .map((d) => [d.id, d]));
const isVerified = (p) => checked.has(p.id);

const fields = [...new Set(programs.map((p) => p.field))].sort(byName);
/** "Computer Science & IT" -> "computer-science-it"; a number keeps two subjects from sharing a page. */
const slugs = new Map();
for (const f of fields) {
  const base = f.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'other';
  let slug = base;
  for (let n = 2; [...slugs.values()].includes(slug); n++) slug = `${base}-${n}`;
  slugs.set(f, slug);
}
const fieldPath = (f) => `/programs/subjects/${slugs.get(f)}/`;

// Every page is docs/index.html with its own <head> text and content, so a redesign carries over.
// If a marker below disappears from index.html the build stops, instead of publishing broken pages.
function swap(html, pattern, replacement, what) {
  if (!pattern.test(html)) throw new Error(`docs/index.html no longer has ${what}; update tools/build_seo_pages.mjs`);
  return html.replace(pattern, () => replacement);
}
const shell = [
  [/<div id="splash"[\s\S]*?<\/button>\s*<\/div>/, '', 'the splash screen'],
  // The menu works as on the main site. Its links and search open the main site's own pages.
  [/<script type="module" src="js\/app\.js"><\/script>/, `<script type="module">
    import { initNav } from '/js/nav.js';
    import { countPage, watchErrors } from '/js/usage.js';
    initNav()('/program/'); // highlights Programmes
    watchErrors();
    countPage(location.pathname);
    addEventListener('hashchange', () => { location.href = '/' + location.hash; });
  </script>`, 'the app.js script'],
].reduce((html, [pattern, replacement, what]) => swap(html, pattern, replacement, what), readFileSync(join(docs, 'index.html'), 'utf8'));

// <base href="/"> makes the shared links ("css/style.css", "#/programs") work from any folder.
function page({ path, title, description, ld, body }) {
  const head = `<title>${esc(title)}</title>
  <base href="/">
  <link rel="canonical" href="${SITE}${path}">
  <meta property="og:type" content="website">
  <meta property="og:site_name" content="BD2Germany">
  <meta property="og:title" content="${esc(title)}">
  <meta property="og:description" content="${esc(description)}">
  <meta property="og:url" content="${SITE}${path}">
  ${jsonLd(ld)}`;
  let html = swap(shell, /<title>[^<]*<\/title>/, head, 'a title');
  html = swap(html, /<meta name="description"[^>]*>/, `<meta name="description" content="${esc(description)}">`, 'a description');
  return swap(html, /<main id="app"[^>]*><\/main>/, `<main id="app" tabindex="-1">${body}</main>`, 'an empty <main id="app">');
}

const hero = (title, text, back) => `<header class="page-head">${back}<h1>${title}</h1><p>${text}</p></header>`;
const breadcrumbs = (items) => ({
  '@type': 'BreadcrumbList',
  itemListElement: items.map(([name, path], i) => ({ '@type': 'ListItem', position: i + 1, name, item: SITE + path })),
});
const row = (label, value) => (value == null || value === '' ? '' : `<div><small>${label}</small><b>${esc(value)}</b></div>`);
const euro = (n) => `€${Number(n).toLocaleString('en-US')}`;

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
/** "07-15" -> "15 Jul" */
const day = (md) => { const [m, d] = (md || '').split('-').map(Number); return MONTHS[m - 1] && d ? `${d} ${MONTHS[m - 1]}` : ''; };
const VIA = { 'uni-assist': 'uni-assist', direct: 'the university', vpd: 'the university, with a VPD from uni-assist' };
const fee = (n) => (n == null ? '' : n === 0 ? 'None' : euro(n));

/** Only what the official page confirmed. Anything missing there is left out, never guessed. */
function checkedFacts(d) {
  const deadline = (x) => {
    const [from, to] = [day(x.opens), day(x.closes)];
    const dates = from && to ? `${from} to ${to}` : to ? `Until ${to}` : from ? `Opens ${from}` : '';
    return dates && row(`${esc(x.semester)}${x.year ? ` ${esc(x.year)}` : ' (every year)'}${x.via ? ` · ${esc(VIA[x.via] || x.via)}` : ''}`, dates);
  };
  return `${(d.deadlines || []).map(deadline).join('')}
        ${row('Apply through', VIA[d.applyVia])}
        ${row('IELTS (min.)', d.ieltsMin)}${row('TOEFL (min.)', d.toeflMin)}${row('English', d.englishLevel)}
        ${row('German grade (min.)', d.minGermanGrade)}
        ${row('Tuition / semester', fee(d.tuitionPerSemester) || (d.tuitionMin ? `From ${euro(d.tuitionMin)}` : ''))}${row('Semester fee', fee(d.semesterContribution))}${row('Application fee', fee(d.applicationFee))}
        ${(d.ectsRequired || []).map((x) => row(`ECTS in ${esc(x.area)}`, x.ects)).join('')}`;
}

function estimatedFacts(p) {
  return `${row('Winter deadline', p.winterDeadline)}${row('Summer deadline', p.summerDeadline)}
        ${row('Tuition / semester', fee(p.tuitionPerSemester))}
        ${row('Semester fee', p.semesterContribution ? `≈ ${euro(p.semesterContribution)}` : '')}
        ${row('IELTS (min.)', p.ieltsMin)}${row('German', p.germanLevel)}
        ${row('Application', p.uniAssist == null ? '' : p.uniAssist ? 'Through uni-assist' : 'Directly to the university')}`;
}

function programPage(p) {
  const path = `/programs/${p.id}/`;
  const d = checked.get(p.id);
  const source = d ? d.source : httpUrl(p.website);
  const intakes = (p.intakes || []).join(' and ');
  const title = `${p.name}, ${p.university} | BD2Germany`;
  // No fees or deadlines here: a search result has no room for the "not verified" warning.
  const description = `${p.name} at ${p.university} in ${p.city}, Germany: ${p.degree.toLowerCase()}'s in ${p.field}, taught in ${p.language}${intakes ? `, ${intakes.toLowerCase()} intake` : ''}. For students from Bangladesh.`;
  const status = d?.discontinued
    ? `<div class="notice"><div><b>This programme may no longer be offered.</b> Its page was missing or closed when we checked on ${esc(d.lastChecked)}. Ask the university before you plan with it.</div></div>`
    : d
    ? `<div class="notice info"><div><b>${d.savedCopy ? 'Read from a saved copy' : `Checked on ${esc(d.lastChecked)}`}</b>${d.savedCopy ? ' of' : ' against'} <a href="${esc(source)}" rel="noopener">${d.origin === 'daad' ? "the programme's page at DAAD" : 'the official page'}</a>. Details can still change, so confirm there before you apply.</div></div>`
    : isDaad(p)
    ? `<div class="notice info"><div><b>Basic listing.</b> We don't have the deadlines, tuition fees, IELTS score or entry requirements yet, so check them with the university before you apply.</div></div>`
    : `<div class="notice"><div><b>Not verified yet.</b> The figures below are estimates, not confirmed requirements. Deadlines, fees and requirements change every year, so rely only on ${source ? `<a href="${esc(source)}" rel="noopener">the university's official page</a>` : "the university's official page"}.</div></div>`;
  const related = programs.filter((x) => x !== p && x.field === p.field && x.degree === p.degree).slice(0, 6);
  const body = `${hero(esc(p.name), `${esc(p.degree)} in ${esc(p.field)}. ${esc([p.university, p.city, p.state].filter(Boolean).join(', '))}`, `<a class="back" href="${fieldPath(p.field).slice(1)}">${esc(p.field)}</a>`)}
    <div class="wrap stack">
      ${status}
      ${d ? `<div class="card"><h2>Checked facts</h2><div class="kv">
        ${checkedFacts(d)}
      </div>${[d.currentName && `Now called ${d.currentName}.`, d.tuitionNote, d.note].filter(Boolean).map((x) => `<p class="muted small">${esc(x)}</p>`).join('')}</div>` : ''}
      <div class="card"><h2>${d ? 'Other details (not checked)' : isDaad(p) ? 'Key facts' : 'Estimated key facts'}</h2><div class="kv">
        ${row('Taught in', p.language)}${row('Intake', intakes)}
        ${row('Duration', p.durationSemesters ? `${p.durationSemesters} semesters` : '')}${row('ECTS', p.ects || '')}
        ${d || isDaad(p) ? '' : estimatedFacts(p)}
      </div></div>
      <div class="card"><h2>Requirements</h2><p>${esc(d ? d.background : p.requirements) || 'Not available yet. See the official page.'}</p>
        <div class="row">
          ${source ? `<a class="btn" href="${esc(source)}" rel="noopener">${(d ? d.origin === 'daad' : isDaad(p)) ? 'DAAD page' : 'Official page'}</a>` : ''}
          <a class="btn secondary" href="#/program/${encodeURIComponent(p.id)}">Save or track this programme</a>
          <a class="btn secondary" href="#/vpd">Convert my CGPA</a>
        </div></div>
      ${isDaad(p) ? `<p class="source">Original source of ${d ? 'the unchecked details' : 'this listing'}: ${DAAD_SOURCE} (<a href="${esc(p.website)}" rel="noopener">this programme's entry</a>)${p.lastChecked ? `, as of ${esc(p.lastChecked)}` : ''}. The programme may have changed since then.</p>` : ''}
      ${related.length ? `<div class="card"><h2>More in ${esc(p.field)}</h2><ul>${related.map((x) => `<li><a href="programs/${x.id}/">${esc(x.name)}, ${esc(x.university)}</a></li>`).join('')}</ul></div>` : ''}
    </div>`;
  const ld = {
    '@context': 'https://schema.org',
    '@graph': [
      {
        '@type': 'EducationalOccupationalProgram',
        name: p.name,
        ...(source && { url: source }),
        provider: { '@type': 'CollegeOrUniversity', name: p.university, address: { '@type': 'PostalAddress', addressLocality: p.city, addressCountry: 'DE' } },
      },
      breadcrumbs([['Home', '/'], ['Programmes', '/programs/'], [p.field, fieldPath(p.field)], [p.name, path]]),
    ],
  };
  return page({ path, title, description, ld, body });
}

// DAAD's permission asks for clear credit and a link to its database wherever its data appears.
const DAAD_SOURCE = '<a href="https://www.daad.de/international-programmes" rel="noopener">DAAD International Programmes database</a>';

const uniCount = (list) => new Set(list.map((p) => p.university)).size;
const plural = (n, word) => `${n} ${word}${n === 1 ? '' : 's'}`;

function indexPage() {
  const body = `${hero('Study programmes in Germany', `${programs.length} programmes at ${uniCount(programs)} German universities, for students from Bangladesh. Choose your subject.`, '<a class="back" href="/">Home</a>')}
    <div class="wrap stack">
      <div class="notice"><div><b>${programs.filter(isVerified).length} of ${programs.length} programmes are fully checked</b> against an official page. Confirm deadlines, fees and requirements with the university before you apply.</div></div>
      <div class="card"><h2>Subjects</h2><ul>${fields.map((f) => `<li><a href="${fieldPath(f).slice(1)}">${esc(f)}</a> (${programs.filter((p) => p.field === f).length})</li>`).join('')}</ul></div>
      <p class="source">Original source of ${programs.filter(isDaad).length} listings: ${DAAD_SOURCE}.</p>
    </div>`;
  return page({
    path: '/programs/',
    title: 'Study programmes in Germany for Bangladeshi students | BD2Germany',
    description: `Browse ${programs.length} bachelor's and master's programmes at ${uniCount(programs)} German universities by subject.`,
    ld: { '@context': 'https://schema.org', '@graph': [breadcrumbs([['Home', '/'], ['Programmes', '/programs/']])] },
    body,
  });
}

function fieldPage(f) {
  const list = programs.filter((p) => p.field === f).sort((a, b) => byName(a.name, b.name));
  const path = fieldPath(f);
  const summary = `${plural(list.length, 'programme')} at ${plural(uniCount(list), 'German universit').replace(/universits$/, 'universities').replace(/universit$/, 'university')}`;
  const group = (degree) => {
    const items = list.filter((p) => p.degree === degree);
    return items.length ? `<div class="card"><h2>${degree}'s</h2><ul>${items.map((p) => `<li><a href="programs/${p.id}/">${esc(p.name)}</a>, ${esc(p.university)}, ${esc(p.city)}</li>`).join('')}</ul></div>` : '';
  };
  return page({
    path,
    title: `${f}: study in Germany | BD2Germany`,
    description: `${f}: ${summary}, for students from Bangladesh.`,
    ld: { '@context': 'https://schema.org', '@graph': [breadcrumbs([['Home', '/'], ['Programmes', '/programs/'], [f, path]])] },
    body: `${hero(`${esc(f)} in Germany`, `${summary}.`, '<a class="back" href="programs/">All subjects</a>')}
    <div class="wrap stack">${['Master', 'Bachelor'].map(group).join('')}${list.some(isDaad) ? `<p class="source">Original source of ${list.every(isDaad) ? 'these' : `${list.filter(isDaad).length} of these`} listings: ${DAAD_SOURCE}.</p>` : ''}</div>`,
  });
}

const out = join(docs, 'programs');
rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
writeFileSync(join(out, 'index.html'), indexPage());
for (const f of fields) {
  mkdirSync(join(docs, fieldPath(f)), { recursive: true });
  writeFileSync(join(docs, fieldPath(f), 'index.html'), fieldPage(f));
}
for (const p of programs) {
  mkdirSync(join(out, p.id), { recursive: true });
  writeFileSync(join(out, p.id, 'index.html'), programPage(p));
}

const url = (path, lastmod) => `  <url><loc>${SITE}${path}</loc>${lastmod ? `<lastmod>${lastmod}</lastmod>` : ''}</url>`;
writeFileSync(join(docs, 'sitemap.xml'), `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
${[url('/'), url('/programs/'), ...fields.map((f) => url(fieldPath(f))), ...programs.map((p) => url(`/programs/${p.id}/`, checked.get(p.id)?.lastChecked))].join('\n')}
</urlset>
`);
console.log(`seo: ${programs.length} programme pages, ${fields.length} subject pages (${all.length - programs.length} rows skipped)`);
