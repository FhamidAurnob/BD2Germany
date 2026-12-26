// The route from Dhaka to Germany: six stops, with the ones a student has finished filled in.
import { icon, store } from './ui.js';

export function journey(guides) {
  const docs = guides.find((g) => g.id === 'documents')?.checklist || [];
  const ticked = new Set(store.get('checklist', []));
  const apps = store.get('apps', []);
  return [
    { title: 'Know your grade', text: 'Turn your CGPA into the German scale', href: '#/vpd', done: store.get('germanGrade', null) != null },
    { title: 'Shortlist', text: 'Save programmes that fit you', href: '#/programs', done: store.get('saved', []).length > 0 || apps.length > 0 },
    { title: 'Collect documents', text: 'Certificates, translations, language test', href: '#/guide/documents', done: docs.length > 0 && docs.every((c) => ticked.has(c.id)) },
    { title: 'Apply', text: 'uni-assist or direct to the university', href: '#/applications', done: apps.some((a) => ['Applied', 'Admitted', 'Rejected'].includes(a.status)) },
    { title: 'Get your visa', text: 'Blocked account, insurance, embassy', href: '#/guide/visa', done: false },
    { title: 'Arrive', text: 'Registration, bank, first week', href: '#/guide/arrival', done: false },
  ];
}

export function journeyLine(guides) {
  const stops = journey(guides);
  const next = stops.findIndex((s) => !s.done);
  return `<ol class="line">${stops.map((s, i) => `<li class="${s.done ? 'done' : i === next ? 'next' : ''}">
    <a href="${s.href}"><span class="stop">${s.done ? icon('check') : ''}</span><b>${s.title}${s.done ? '<span class="sr"> (done)</span>' : ''}</b><small>${s.text}</small></a></li>`).join('')}</ol>`;
}
