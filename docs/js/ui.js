// Shared building blocks for every page: DOM helpers, browser storage, icons,
// page header, loading placeholders and long lists. Pages import from here.
import { ICONS } from './icons.js';

export const $ = (sel, root = document) => root.querySelector(sel);
export const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
export const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
export const num = (v) => { const n = parseFloat(String(v).replace(',', '.')); return Number.isFinite(n) ? n : null; };
export const euro = (n) => `€${Number(n).toLocaleString('en-US')}`;
export const plural = (n, one, many = `${one}s`) => `${n.toLocaleString('en-US')} ${n === 1 ? one : many}`;
export const safeUrl = (u) => (/^https?:\/\//i.test(u || '') ? u : '');
export const hostOf = (url) => { try { return new URL(/\/\//.test(url) ? url : `https://${url}`).hostname.toLowerCase().replace(/^www\./, ''); } catch { return ''; } };

// Everything a student saves lives in localStorage under "bd2g.<key>".
export const store = {
  get(key, fallback) { try { const v = localStorage.getItem(`bd2g.${key}`); return v == null ? fallback : JSON.parse(v); } catch { return fallback; } },
  set(key, value) {
    try { localStorage.setItem(`bd2g.${key}`, JSON.stringify(value)); } catch { /* storage full or blocked */ }
    dispatchEvent(new CustomEvent('bd2g-store', { detail: key })); // account.js syncs it when signed in
  },
};

export function toast(msg) {
  const t = $('#toast');
  t.textContent = msg;
  t.classList.add('show');
  clearTimeout(toast.timer);
  toast.timer = setTimeout(() => t.classList.remove('show'), 2600);
}

/** Inline SVG icon by Lucide name (see icons.js). Decorative: give the control around it a text or aria-label. */
export const icon = (name, cls = '') => `<svg class="ic ${cls}" viewBox="0 0 24 24" aria-hidden="true">${ICONS[name] || ''}</svg>`;

/** Page header. `title`, `text` and `extra` are HTML, so escape data first. */
export function hero({ title, text = '', back = '', extra = '' }) {
  return `<header class="page-head">
    ${back ? `<a class="back" href="${back}">${icon('arrow-left')} Back</a>` : ''}
    <h1>${title}</h1>
    ${text ? `<p>${text}</p>` : ''}
    ${extra}
  </header>`;
}

/** Message for an empty list. `action` is HTML, usually a button or link. */
export const emptyState = (iconName, text, action = '') => `<div class="card empty span-all">${icon(iconName, 'big')}<p>${text}</p>${action}</div>`;

/** Grey placeholders shown while content loads. kind: 'card' | 'line' | 'page' */
export function skeleton(kind = 'card', count = 6) {
  const card = '<div class="card skel-card"><i class="skel w70"></i><i class="skel w40"></i><i class="skel box"></i></div>';
  if (kind === 'line') return '<i class="skel"></i>'.repeat(count);
  const cards = `<div class="grid cols-2">${card.repeat(count)}</div>`;
  return kind === 'page'
    ? `<div role="status" aria-label="Loading"><div class="page-head"><i class="skel title"></i><i class="skel w70"></i></div><div class="wrap stack"><i class="skel bar"></i>${cards}</div></div>`
    : card.repeat(count);
}

/** Fills `box` with items a page at a time, so lists with thousands of entries stay fast on phones. */
export function renderPaged(box, items, renderItem, { size = 24, empty = '' } = {}) {
  let shown = 0;
  box.innerHTML = '';
  if (!items.length) { box.innerHTML = empty; return; }
  const more = document.createElement('div');
  more.className = 'span-all show-more';
  const next = () => {
    more.remove();
    const firstNew = box.children.length;
    box.insertAdjacentHTML('beforeend', items.slice(shown, shown + size).map((x, i) => renderItem(x, shown + i)).join(''));
    const wasMore = shown > 0;
    shown = Math.min(items.length, shown + size);
    if (shown < items.length) {
      more.innerHTML = `<button type="button" class="btn secondary">Show ${Math.min(size, items.length - shown)} more</button><span class="muted small">${shown.toLocaleString('en-US')} of ${items.length.toLocaleString('en-US')}</span>`;
      more.firstChild.addEventListener('click', next);
      box.append(more);
    }
    if (wasMore) $('a, button', box.children[firstNew])?.focus({ preventScroll: true });
  };
  next();
}

/** Values after "?" in the current address, e.g. #/programs?q=physics */
export const routeParams = () => Object.fromEntries(new URLSearchParams(location.hash.split('?')[1] || ''));
