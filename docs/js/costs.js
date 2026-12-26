// Germany cost calculator. Every amount, fee, exchange rate and source comes from data/costs.json
// (a copy of app/src/main/assets/costs.json), so prices change without touching this file.
import { esc, hero, icon, safeUrl, skeleton, store, toast } from './ui.js';

// ---------------------------------------------------------------- calculation (same as the app's domain/CostCalculator.kt)

/** Value of a number field: "" or rubbish counts as 0, never negative. */
const positive = (v) => { const n = parseFloat(String(v ?? '').replace(',', '.')); return Number.isFinite(n) && n > 0 ? n : 0; };

/** A cost line with the student's own changes applied. `rent` is the monthly rent of the chosen city. */
export function costLine(item, change = {}, rent = 0) {
  const suggested = item.amountFrom === 'rent' ? rent : item.amount;
  const amount = change.amount == null ? suggested : positive(change.amount);
  const count = Math.floor(change.count == null ? item.count : positive(change.count));
  const on = change.on ?? item.on;
  // `first`: the first unit has its own price (uni-assist). `base`: a one-off fee on top (blocked account set-up).
  const total = count < 1 ? 0 : (item.first == null ? amount * count : item.first + amount * (count - 1)) + (item.base ?? 0);
  return { item, amount, count, on, total };
}

/** Totals in euros and taka. `yours` is money that comes back to the student (blocked account, rent deposit). */
export function costSummary(config, state = {}) {
  const rate = positive(state.rate) || config.rate.bdtPerEur;
  const rent = state.rent || config.rent.average;
  const lines = config.items.map((item) => {
    const line = costLine(item, state.items?.[item.id], rent);
    return { ...line, eur: item.currency === 'BDT' ? line.total / rate : line.total };
  });
  const sum = (list) => list.reduce((s, l) => s + l.eur, 0);
  const active = lines.filter((l) => l.on);
  const eur = sum(active);
  const yours = sum(active.filter((l) => l.item.yours));
  const groups = config.groups.map((g) => ({ ...g, eur: sum(active.filter((l) => l.item.group === g.id)) }));
  const line = (id) => lines.find((l) => l.item.id === id);
  const income = line('blocked')?.amount ?? 0;
  const insurance = line('insurance_public')?.amount ?? 0;
  const monthly = { on: Boolean(line('blocked')?.on), income, rent, insurance, left: income - rent - insurance };
  return { rate, lines, groups, eur, bdt: eur * rate, yours, spent: eur - yours, monthly };
}

export const formatEur = (v) => `€${Math.round(v).toLocaleString('en-US')}`;
/** Taka with lakh grouping: ৳18,45,000. */
export const formatBdt = (v) => `৳${Math.round(v).toLocaleString('en-IN')}`;

// ---------------------------------------------------------------- page
const KEY = 'costs';
// costs.json carries emojis for the app; the website draws its own icons.
const GROUP_ICONS = { apply: 'file-text', visa: 'id-card', funds: 'landmark', insurance: 'stethoscope', travel: 'plane', home: 'house', uni: 'graduation-cap', other: 'plus' };
const groupIcon = (g) => icon(GROUP_ICONS[g.id] || 'wallet');
const getJson = (url) => fetch(url).then((r) => { if (!r.ok) throw new Error(`${url}: ${r.status}`); return r.json(); });

