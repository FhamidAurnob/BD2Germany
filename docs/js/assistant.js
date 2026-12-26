// The "Study assistant" page. The AI runs behind /api/assistant (netlify/functions/assistant.mjs).
// Without it (no key yet, daily allowance used up, offline) the page still shows matching official facts and guides.
import { esc, hero, icon, plural, store, toast } from './ui.js';
import { daadCredit, fromDaad } from './cards.js';
import { GUIDES } from './guides.js';
import { LIMITS, MODES, findFacts, findGuideSteps, findPrograms, redact } from './assistant-core.js';

const API = '/api/assistant';
const DAILY = 15; // Fair share per device: every student uses the same free daily allowance.

const HINTS = {
  ask: { question: 'e.g. How much money do I need in the blocked account?', examples: ['What documents do I need for the student visa?', 'What is a VPD and how long does it take?', 'My visa was refused. What can I do?', 'আমি কি পড়াশোনার পাশাপাশি কাজ করতে পারব?'] },
  cv: { question: 'Which programme is it for? (optional)', doc: 'Paste the text of your CV here' },
  letter: { question: 'Is it for a university or for the visa? Which programme? (optional)', doc: 'Paste your motivation letter here' },
  rejection: { question: 'What would you like to know? (optional)', doc: 'Paste the rejection letter or email here, in German or English' },
  programs: { question: 'Your subject, CGPA, IELTS and the intake you want', examples: ['I have a BSc in Computer Science, CGPA 3.4, IELTS 7. Which master\'s fits?', 'Master\'s in textile engineering, CGPA 3.1, IELTS 6.5'] },
};

// Kept in memory only: a reload clears it, and CVs never reach the browser's storage.
const chat = { mode: 'ask', turns: [], busy: false };
let official = null;
const loadFacts = () => (official ??= fetch('data/official-facts.json').then((r) => { if (!r.ok) throw new Error(r.status); return r.json(); }).then((d) => d.facts).catch((e) => { official = null; throw e; }));

const today = () => new Date().toLocaleDateString('en-CA');
const monthsOld = (iso) => (Date.now() - new Date(iso)) / (30 * 864e5);
const niceDate = (iso) => new Date(iso).toLocaleDateString('en-GB', { day: 'numeric', month: 'short', year: 'numeric' });

