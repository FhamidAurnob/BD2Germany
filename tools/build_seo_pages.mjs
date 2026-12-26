// Writes one plain HTML page per programme so Google can index them (the main site is a
// single page with #/ links, which search engines treat as one page).
//
//   docs/programs/index.html          every programme, grouped by field
//   docs/programs/<id>/index.html     one programme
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

// DAAD does not allow its programme data to be stored or redistributed, so rows that come
// from its database never get a public page.
const isDaad = (p) => /daad\.de/i.test(JSON.stringify(p));

const all = JSON.parse(readFileSync(join(docs, 'data', 'programs.json'), 'utf8')).programs;
const programs = all.filter((p) => !isDaad(p) && /^[a-z0-9][a-z0-9-]*$/i.test(p.id));

/** Checked facts by programme id. An entry counts only with an official source and a check date. */
const detailsFile = join(docs, 'data', 'program-details.json');
const checked = new Map((existsSync(detailsFile) ? JSON.parse(readFileSync(detailsFile, 'utf8')).details : [])
  .filter((d) => httpUrl(d.source) && !isDaad(d) && /^\d{4}-\d{2}-\d{2}$/.test(d.lastChecked || ''))
  .map((d) => [d.id, d]));
const isVerified = (p) => checked.has(p.id);

// Reuse the site's own <head> links, top bar and footer, so a redesign carries over.
const shell = readFileSync(join(docs, 'index.html'), 'utf8');
const grab = (re, fallback = '') => shell.match(re)?.[0] ?? fallback;
const links = (shell.match(/<link\b[^>]*>/g) || []).join('\n  ');
const topbar = grab(/<header class="topbar"[\s\S]*?<\/header>/, '<header class="topbar"><a class="brand" href="/">BD2Germany</a></header>');
const footer = grab(/<footer class="footer"[\s\S]*?<\/footer>/);

// <base href="/"> makes the shared links ("css/style.css", "#/programs") work from any folder.
function page({ path, title, description, ld, body }) {
  return `<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8">
  <base href="/">
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
  <title>${esc(title)}</title>
  <meta name="description" content="${esc(description)}">
  <link rel="canonical" href="${SITE}${path}">
  <meta property="og:type" content="website">
  <meta property="og:site_name" content="BD2Germany">
  <meta property="og:title" content="${esc(title)}">
  <meta property="og:description" content="${esc(description)}">
  <meta property="og:url" content="${SITE}${path}">
  ${links}
  ${jsonLd(ld)}
</head>
<body>
  ${topbar}
  <main>${body}</main>
  ${footer}
  <script>
    document.getElementById('menuBtn')?.addEventListener('click', (e) => {
      const open = document.getElementById('nav').classList.toggle('open');
      e.currentTarget.setAttribute('aria-expanded', String(open));
    });
  </script>
</body>
</html>
`;
}