export function costsView() {
  return {
    html: hero({ back: '#/tools', title: 'Germany cost calculator', text: 'Everything you need to have ready before and right after you fly, in taka and euros. Change any amount to match your own plan.' }) +
      `<div class="wrap" id="costs" aria-busy="true"><div class="grid cols-2" role="status" aria-label="Loading current fees">${skeleton('card', 4)}</div></div>`,
    mount(root) {
      const box = root.querySelector('#costs');
      let alive = true;
      Promise.all([getJson('data/costs.json'), getJson('data/map.json').catch(() => ({ cities: [] }))])
        .then(([config, map]) => { if (alive) page(box, config, map.cities.filter((c) => c.rent)); })
        .catch(() => { if (alive) box.innerHTML = '<div class="card">The fee list could not be loaded. Check your connection and reload the page.</div>'; })
        .finally(() => box.removeAttribute('aria-busy'));
      return () => { alive = false; };
    },
  };

  function page(box, config, cities) {
    const fresh = () => ({ rate: null, city: '', items: {} });
    let st = { ...fresh(), ...store.get(KEY, {}) };
    const summary = () => costSummary(config, { rate: st.rate, rent: cities.find((c) => c.name === st.city)?.rent, items: st.items });
    const $ = (s) => box.querySelector(s);

    const lineHtml = ({ item, amount, count, on }) => {
      const url = safeUrl(item.url);
      return `<div class="cost-line" data-id="${esc(item.id)}">
        <label class="cost-name"><input type="checkbox" data-f="on" ${on ? 'checked' : ''}><span>${esc(item.title)}</span></label>
        <b class="cost-total"></b>
        <div class="cost-inputs">
          ${item.first == null && !item.base ? '' : `<span class="small muted">${item.first != null ? `€${item.first} first, then` : `€${item.base} once, plus`}</span>`}
          <label><span class="cost-unit">${item.currency === 'BDT' ? '৳' : '€'}</span><input class="input" data-f="amount" inputmode="decimal" value="${amount}" aria-label="${esc(item.title)}: amount in ${item.currency === 'BDT' ? 'taka' : 'euros'}"></label>
          ${item.countLabel ? `<label><span class="cost-unit">×</span><input class="input cost-count" data-f="count" inputmode="numeric" value="${count}" aria-label="${esc(item.title)}: number of ${esc(item.countLabel)}"><span class="small muted">${esc(item.countLabel)}</span></label>` : ''}
        </div>
        <p class="small muted cost-note"><span class="tag ${item.kind === 'official' ? 'green' : 'soon'}">${item.kind === 'official' ? 'Official' : 'Estimate'}</span> ${esc(item.note)}
          ${url ? `<a href="${esc(url)}" target="_blank" rel="noopener">${esc(item.source)}</a>${item.checked ? `, checked ${esc(item.checked)}` : ''}` : ''}</p>
      </div>`;
    };

    const draw = () => {
      const s = summary();
      box.innerHTML = `<div class="costs">
        <aside class="card costs-sum">
          <p class="small muted costs-label">Money to have ready</p>
          <div class="costs-big" id="cBdt"></div>
          <div class="costs-eur" id="cEur"></div>
          <div class="costs-bar" aria-hidden="true"><i id="cBar"></i></div>
          <dl class="costs-split">
            <div><dt>You spend</dt><dd id="cSpent"></dd></div>
            <div><dt>Stays yours <span class="muted">(blocked account, rent deposit)</span></dt><dd id="cYours"></dd></div>
          </dl>
          <div id="cGroups" class="costs-groups"></div>
          <div id="cMonthly" class="costs-monthly"></div>
        </aside>
        <div class="stack">
          <div class="card">
            <div class="row">
              <div class="field grow"><label for="cRate">Exchange rate: 1 euro in taka</label><input class="input" id="cRate" inputmode="decimal" value="${s.rate}"></div>
              <div class="field grow"><label for="cCity">City (sets the rent)</label><select class="input" id="cCity">
                <option value="">Average, ${formatEur(config.rent.average)} a month</option>
                ${cities.map((c) => `<option value="${esc(c.name)}" ${c.name === st.city ? 'selected' : ''}>${esc(c.name)}, ${formatEur(c.rent)} a month</option>`).join('')}</select></div>
            </div>
            <p class="small muted costs-hint">Rate: <a href="${esc(safeUrl(config.rate.url))}" target="_blank" rel="noopener">${esc(config.rate.source)}</a>. Enter your own bank's rate for a closer result. Rent: <a href="${esc(safeUrl(config.rent.url))}" target="_blank" rel="noopener">source</a>. ${esc(config.rent.source)}</p>
          </div>
          ${config.groups.map((g) => `<div class="card"><h2 class="cost-head">${groupIcon(g)}${esc(g.title)}</h2>${s.lines.filter((l) => l.item.group === g.id).map(lineHtml).join('')}</div>`).join('')}
          <div class="notice">${icon('triangle-alert')}<div>${esc(config.note)} Amounts last updated ${esc(config.updated)}.</div></div>
          <button class="btn secondary" type="button" id="cReset">Reset to suggested amounts</button>
        </div>
      </div>
      <div class="costs-dock" aria-hidden="true"><span>Money to have ready</span><b id="cDock"></b></div>`;
      update();
    };

    /** Refreshes the numbers only, so the field being typed in keeps its focus. */
    const update = () => {
      const s = summary();
      $('#cBdt').textContent = $('#cDock').textContent = formatBdt(s.bdt);
      $('#cEur').textContent = formatEur(s.eur);
      $('#cBar').style.width = `${s.eur ? (s.spent / s.eur) * 100 : 0}%`;
      for (const [id, v] of [['#cSpent', s.spent], ['#cYours', s.yours]]) $(id).textContent = `${formatBdt(v * s.rate)} · ${formatEur(v)}`;
      $('#cGroups').innerHTML = s.groups.filter((g) => g.eur > 0).map((g) => `<div><span>${groupIcon(g)} ${esc(g.title)}</span><b>${formatBdt(g.eur * s.rate)}</b></div>`).join('');
      const m = s.monthly;
      $('#cMonthly').innerHTML = m.on ? `<b>Each month in Germany</b><p class="small">The blocked account pays you ${formatEur(m.income)}. After rent (${formatEur(m.rent)}) and student insurance (${formatEur(m.insurance)}), ${m.left >= 0
        ? `<b>${formatEur(m.left)}</b> is left for food, phone and transport.`
        : `you are <b>${formatEur(-m.left)} short</b> before food. Look for a cheaper room or city.`}</p>` : '';
      for (const l of s.lines) {
        const row = $(`[data-id="${CSS.escape(l.item.id)}"]`);
        row.classList.toggle('off', !l.on);
        row.querySelector('.cost-total').textContent = l.on ? formatBdt(l.eur * s.rate) : 'not included';
        const input = row.querySelector('[data-f="amount"]');
        if (l.item.amountFrom === 'rent' && st.items[l.item.id]?.amount == null) input.value = l.amount;
      }
    };
    const save = () => { store.set(KEY, st); update(); };

    box.addEventListener('input', (e) => {
      const el = e.target, id = el.closest('[data-id]')?.dataset.id;
      if (el.id === 'cRate') st.rate = el.value;
      else if (el.id === 'cCity') st.city = el.value;
      else if (id) st.items[id] = { ...st.items[id], [el.dataset.f]: el.type === 'checkbox' ? el.checked : el.value };
      else return;
      save();
    });
    box.addEventListener('click', (e) => {
      if (e.target.id !== 'cReset') return;
      st = fresh();
      store.set(KEY, st);
      draw();
      toast('Back to the suggested amounts');
    });
    draw();
  }
}