export function assistantView(data) {
  const usedToday = () => { const u = store.get('assistantUse', {}); return u.day === today() ? u.n : 0; };

  const rich = (text) => {
    const line = (s) => esc(s).replace(/\*\*(.+?)\*\*/g, '<b>$1</b>').replace(/\*\*/g, '');
    let html = '', list = false;
    for (const raw of String(text).split('\n')) {
      const s = raw.trim();
      const item = s.match(/^(?:[-*•]|\d+[.)])\s+(.*)$/);
      if (item && !list) html += '<ul>';
      if (!item && list) html += '</ul>';
      list = !!item;
      if (item) html += `<li>${line(item[1])}</li>`;
      else if (s) html += `<p>${line(s.replace(/^#+\s*/, ''))}</p>`;
    }
    return html + (list ? '</ul>' : '');
  };

  const factCard = (f) => `<li class="as-fact"><p><b>${esc(f.title)}.</b> ${esc(f.text)}</p>
    <p class="as-source"><a href="${esc(f.url)}" target="_blank" rel="noopener">${esc(f.publisher)} ${icon('external-link')}</a> · read on ${niceDate(f.checked)}${monthsOld(f.checked) > 4 ? ' · <b>may be out of date, check the page</b>' : ''}</p></li>`;

  // DAAD allows its programme information here if it is named as the source, with a link to its database.
  const programRow = (id) => {
    const p = data.programs.find((x) => x.id === id);
    return p ? `<li><a href="#/program/${encodeURIComponent(p.id)}">${esc(p.name)}</a><span class="muted small"> · ${esc(p.university)}, ${esc(p.city)}${fromDaad(p) ? ' · Source: DAAD' : ''}</span></li>` : '';
  };

  const credit = (ids) => (ids.some((id) => data.programs.some((p) => p.id === id && fromDaad(p))) ? ` Programmes marked DAAD come from ${daadCredit}.` : '');

  const answer = (t) => {
    if (t.pending) return '<div class="as-answer card" role="status"><p class="muted as-wait">Checking the sources and writing an answer…</p></div>';
    const r = t.reply;
    const programs = r.programs.map(programRow).join('');
    return `<div class="as-answer card">
      ${r.notice ? `<p class="as-notice">${esc(r.notice)}</p>` : ''}
      ${r.facts.length ? `<section class="as-confirmed"><h3>Confirmed by official sources</h3><ul>${r.facts.map(factCard).join('')}</ul></section>`
        : ['cv', 'letter', 'programs'].includes(t.mode) ? '' : `<p class="as-notice">We have no official source for this in our list. Confirm it with the university, uni-assist or the embassy.</p>`}
      ${r.advice ? `<section class="as-guidance"><h3>Guidance from the AI</h3>${rich(r.advice)}
        ${r.unmatched.length ? `<p class="as-notice">Not found in our sources: ${r.unmatched.map(esc).join(', ')}. Check ${r.unmatched.length > 1 ? 'these figures' : 'this figure'} before you rely on ${r.unmatched.length > 1 ? 'them' : 'it'}.</p>` : ''}
        <p class="as-source">Written by AI (${esc(r.service)}). It can be wrong, so check before you act.</p></section>` : ''}
      ${programs ? `<section class="as-guidance"><h3>Programmes to look at</h3><ul>${programs}</ul><p class="as-source">Open a programme to see which details were checked and which are estimates.${credit(r.programs)}</p></section>` : ''}
      ${r.more?.length ? `<section class="as-guidance"><h3>${programs ? 'More matches' : 'Matches'} from programme search</h3><ul>${r.more.map(programRow).join('')}</ul><p class="as-source">Found by searching our list for your words, not chosen by AI. Check the details on the university's page.${credit(r.more)}</p></section>` : ''}
      ${r.guides.length ? `<section class="as-guidance"><h3>From our guides</h3><ul>${r.guides.map((g) => `<li><a href="#/guide/${esc(g.guideId)}">${esc(g.guide)}: ${esc(g.title)}</a></li>`).join('')}</ul></section>` : ''}
    </div>`;
  };

  const turn = (t) => `<article class="as-turn"><div class="as-me"><span class="as-kind">${esc(MODES[t.mode].label)}</span>
    ${t.question ? `<p>${esc(t.question)}</p>` : ''}${t.docWords ? `<p class="small">Your text, ${plural(t.docWords, 'word')}${t.removed ? `. Removed before sending: ${esc(t.removed)}` : ''}</p>` : t.removed ? `<p class="small">Removed before sending: ${esc(t.removed)}</p>` : ''}</div>${answer(t)}</article>`;

  return {
    html: hero({ title: 'Ask about studying in Germany', text: 'Get answers in English or Bangla, feedback on your CV and motivation letter, and help with a rejection. Confirmed requirements come from official pages. AI advice is always marked.' }) +
      `<div class="wrap as-wrap">
        <div class="as-log" id="asLog" aria-live="polite"></div>
        <form class="card as-form" id="asForm">
          <div class="chips" id="asModes" role="group" aria-label="What do you need?">${Object.entries(MODES).map(([id, m]) => `<button type="button" class="chip" data-mode="${id}">${m.label}</button>`).join('')}</div>
          <div class="field" id="asDocField"><label for="asDoc" id="asDocLabel"></label>
            <textarea class="input" id="asDoc" rows="9" maxlength="${LIMITS.doc}"></textarea>
            <p class="muted small">Delete your name and address first. We remove email addresses, phone numbers and ID numbers we recognise before anything is sent.</p></div>
          <div class="field"><label for="asQ" id="asQLabel"></label><textarea class="input" id="asQ" rows="2" maxlength="${LIMITS.question}"></textarea></div>
          <div class="chips" id="asExamples"></div>
          <div class="row as-actions"><button class="btn" id="asSend" type="submit">Ask</button>
            <button class="btn secondary" id="asClear" type="button">Clear chat</button><span class="muted small" id="asLeft"></span></div>
          <p class="muted small as-privacy" id="asPrivacy"></p>
        </form>
      </div>`,
    mount(root) {
      const $ = (id) => root.querySelector(`#${id}`);
      const log = $('asLog'), q = $('asQ'), doc = $('asDoc'), send = $('asSend');
      let service = null, checked = false;

      // A question asked before this answers waits for it.
      const status = fetch(API).then((r) => (r.ok ? r.json() : null)).catch(() => null)
        .then((s) => { service = s?.ready ? s.service : null; checked = true; renderStatus(); });

      const renderLog = () => { log.innerHTML = chat.turns.map(turn).join(''); $('asClear').hidden = !chat.turns.length; };
      const renderForm = () => {
        const { needsDoc } = MODES[chat.mode], hint = HINTS[chat.mode];
        root.querySelectorAll('[data-mode]').forEach((b) => { const on = b.dataset.mode === chat.mode; b.classList.toggle('on', on); b.setAttribute('aria-pressed', on); });
        $('asDocField').hidden = !needsDoc;
        $('asDocLabel').textContent = hint.doc || '';
        $('asQLabel').textContent = needsDoc ? 'Anything we should know?' : 'Your question';
        q.placeholder = hint.question;
        $('asExamples').innerHTML = (hint.examples || []).map((x) => `<button type="button" class="chip as-example">${esc(x)}</button>`).join('');
        send.textContent = needsDoc ? 'Get feedback' : 'Ask';
        send.disabled = chat.busy;
      };
      const renderStatus = () => {
        $('asLeft').textContent = service ? `${Math.max(0, DAILY - usedToday())} of ${DAILY} AI answers left today on this device` : '';
        $('asPrivacy').textContent = !checked ? '' : service
          ? `Your text goes to ${service}, which writes the answer. BD2Germany does not store it. This chat disappears when you reload the page.`
          : 'The AI is not available right now. You still get matching facts from official sources and our guides, and nothing you type leaves your device.';
      };

      const fallback = async (mode, query, notice) => {
        let facts = [];
        try { facts = findFacts(await loadFacts(), mode, query, 5); } catch { notice = 'The official facts could not be loaded. Check your connection and try again.'; }
        return { notice, facts, advice: '', unmatched: [], programs: [], guides: findGuideSteps(GUIDES, query, 4) };
      };

      const NOTICE = {
        off: 'The AI is not available right now, so here is what we already have on this topic.',
        limit: 'Today\'s free AI answers are used up. They come back tomorrow. Here is what we already have on this topic.',
        fair: `You have used today's ${DAILY} AI answers, so that other students get some too. Here is what we already have on this topic.`,
        busy: 'Too many questions in one minute. Wait a moment and ask again. Here is what we already have on this topic.',
        unavailable: 'The AI did not answer. Try again in a few minutes. Here is what we already have on this topic.',
      };

      async function reply(body) {
        const query = `${body.question} ${body.mode === 'rejection' ? body.doc.slice(0, 1500) : ''}`;
        await status;
        if (!service) return fallback(body.mode, query, NOTICE.off);
        if (usedToday() >= DAILY) return fallback(body.mode, query, NOTICE.fair);
        let res, out;
        try {
          res = await fetch(API, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) });
          out = await res.json().catch(() => ({}));
        } catch { return fallback(body.mode, query, NOTICE.unavailable); }
        if (!res.ok) return fallback(body.mode, query, res.status === 429 ? NOTICE.busy : NOTICE[out.error] || NOTICE.unavailable);
        store.set('assistantUse', { day: today(), n: usedToday() + 1 });
        const facts = await loadFacts().catch(() => []);
        return { ...out, notice: '', guides: [], facts: out.facts.map((id) => facts.find((f) => f.id === id)).filter(Boolean) };
      }

      async function submit() {
        if (chat.busy) return;
        const mode = chat.mode, { needsDoc } = MODES[mode];
        if (needsDoc ? !doc.value.trim() : !q.value.trim()) { toast(needsDoc ? 'Paste your text first' : 'Type a question first'); (needsDoc ? doc : q).focus(); return; }
        const cleanQ = redact(q.value.trim()), cleanDoc = redact(needsDoc ? doc.value.trim() : '');
        const counts = {};
        for (const r of [cleanQ.removed, cleanDoc.removed]) for (const [k, n] of Object.entries(r)) counts[k] = (counts[k] || 0) + n;
        const history = chat.turns.filter((t) => t.reply?.advice).slice(-LIMITS.turns)
          .map((t) => ({ question: t.question || MODES[t.mode].label, answer: t.reply.advice.slice(0, LIMITS.turnText) }));
        const t = {
          mode, question: cleanQ.text, pending: true,
          docWords: cleanDoc.text ? cleanDoc.text.split(/\s+/).length : 0,
          removed: Object.entries(counts).map(([k, n]) => `${n} ${k}${n > 1 ? (k.endsWith('s') ? 'es' : 's') : ''}`).join(', '),
        };
        chat.turns.push(t);
        chat.busy = true;
        q.value = '';
        renderLog(); renderForm();
        log.lastElementChild.scrollIntoView({ behavior: 'smooth', block: 'start' });
        // Redaction can lengthen the text a little, so trim to what the server accepts.
        t.reply = await reply({ mode, question: cleanQ.text.slice(0, LIMITS.question), doc: cleanDoc.text.slice(0, LIMITS.doc), history });
        // Reversed so that equally good matches favour the DAAD programmes: the starter list comes first in the file.
        if (mode === 'programs') t.reply.more = findPrograms([...data.programs].reverse(), cleanQ.text, 12).map((p) => p.id).filter((id) => !t.reply.programs.includes(id)).slice(0, 8);
        t.pending = false;
        chat.busy = false;
        // The student may have opened another page and come back, which builds a new form.
        document.dispatchEvent(new CustomEvent('bd2g-assistant'));
      }

      const refresh = () => { renderLog(); renderForm(); renderStatus(); };
      document.addEventListener('bd2g-assistant', refresh);
      $('asForm').addEventListener('submit', (e) => { e.preventDefault(); submit(); });
      q.addEventListener('keydown', (e) => { if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) { e.preventDefault(); submit(); } });
      $('asModes').addEventListener('click', (e) => { const b = e.target.closest('[data-mode]'); if (b) { chat.mode = b.dataset.mode; renderForm(); } });
      $('asExamples').addEventListener('click', (e) => { const b = e.target.closest('.as-example'); if (b) { q.value = b.textContent; submit(); } });
      $('asClear').addEventListener('click', () => { if (!chat.busy) { chat.turns = []; doc.value = ''; refresh(); } });
      refresh();

      return () => document.removeEventListener('bd2g-assistant', refresh);
    },
  };
}
