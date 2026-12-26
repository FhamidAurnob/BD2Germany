// The programme card used on every page, plus the saved-programmes list behind its bookmark.
import { $$, esc, euro, hostOf, icon, store, toast } from './ui.js';
import { daysLabel, programDeadlines, urgency } from './dates.js';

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
export const hasDetails = (p) => Boolean(p.winterDeadline || p.summerDeadline || p.ieltsMin || p.requirements);

/**
 * Tuition as text. Entries without details carry 0 for "unknown", so 0 only
 * means "no tuition" when the rest of the entry is filled in.
 */
export function tuitionText(p) {
  if (p.tuitionPerSemester > 0) return `${euro(p.tuitionPerSemester)} per semester`;
  return p.tuitionPerSemester === 0 && hasDetails(p) ? 'No tuition' : null;
}

const fact = (label, value, cls = '') => `<div><dt>${label}</dt><dd class="${cls}">${value}</dd></div>`;

export function programCard(p, isSaved = saved().has(p.id)) {
  const next = Object.fromEntries(programDeadlines(p).map((d) => [d.intake, d]));
  const deadline = (intake, text) => {
    const d = next[intake];
    return fact(`${intake} deadline`, d ? `${esc(text)} <span class="due ${urgency(d.days)}">${daysLabel(d.days)}</span>` : esc(text));
  };
  const tuition = tuitionText(p);
  const facts = [
    p.winterDeadline && deadline('Winter', p.winterDeadline),
    p.summerDeadline && deadline('Summer', p.summerDeadline),
    tuition && fact('Tuition', tuition, tuition === 'No tuition' ? 'ok' : ''),
    p.ieltsMin && fact('IELTS', `${Number(p.ieltsMin).toFixed(1)} or higher`),
    p.germanLevel && fact('German', esc(p.germanLevel)),
    p.competitiveGrade && fact('Typical grade', `About ${Number(p.competitiveGrade).toFixed(1)}`),
    hasDetails(p) && fact('Apply through', p.uniAssist ? 'uni-assist' : 'University'),
  ].filter(Boolean);
  const intakes = p.intakes || [];
  const summary = [p.degree, p.language, intakes.length ? `${intakes.join(' and ')} intake` : '', p.durationSemesters ? `${p.durationSemesters} semesters` : ''].filter(Boolean);
  return `<article class="card prog">
    <div class="head">
      <div><h3><a href="#/program/${encodeURIComponent(p.id)}">${esc(p.name)}</a></h3>
        <p class="uni">${esc([p.university, p.city].filter(Boolean).join(', '))}</p></div>
      <button type="button" class="icon-btn save ${isSaved ? 'on' : ''}" data-save="${esc(p.id)}" aria-pressed="${isSaved}" aria-label="Save ${esc(p.name)}">${icon('bookmark')}</button>
    </div>
    <ul class="summary">${summary.map((x) => `<li>${esc(x)}</li>`).join('')}</ul>
    ${facts.length ? `<dl class="facts">${facts.join('')}</dl>` : ''}
    ${hasDetails(p) ? '' : '<p class="missing">Deadlines, fees and language scores are not listed here yet. Open the programme for the official page.</p>'}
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
