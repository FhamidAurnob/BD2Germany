// Site navigation. To add a page: add one line here and one route in app.js.
import { $, $$, icon, store } from './ui.js';

export const NAV = [
  { title: '', links: [
    { href: '#/', icon: 'house', label: 'Home' },
    { href: '#/dashboard', icon: 'layout-dashboard', label: 'Dashboard' },
    { href: '#/applications', icon: 'clipboard-list', label: 'My applications' },
  ] },
  { title: 'Find', links: [
    { href: '#/programs', icon: 'graduation-cap', label: 'Programmes' },
    { href: '#/finder', icon: 'compass', label: 'Programme finder' },
    { href: '#/deadlines', icon: 'calendar-clock', label: 'Deadlines' },
    { href: '#/universities', icon: 'university', label: 'Universities' },
    { href: '#/map', icon: 'map', label: 'Map' },
  ] },
  { title: 'Prepare', links: [
    { href: '#/tools', icon: 'calculator', label: 'Calculators' },
    { href: '#/costs', icon: 'wallet', label: 'Cost calculator' },
    { href: '#/guides', icon: 'book-open', label: 'Guides' },
    { href: '#/assistant', icon: 'bot', label: 'Study assistant' },
  ] },
  { title: 'German', links: [
    { href: '#/phrases', icon: 'messages-square', label: 'Phrases' },
    { href: '#/translator', icon: 'languages', label: 'Translator' },
  ] },
];
// Phone tab bar. "Menu" is added after these.
const TABS = ['#/', '#/programs', '#/map', '#/dashboard'];
// Pages that belong to another entry in the list above.
const SECTION = { program: 'programs', university: 'universities', vpd: 'tools', ects: 'tools', chances: 'tools', guide: 'guides' };

const link = (l) => `<a href="${l.href}">${icon(l.icon)}<span>${l.label}</span></a>`;

export function initNav() {
  const all = NAV.flatMap((g) => g.links);
  $('#nav').innerHTML = NAV.map((g) => `<div class="nav-group">${g.title ? `<p>${g.title}</p>` : ''}${g.links.map(link).join('')}</div>`).join('');
  $('#tabs').innerHTML = TABS.map((h) => link(all.find((l) => l.href === h))).join('')
    + `<button type="button" id="menuBtn" aria-controls="side" aria-expanded="false">${icon('menu')}<span>Menu</span></button>`;

  const setMenu = (open) => {
    document.body.classList.toggle('menu-open', open);
    $('#menuBtn').setAttribute('aria-expanded', String(open));
  };
  $('#menuBtn').addEventListener('click', () => { setMenu(!document.body.classList.contains('menu-open')); if (document.body.classList.contains('menu-open')) $('#nav a').focus(); });
  $('#scrim').addEventListener('click', () => setMenu(false));
  addEventListener('keydown', (e) => { if (e.key === 'Escape' && document.body.classList.contains('menu-open')) { setMenu(false); $('#menuBtn').focus(); } });

  $('#topSearch').addEventListener('submit', (e) => {
    e.preventDefault();
    location.hash = `#/programs?q=${encodeURIComponent(e.target.q.value.trim())}`;
    e.target.reset();
  });

  // Light or dark. Until the student chooses, the site follows the device (see the script in index.html).
  const btn = $('#themeBtn');
  const paint = () => {
    const dark = document.documentElement.dataset.theme === 'dark';
    btn.innerHTML = icon(dark ? 'sun' : 'moon');
    btn.setAttribute('aria-label', dark ? 'Switch to light mode' : 'Switch to dark mode');
    $('meta[name="theme-color"]').content = dark ? '#0a1426' : '#0a1f44';
  };
  const apply = (t) => { document.documentElement.dataset.theme = t; paint(); };
  btn.addEventListener('click', () => {
    const t = document.documentElement.dataset.theme === 'dark' ? 'light' : 'dark';
    store.set('theme', t); apply(t);
  });
  matchMedia('(prefers-color-scheme: dark)').addEventListener('change', (e) => { if (!store.get('theme', null)) apply(e.matches ? 'dark' : 'light'); });
  paint();

  return function markActive(path) {
    const first = path.split('/')[1] || '';
    const href = `#/${SECTION[first] || first}`;
    $$('#nav a, #tabs a').forEach((a) => {
      const on = a.getAttribute('href') === href;
      a.classList.toggle('active', on);
      on ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current');
    });
    document.body.classList.toggle('is-home', path === '/');
    // These pages have a bigger search box of their own.
    document.body.classList.toggle('has-search', path === '/' || path === '/programs');
    setMenu(false);
  };
}
