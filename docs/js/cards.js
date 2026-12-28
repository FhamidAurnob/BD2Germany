// The programme card used on every page, plus the saved-programmes list behind its bookmark.
import { $$, esc, euro, hostOf, icon, store, toast } from './ui.js';
import { daysLabel, formatDate, programDeadlines, urgency } from './dates.js';
import { factsFor, viaLabel } from './facts.js';

export const saved = () => new Set(store.get('saved', []));
export function toggleSaved(id) {
  const s = saved();
  s.has(id) ? s.delete(id) : s.add(id);
  store.set('saved', [...s]);
  return s.has(id);
}

export const DAAD_URL = 'https://www.daad.de/international-programmes';
/** True when an entry comes from DAAD's database. DAAD allows this if every use names it as the source and links to it. */
export const fromDaad = (p) => /(^|\.)daad\.de$/.test(hostOf(p.website));
export const daadCredit = `<a href="${DAAD_URL}" target="_blank" rel="noopener">DAAD International Programmes</a>`;

/** True when an entry has real admission details, not just a name and a link. */
export const hasDetails = (p) => factsFor(p).status !== 'listing';

/** Tuition as text, or null when it isn't known. */
export function tuitionText(p) {
  const f = factsFor(p);
  if (f.tuitionPerSemester === 0) return 'No tuition';
  if (f.tuitionPerSemester != null) return `${euro(f.tuitionPerSemester)} per semester`;
  return f.tuitionMin != null ? `From ${euro(f.tuitionMin)} per semester` : null;
}

/** Where a programme's facts come from, in the same words on every page. */
export function statusTag(f) {
  const on = f.lastChecked ? ` ${esc(formatDate(new Date(`${f.lastChecked}T00:00`)))}` : '';
  if (f.status === 'verified' && f.savedCopy) return '<span class="tag">Read from a saved copy</span>';
  if (f.status === 'verified') return `<span class="tag green">${icon('check')} Checked${on}</span>`;
  if (f.status === 'daad') return `<span class="tag green">From DAAD${on}</span>`;
  return f.status === 'estimate' ? '<span class="tag soon">Unchecked estimate</span>' : '<span class="tag">Details not known yet</span>';
}

const fact = (label, value, cls = '') => `<div><dt>${label}</dt><dd class="${cls}">${value}</dd></div>`;

export function programCard(p, isSaved = saved().has(p.id)) {
  const f = factsFor(p);
  const tuition = tuitionText(p) ?? (f.tuitionNote && esc(f.tuitionNote));
  const facts = [
    ...programDeadlines(p).map((d) => fact(`${d.intake} deadline`, `${d.text} <span class="due ${urgency(d.days)}">${daysLabel(d.days)}</span>`)),
    tuition && fact('Tuition', tuition, tuition === 'No tuition' ? 'ok' : ''),
    f.ieltsMin && fact('IELTS', `${Number(f.ieltsMin).toFixed(1)} or higher`),
    p.germanLevel && fact('German', esc(p.germanLevel)),
    p.competitiveGrade && fact('Typical grade', `About ${Number(p.competitiveGrade).toFixed(1)}`),
    f.applyVia && fact('Apply through', viaLabel(f.applyVia)),
  ].filter(Boolean);
  const intakes = f.intakes;
  const summary = [p.degree, p.language, intakes.length ? `${intakes.join(' and ')} intake` : '', p.durationSemesters ? `${p.durationSemesters} semesters` : ''].filter(Boolean);
  return `<article class="card prog">
    <div class="head">
      <div><h3><a href="#/program/${encodeURIComponent(p.id)}">${esc(f.currentName || p.name)}</a></h3>
        <p class="uni">${esc([p.university, p.city].filter(Boolean).join(', '))}</p></div>
      <button type="button" class="icon-btn save ${isSaved ? 'on' : ''}" data-save="${esc(p.id)}" aria-pressed="${isSaved}" aria-label="Save ${esc(p.name)}">${icon('bookmark')}</button>
    </div>
    <ul class="summary">${summary.map((x) => `<li>${esc(x)}</li>`).join('')}</ul>
    ${facts.length ? `<dl class="facts">${facts.join('')}</dl>` : ''}
    ${hasDetails(p) ? `<div class="row tags">${statusTag(f)}</div>` : '<p class="missing">Deadlines, fees and language scores are not listed here yet. Open the programme for the official page.</p>'}
    ${fromDaad(p) ? `<p class="source">Source: ${daadCredit}</p>` : ''}
  </article>`;
}

/** Makes the bookmarks inside `root` work. `onChange(id, isSaved)` runs after each tap. */
export function bindSaves(root, onChange) {
  const handler = (e) => {
    const b = e.target.closest('[data-save]');
    if (!b) return;
    e.preventDefault();
    const on = toggleSaved(b.dataset.save);
    $$('[data-save]', root).filter((x) => x.dataset.save === b.dataset.save).forEach((x) => { x.classList.toggle('on', on); x.setAttribute('aria-pressed', on); });
    toast(on ? 'Saved to your dashboard' : 'Removed from saved');
    onChange?.(b.dataset.save, on);
  };
  root.addEventListener('click', handler);
  return () => root.removeEventListener('click', handler);
}