const hero = (eyebrow, title, text, back) => `<section class="hero"><div class="hero-inner">
    ${back}<div class="eyebrow">${eyebrow}</div><h1>${title}</h1><p>${text}</p></div></section>`;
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
        ${row('Tuition / semester', fee(d.tuitionPerSemester))}${row('Semester fee', fee(d.semesterContribution))}${row('Application fee', fee(d.applicationFee))}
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
  const description = `${p.name} at ${p.university} in ${p.city}, Germany: ${p.degree.toLowerCase()}'s in ${p.field}, taught in ${p.language}${intakes ? `, ${intakes.toLowerCase()} intake` : ''}. Requirements and next steps for students from Bangladesh.`;
  const status = d
    ? `<div class="notice info"><span>✅</span><div><b>Checked on ${esc(d.lastChecked)}</b> against <a href="${esc(source)}" rel="noopener">the official page</a>. Details can still change, so confirm there before you apply.</div></div>`
    : `<div class="notice"><span>⚠️</span><div><b>Not verified yet.</b> The figures below are estimates, not confirmed requirements. Deadlines, fees and requirements change every year, so rely only on ${source ? `<a href="${esc(source)}" rel="noopener">the university's official page</a>` : "the university's official page"}.</div></div>`;
  const related = programs.filter((x) => x !== p && x.field === p.field && x.degree === p.degree).slice(0, 6);
  const body = `${hero(`${esc(p.degree)} · ${esc(p.field)}`, esc(p.name), `${esc(p.university)} · ${esc([p.city, p.state].filter(Boolean).join(', '))}`, '<a class="back" href="programs/">← All programmes</a>')}
    <div class="wrap stack">
      <div class="card">${status}</div>
      ${d ? `<div class="card"><h2>Checked facts</h2><div class="kv">
        ${checkedFacts(d)}
      </div>${d.note ? `<p class="muted small">${esc(d.note)}</p>` : ''}</div>` : ''}
      <div class="card"><h2>${d ? 'Other details (not checked)' : 'Estimated key facts'}</h2><div class="kv">
        ${row('Taught in', p.language)}${row('Intake', intakes)}
        ${row('Duration', p.durationSemesters ? `${p.durationSemesters} semesters` : '')}${row('ECTS', p.ects || '')}
        ${d ? '' : estimatedFacts(p)}
      </div></div>
      <div class="card"><h2>Requirements</h2><p>${esc(d ? d.background : p.requirements) || 'See the official page.'}</p>
        <div class="row">
          ${source ? `<a class="btn" href="${esc(source)}" rel="noopener">Official page ↗</a>` : ''}
          <a class="btn secondary" href="#/program/${encodeURIComponent(p.id)}">Save or track this programme</a>
          <a class="btn secondary" href="#/vpd">Convert my CGPA</a>
        </div></div>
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
      breadcrumbs([['Home', '/'], ['Programmes', '/programs/'], [p.name, path]]),
    ],
  };
  return page({ path, title, description, ld, body });
}

function indexPage() {
  const fields = [...new Set(programs.map((p) => p.field))].sort(byName);
  const unis = new Set(programs.map((p) => p.university)).size;
  const done = programs.filter(isVerified).length;
  const body = `${hero('Programmes', 'Study programmes in Germany', `${programs.length} programmes at ${unis} German universities, for students from Bangladesh.`, '<a class="back" href="/">← Home</a>')}
    <div class="wrap stack">
      <div class="card"><div class="notice"><span>ℹ️</span><div><b>${done} of ${programs.length} programmes are checked</b> against an official page. The rest are estimates: confirm everything with the university before you apply.</div></div></div>
      ${fields.map((f) => `<div class="card"><h2>${esc(f)}</h2><ul>${programs.filter((p) => p.field === f).sort((a, b) => byName(a.name, b.name)).map((p) => `<li><a href="programs/${p.id}/">${esc(p.name)}</a> · ${esc(p.university)}, ${esc(p.city)}</li>`).join('')}</ul></div>`).join('\n      ')}
    </div>`;
  return page({
    path: '/programs/',
    title: 'Study programmes in Germany for Bangladeshi students | BD2Germany',
    description: `Browse ${programs.length} bachelor's and master's programmes at ${unis} German universities by field of study, with requirements and links to the official pages.`,
    ld: { '@context': 'https://schema.org', '@graph': [breadcrumbs([['Home', '/'], ['Programmes', '/programs/']])] },
    body,
  });
}

const out = join(docs, 'programs');
rmSync(out, { recursive: true, force: true });
mkdirSync(out, { recursive: true });
writeFileSync(join(out, 'index.html'), indexPage());
for (const p of programs) {
  mkdirSync(join(out, p.id), { recursive: true });
  writeFileSync(join(out, p.id, 'index.html'), programPage(p));
}

const url = (path, lastmod) => `  <url><loc>${SITE}${path}</loc>${lastmod ? `<lastmod>${lastmod}</lastmod>` : ''}</url>`;
writeFileSync(join(docs, 'sitemap.xml'), `<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
${[url('/'), url('/programs/'), ...programs.map((p) => url(`/programs/${p.id}/`, checked.get(p.id)?.lastChecked))].join('\n')}
</urlset>
`);
console.log(`seo: ${programs.length} programme pages (${all.length - programs.length} of ${all.length} rows skipped)`);
