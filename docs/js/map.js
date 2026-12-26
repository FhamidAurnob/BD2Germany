// Interactive Germany map: cities with their universities, student places,
// your GPS position, nearest universities and city cost cards.
// Map tiles © OpenStreetMap contributors, drawn with Leaflet (both free, no key).

import { icon, plural, skeleton, emptyState } from './ui.js';
import { daadCredit, fromDaad, hasDetails } from './cards.js';
import { factsFor } from './facts.js';

const GERMANY = [[47.2, 5.8], [55.1, 15.1]];
const CATEGORIES = {
  city: { label: 'Cities and universities', icon: 'graduation-cap' },
  office: { label: 'Embassies and offices', icon: 'landmark' },
  airport: { label: 'Airports', icon: 'plane' },
  station: { label: 'Main stations', icon: 'train-front' },
};
// Things students look for after arrival; each opens a Google Maps search around the city.
const SERVICES = [
  { q: 'Ausländerbehörde', label: 'Ausländerbehörde', hint: 'residence permit' },
  { q: 'Bürgeramt', label: 'Bürgeramt', hint: 'address registration (Anmeldung)' },
  { q: 'Studierendenwerk', label: 'Studierendenwerk', hint: 'dorms, Mensa, advice' },
  { q: 'Halal food', label: 'Halal food', hint: '' },
  { q: 'Asia Shop', label: 'Asian grocery', hint: 'rice, spices, dal' },
  { q: 'Moschee', label: 'Mosque', hint: '' },
];
const OTHER_COSTS = 550; // food, health insurance, phone, semester fee share etc. per month (rough)

const km = (a, b) => {
  const R = 6371, rad = Math.PI / 180;
  const dLat = (b.lat - a.lat) * rad, dLon = (b.lon - a.lon) * rad;
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.asin(Math.sqrt(h));
};
const fmtKm = (d) => (d < 10 ? `${d.toFixed(1)} km` : `${Math.round(d).toLocaleString('en-US')} km`);
const gmapsSearch = (q, near) => `https://www.google.com/maps/search/${encodeURIComponent(q)}/@${near.lat},${near.lon},13z`;
// Public transport route from the student's position (or wherever Google Maps thinks they are).
const transitDir = (dest, me) => `https://www.google.com/maps/dir/?api=1${me ? `&origin=${me.lat},${me.lon}` : ''}&destination=${encodeURIComponent(dest)}&travelmode=transit`;
const DB_URL = 'https://int.bahn.de/en';
const TILES = {
  osm: { url: 'https://tile.openstreetmap.org/{z}/{x}/{y}.png', maxZoom: 19,
    attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors' },
  // ÖPNVKarte: OpenStreetMap style that highlights bus, tram, U-Bahn, S-Bahn and train lines and stops.
  transit: { url: 'https://tile.memomaps.de/tilegen/{z}/{x}/{y}.png', maxZoom: 18,
    attribution: 'Public transport map: <a href="https://www.öpnvkarte.de" target="_blank" rel="noopener">ÖPNVKarte</a> by memomaps.de (CC BY-SA) · data &copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors' },
};
const osmLink = (p) => `https://www.openstreetmap.org/?mlat=${p.lat}&mlon=${p.lon}#map=16/${p.lat}/${p.lon}`;

let leafletReady = null;
function loadLeaflet() {
  leafletReady ??= new Promise((resolve, reject) => {
    const css = document.createElement('link');
    css.rel = 'stylesheet'; css.href = 'vendor/leaflet/leaflet.css';
    document.head.append(css);
    const s = document.createElement('script');
    s.src = 'vendor/leaflet/leaflet.js';
    s.onload = () => resolve(window.L);
    s.onerror = () => { leafletReady = null; reject(new Error('Leaflet failed to load')); };
    document.head.append(s);
  });
  return leafletReady;
}

let mapData = null;
// Programme entries write some city names in German or with a suffix; the map uses the names on the left of map.json.
const CITY_ALIAS = { München: 'Munich', Köln: 'Cologne', Hannover: 'Hanover', Nürnberg: 'Nuremberg' };
function cityFinder(names) {
  const known = new Map();
  return (raw) => {
    if (!known.has(raw)) {
      const full = CITY_ALIAS[raw] || raw || '';
      const short = full.split(/ \/| b\. | \(/)[0];
      const longer = names.filter((n) => short && n.startsWith(`${short} `));
      known.set(raw, [full, short].find((n) => names.includes(n)) || (longer.length === 1 ? longer[0] : null));
    }
    return known.get(raw);
  };
}
async function loadMapData(universities, programs) {
  if (mapData) return mapData;
  const m = await fetch('data/map.json').then((r) => r.json());
  const byName = new Map(m.cities.map((c) => [c.name, { ...c, unis: [], programs: [] }]));
  for (const u of universities) {
    const c = byName.get(m.universityCity[u.id]);
    if (c) { c.unis.push(u); u.mapCity = c.name; }
  }
  const cityOf = cityFinder([...byName.keys()]);
  for (const p of programs) byName.get(cityOf(p.city))?.programs.push(p);
  const cities = [...byName.values()].filter((c) => c.unis.length || c.programs.length || c.rent);
  cities.forEach((c) => c.unis.sort((a, b) => a.name.localeCompare(b.name)));
  mapData = { ...m, cities, cityByName: new Map(cities.map((c) => [c.name, c])) };
  return mapData;
}

const NO_FILTER = { state: '', type: '', degree: '', field: '', intake: '', size: '' };
const SIZES = {
  small: { label: 'Under 100,000 people', test: (n) => n < 100000 },
  medium: { label: '100,000 to 500,000', test: (n) => n >= 100000 && n <= 500000 },
  large: { label: 'Over 500,000', test: (n) => n > 500000 },
};

export function mapView({ data, esc, hero, store, toast, safeUrl }, target = '') {
  const S = { layers: store.get('map.layers', { city: true, office: true, airport: true, station: false }), transit: store.get('map.transit', false), budget: store.get('map.budget', 0), me: null, f: { ...NO_FILTER, ...store.get('map.filters', {}) } };
  const [kind, ...rest] = target.split('/');
  const targetId = rest.join('/');

  const filterSelect = (key, label, options) => `<label class="field"><span>${label}</span><select class="input" name="${key}"><option value="">Any</option>${options.map(([v, t]) => `<option value="${esc(v)}" ${S.f[key] === v ? 'selected' : ''}>${esc(t)}</option>`).join('')}</select></label>`;

  const html = hero({
    title: 'Explore Germany',
    text: 'Find a city by subject, university type, size and rent. Tap a pin for its universities, costs and transport.',
  }) + `<div class="wrap stack">
    <form class="card map-filters" id="mapFilters" aria-label="Map filters">
      ${filterSelect('degree', 'Degree', [['Bachelor', 'Bachelor'], ['Master', 'Master']])}
      ${filterSelect('field', 'Subject', data.fields.map((x) => [x, x]))}
      ${filterSelect('intake', 'Intake', [['Winter', 'Winter'], ['Summer', 'Summer']])}
      ${filterSelect('type', 'University type', data.uniTypes.map((x) => [x, x]))}
      ${filterSelect('state', 'State', data.states.map((x) => [x, x]))}
      ${filterSelect('size', 'City size', Object.entries(SIZES).map(([k, v]) => [k, v.label]))}
      <div class="map-filter-foot"><span id="mapCount" role="status"></span><button type="reset" class="btn ghost small">Clear filters</button></div>
    </form>
    <div class="map-shell card">
      <div class="map-box"><div id="map" role="application" aria-label="Map of Germany"></div>
        <button class="map-gps btn" id="gps" type="button" title="Show my location">${icon('locate-fixed')} <span>My location</span></button>
      </div>
      <aside class="map-panel" id="panel" aria-live="polite"></aside>
    </div>
    <h2 class="reveal" style="margin-top:8px">Student cities at a glance</h2>
    <div class="card row budget">
      <label for="budget" class="grow"><b>My rent budget</b> <span class="muted small">for a room in a shared flat (WG)</span></label>
      <input id="budget" type="range" min="0" max="800" step="25" value="${S.budget}" class="grow">
      <b id="budgetOut" class="budget-out"></b>
    </div>
    <div class="grid cols-3" id="cityCards"></div>
    <p class="muted small" id="mapNote"></p>
  </div>`;

  function mount(root) {
    let map = null, L = null, md = null, alive = true;
    const groups = {}, cityMarkers = new Map(), placeMarkers = new Map();
    let meMarker = null, meCircle = null, watchId = null;
    const panel = root.querySelector('#panel');

    const budgetOk = (c) => !S.budget || !c.rent || c.rent <= S.budget;
    // What each city has left after the filters. Pins count programmes once a programme filter is on.
    const byProgram = () => Boolean(S.f.degree || S.f.field || S.f.intake);
    const progOk = (p) => (!S.f.degree || p.degree === S.f.degree) && (!S.f.field || p.field === S.f.field) && (!S.f.intake || factsFor(p).intakes.includes(S.f.intake));
    const uniOk = (u) => !S.f.type || u.type === S.f.type;
    function match(c) {
      const unis = c.unis.filter(uniOk);
      const programs = c.programs.filter(progOk);
      const ok = (!S.f.state || c.state === S.f.state) && (!S.f.size || (c.population && SIZES[S.f.size].test(c.population)))
        && (!S.f.type || unis.length) && (!byProgram() || programs.length);
      return { ok, unis, programs };
    }
    const distTo = (p) => (S.me ? fmtKm(km(S.me, p)) : '');

    // ---------- panel views
    function showHome() {
      const q = panel.querySelector('#mq')?.value || '';
      panel.innerHTML = `
        <div class="search">${icon('search')}<input class="input" id="mq" type="search" placeholder="Search a city, university or place" aria-label="Search the map" autocomplete="off" value="${esc(q)}"></div>
        <div id="mres"></div>
        <div class="chips" style="margin:12px 0">${Object.entries(CATEGORIES).map(([k, v]) => `<button type="button" class="chip ${S.layers[k] ? 'on' : ''}" data-layer="${k}">${icon(v.icon)} ${v.label}</button>`).join('')}
          ${transitChip()}</div>
        <div id="nearest">${nearestHtml()}</div>`;
      const input = panel.querySelector('#mq');
      input.addEventListener('input', () => renderSearch(input.value));
      if (q) renderSearch(q);
    }

    function renderSearch(q) {
      const box = panel.querySelector('#mres');
      const t = q.trim().toLowerCase();
      if (t.length < 2) { box.innerHTML = ''; return; }
      const hits = [
        ...md.cities.filter((c) => c.name.toLowerCase().includes(t)).slice(0, 5).map((c) => ({ go: `city/${c.name}`, icon: 'building-2', title: c.name, sub: `${c.unis.length} universit${c.unis.length === 1 ? 'y' : 'ies'} · ${c.state}` })),
        ...data.universities.filter((u) => u.mapCity && `${u.name} ${u.city || ''}`.toLowerCase().includes(t)).slice(0, 8).map((u) => ({ go: `uni/${u.id}`, icon: 'graduation-cap', title: u.name, sub: u.mapCity })),
        ...md.places.filter((p) => `${p.name} ${p.city}`.toLowerCase().includes(t)).slice(0, 5).map((p) => ({ go: `place/${p.id}`, icon: CATEGORIES[p.category].icon, title: p.name, sub: p.city })),
      ];
      box.innerHTML = hits.length ? `<div class="map-list">${hits.map((h) => `<button type="button" class="map-item" data-go="${esc(h.go)}">${icon(h.icon)}<span class="grow"><b>${esc(h.title)}</b><small>${esc(h.sub)}</small></span></button>`).join('')}</div>`
        : '<p class="muted small">Nothing found.</p>';
    }

    function nearestHtml() {
      if (!S.me) {
        return `<div class="notice info">${icon('map-pin')}<div><b>Find universities near you.</b> Tap <i>My location</i> on the map and allow location access. Your position stays in your browser.</div></div>`;
      }
      const list = data.universities.filter((u) => u.mapCity)
        .map((u) => ({ u, d: km(S.me, md.cityByName.get(u.mapCity)) }))
        .sort((a, b) => a.d - b.d).slice(0, 8);
      const offices = md.places.filter((p) => p.category === 'airport').map((p) => ({ p, d: km(S.me, p) })).sort((a, b) => a.d - b.d)[0];
      return `<h3 style="margin-top:4px">Nearest universities</h3>
        <div class="map-list">${list.map(({ u, d }) => `<button type="button" class="map-item" data-go="uni/${esc(u.id)}">${icon('graduation-cap')}<span class="grow"><b>${esc(u.name)}</b><small>${esc(u.mapCity)}</small></span><span class="tag">${fmtKm(d)}</span></button>`).join('')}</div>
        ${offices ? `<p class="small muted" style="margin:10px 0 4px">Nearest airport: <a href="#" data-go="place/${esc(offices.p.id)}">${esc(offices.p.name)}</a> · ${fmtKm(offices.d)}</p>` : ''}
        <p class="small" style="margin:4px 0 0"><b>Near me:</b> ${SERVICES.slice(0, 3).map((s) => `<a href="${gmapsSearch(s.q, S.me)}" target="_blank" rel="noopener">${s.label}</a>`).join(' · ')}</p>`;
    }

    function transitChip() {
      return `<button type="button" class="chip transit ${S.transit ? 'on' : ''}" data-transit title="Show bus, tram, U-Bahn, S-Bahn and train lines">${icon('bus')} Public transport lines</button>`;
    }
    const howToGet = (dest) => `<a class="btn small" href="${transitDir(dest, S.me)}" target="_blank" rel="noopener">${icon('bus')} How to get there</a>`;

    function back() { return `<button type="button" class="btn ghost small map-back" data-go="home">${icon('arrow-left')} All places</button>`; }

    function showCity(c) {
      const total = c.rent ? c.rent + OTHER_COSTS : 0;
      const m = match(c);
      const nearest = (cat) => md.places.filter((p) => p.category === cat && p.lat > 45).map((p) => ({ p, d: km(c, p) })).sort((a, b) => a.d - b.d)[0];
      const airport = nearest('airport'), station = nearest('station');
      const subjects = new Map();
      m.programs.forEach((p) => subjects.set(p.field, (subjects.get(p.field) || 0) + 1));
      const top = [...subjects].sort((a, b) => b[1] - a[1]).slice(0, 5);
      const examples = [...m.programs].sort((a, b) => hasDetails(b) - hasDetails(a)).slice(0, 4);
      const near = (x) => `<button type="button" class="link" data-go="place/${esc(x.p.id)}">${esc(x.p.name)}</button>${x.d >= 1 ? `, ${fmtKm(x.d)}` : ''}`;
      panel.innerHTML = `${back()}
        <div class="kicker">${esc(c.state)}</div>
        <h2 style="margin:0 0 6px">${esc(c.name)}</h2>
        <dl class="facts wide">
          ${c.population ? `<div><dt>People</dt><dd>${c.population.toLocaleString('en-US')}</dd></div>` : ''}
          <div><dt>Universities</dt><dd>${c.unis.length}</dd></div>
          <div><dt>Programmes</dt><dd>${c.programs.length}</dd></div>
          ${S.me ? `<div><dt>From you</dt><dd>${distTo(c)}</dd></div>` : ''}
        </dl>
        ${c.about ? `<p style="margin:0 0 10px">${esc(c.about)}</p>` : ''}
        ${c.rent ? `<div class="cost"><div><small>Room in shared flat</small><b>~€${c.rent}</b></div><div><small>Monthly budget</small><b>~€${total}</b></div></div>
          <p class="muted small" style="margin:6px 0 12px">Rough estimate: rent plus about €${OTHER_COSTS} for food, insurance, phone and transport.</p>` : ''}
        <h3>${m.unis.length ? `Universities here (${m.unis.length})` : 'Universities'}</h3>
        ${m.unis.length ? `<div class="map-list">${m.unis.map((u) => `<button type="button" class="map-item" data-go="uni/${esc(u.id)}">${icon('graduation-cap')}<span class="grow"><b>${esc(u.name)}</b><small>${esc(u.type)}${u.programs.length ? `, ${plural(u.programs.length, 'programme')} listed` : ''}</small></span></button>`).join('')}</div>` : '<p class="muted small">No university on our list matches here.</p>'}
        ${examples.length ? `<h3 style="margin-top:14px">Programmes${byProgram() ? ' matching your filters' : ''} (${m.programs.length})</h3>
          ${top.length > 1 ? `<p class="small muted" style="margin:0 0 8px">Most common: ${top.map(([f, n]) => `${esc(f)} (${n})`).join(', ')}</p>` : ''}
          <div class="map-list">${examples.map((p) => `<a class="map-item" href="#/program/${encodeURIComponent(p.id)}">${icon('book-open')}<span class="grow"><b>${esc(p.name)}</b><small>${esc(p.university)}</small></span></a>`).join('')}</div>
          ${m.programs.length > examples.length ? `<p class="small" style="margin:8px 0 0"><a href="#/programs?q=${encodeURIComponent(m.programs[0].city)}">See all programmes in ${esc(c.name)}</a></p>` : ''}` : ''}
        ${m.programs.some(fromDaad) ? `<p class="source" style="margin-top:8px">Programme source: ${daadCredit}</p>` : ''}
        <h3 style="margin-top:14px">Getting around</h3>
        <p class="small" style="margin:0 0 8px">${airport ? `Nearest airport on the map: ${near(airport)}. ` : ''}${station ? `Nearest big station: ${near(station)}.` : ''}</p>
        <div class="chips">${transitChip()}<a class="chip" href="#/guide/transport">${icon('ticket')} Deutschlandticket and semester ticket</a></div>
        <h3 style="margin-top:14px">Find in ${esc(c.name)}</h3>
        <div class="chips">${SERVICES.map((s) => `<a class="chip" href="${gmapsSearch(`${s.q} ${c.name}`, c)}" target="_blank" rel="noopener" title="${esc(s.hint)}">${esc(s.label)} ${icon('external-link')}</a>`).join('')}</div>`;
    }

    function showUni(u) {
      const c = md.cityByName.get(u.mapCity);
      const site = safeUrl(u.website);
      panel.innerHTML = `${back()}
        <div class="kicker">${esc(u.type)}</div>
        <h2 style="margin:0 0 6px">${esc(u.name)}</h2>
        <p class="muted small" style="margin:0 0 12px">${icon('map-pin')} ${esc([u.mapCity, u.state].filter(Boolean).join(', '))}${S.me ? ` · ${distTo(c)} from you` : ''}</p>
        <div class="row" style="gap:8px">
          ${howToGet(`${u.name}, ${u.mapCity}, Germany`)}
          <a class="btn small secondary" href="#/university/${encodeURIComponent(u.id)}">Details and programmes</a>
          ${site ? `<a class="btn small secondary" href="${esc(site)}" target="_blank" rel="noopener">Website ${icon('external-link')}</a>` : ''}
        </div>
        <p class="muted small" style="margin-top:10px">The pin shows the city centre. How to get there finds the exact campus and the bus, tram or train route from where you are.</p>
        <button type="button" class="map-item" data-go="city/${esc(c.name)}" style="margin-top:8px">${icon('building-2')}<span class="grow"><b>About ${esc(c.name)}</b><small>${c.rent ? `Rent ~€${c.rent} · ` : ''}${c.unis.length} universit${c.unis.length === 1 ? 'y' : 'ies'}</small></span>${icon('chevron-right')}</button>`;
    }

    function showPlace(p) {
      const cat = CATEGORIES[p.category];
      const site = safeUrl(p.website);
      panel.innerHTML = `${back()}
        <div class="kicker">${icon(cat.icon)} ${esc(cat.label)}</div>
        <h2 style="margin:0 0 6px">${esc(p.name)}</h2>
        <p class="muted small" style="margin:0 0 10px">${esc(p.address || p.city)}${S.me ? ` · ${distTo(p)} from you` : ''}</p>
        ${p.details ? `<p style="margin:0 0 12px">${esc(p.details)}</p>` : ''}
        <div class="row" style="gap:8px">
          ${howToGet(p.address || `${p.name}, ${p.city}`)}
          ${p.category === 'station' || p.category === 'airport' ? `<a class="btn small secondary" href="${DB_URL}" target="_blank" rel="noopener">${icon('train-front')} Train times (DB)</a>` : ''}
          <a class="btn small secondary" href="${osmLink(p)}" target="_blank" rel="noopener">OpenStreetMap ${icon('external-link')}</a>
          ${site ? `<a class="btn small secondary" href="${esc(site)}" target="_blank" rel="noopener">Website ${icon('external-link')}</a>` : ''}
        </div>
        ${md.cityByName.get(p.city) ? `<button type="button" class="map-item" data-go="city/${esc(p.city)}" style="margin-top:12px">${icon('building-2')}<span class="grow"><b>About ${esc(p.city)}</b><small>Universities, rent and services</small></span>${icon('chevron-right')}</button>` : ''}`;
    }

    function go(dest, fly = true) {
      const [k, ...r] = dest.split('/');
      const id = r.join('/');
      if (k === 'city') {
        const c = md.cityByName.get(id); if (!c) return showHome();
        showCity(c); if (fly) map.flyTo([c.lat, c.lon], Math.max(map.getZoom(), 10), { duration: 0.8 });
      } else if (k === 'uni') {
        const u = data.universities.find((x) => x.id === id); if (!u?.mapCity) return showHome();
        const c = md.cityByName.get(u.mapCity);
        showUni(u); if (fly) map.flyTo([c.lat, c.lon], Math.max(map.getZoom(), 11), { duration: 0.8 });
      } else if (k === 'place') {
        const p = md.places.find((x) => x.id === id); if (!p) return showHome();
        if (!S.layers[p.category]) { S.layers[p.category] = true; syncLayers(); }
        showPlace(p); if (fly) map.flyTo([p.lat, p.lon], Math.max(map.getZoom(), p.lat < 40 ? 13 : 12), { duration: 0.8 });
      } else {
        showHome();
      }
      panel.scrollTop = 0;
      history.replaceState(null, '', k === 'home' ? '#/map' : `#/map/${dest.split('/').map(encodeURIComponent).join('/')}`);
    }

    panel.addEventListener('click', (e) => {
      const g = e.target.closest('[data-go]');
      if (g) { e.preventDefault(); go(g.dataset.go); if (innerWidth < 900) root.querySelector('.map-box').scrollIntoView({ behavior: 'smooth', block: 'start' }); return; }
      if (e.target.closest('[data-transit]')) { S.transit = !S.transit; store.set('map.transit', S.transit); setBase(true); return; }
      const l = e.target.closest('[data-layer]');
      if (l) { S.layers[l.dataset.layer] = !S.layers[l.dataset.layer]; l.classList.toggle('on', S.layers[l.dataset.layer]); store.set('map.layers', S.layers); syncLayers(); }
    });

    // ---------- markers
    const pinCount = (c) => { const m = match(c); return byProgram() || !m.unis.length ? m.programs.length : m.unis.length; };
    const cityIcon = (c) => L.divIcon({
      className: '', iconSize: null,
      html: `<div class="city-pin ${budgetOk(c) ? '' : 'over'} ${pinCount(c) >= (byProgram() ? 20 : 5) ? 'big' : ''}"><span>${pinCount(c)}</span><em>${esc(c.name)}</em></div>`,
    });
    const placeIcon = (p) => L.divIcon({ className: '', iconSize: [34, 34], iconAnchor: [17, 17], html: `<div class="place-pin ${p.category}">${icon(CATEGORIES[p.category].icon)}</div>` });

    function buildMarkers() {
      for (const k of Object.keys(CATEGORIES)) groups[k] = L.layerGroup();
      for (const c of md.cities) {
        if (!c.unis.length && !c.programs.length) continue;
        const m = L.marker([c.lat, c.lon], { icon: cityIcon(c), title: c.name, riseOnHover: true, zIndexOffset: c.unis.length * 10 })
          .on('click', () => go(`city/${c.name}`, false));
        cityMarkers.set(c.name, m);
      }
      for (const p of md.places) {
        const m = L.marker([p.lat, p.lon], { icon: placeIcon(p), title: p.name, zIndexOffset: 1000 }).on('click', () => go(`place/${p.id}`, false));
        placeMarkers.set(p.id, m); m.addTo(groups[p.category]);
      }
      applyFilters();
      syncLayers();
    }
    function applyFilters() {
      let cities = 0, unis = 0, programs = 0;
      for (const c of md.cities) {
        const m = match(c), marker = cityMarkers.get(c.name);
        if (!marker) continue;
        if (!m.ok) { groups.city.removeLayer(marker); continue; }
        marker.setIcon(cityIcon(c)); groups.city.addLayer(marker);
        cities++; unis += m.unis.length; programs += m.programs.length;
      }
      root.querySelector('#mapCount').textContent = cities
        ? `${plural(cities, 'city', 'cities')}, ${plural(unis, 'university', 'universities')}, ${plural(programs, 'programme')}`
        : 'No city matches. Clear a filter to see more.';
      renderCards();
    }
    const filters = root.querySelector('#mapFilters');
    const readFilters = () => { S.f = { ...NO_FILTER, ...Object.fromEntries(new FormData(filters)) }; store.set('map.filters', S.f); if (md) { applyFilters(); panel.querySelector('#mq') || go('home'); } };
    filters.addEventListener('change', readFilters);
    filters.addEventListener('submit', (e) => e.preventDefault());
    // Selects drawn with a saved choice would reset to it, so clear them by hand.
    filters.addEventListener('reset', (e) => { e.preventDefault(); filters.querySelectorAll('select').forEach((x) => { x.value = ''; }); readFilters(); });
    let base = null;
    function setBase(toggled = false) {
      const t = S.transit ? TILES.transit : TILES.osm;
      base?.remove();
      base = L.tileLayer(t.url, { maxZoom: t.maxZoom, attribution: `${t.attribution} · cities: <a href="https://www.geonames.org" target="_blank" rel="noopener">GeoNames</a>` }).addTo(map);
      panel.querySelectorAll('[data-transit]').forEach((b) => b.classList.toggle('on', S.transit));
      if (toggled && S.transit && map.getZoom() < 11) toast('Zoom in on a city to see its bus, tram and U-Bahn lines');
    }
    function syncLayers() {
      for (const [k, g] of Object.entries(groups)) S.layers[k] ? g.addTo(map) : g.remove();
      panel.querySelectorAll('[data-layer]').forEach((b) => b.classList.toggle('on', !!S.layers[b.dataset.layer]));
    }
    const zoomClass = () => {
      map.getContainer().classList.toggle('show-labels', map.getZoom() >= 8);
      map.getContainer().classList.toggle('zoom-low', map.getZoom() < 7);
    };

    // ---------- GPS
    function locate() {
      if (!('geolocation' in navigator)) { toast('Location is not available in this browser'); return; }
      const btn = root.querySelector('#gps');
      btn.classList.add('busy');
      let first = true;
      watchId = navigator.geolocation.watchPosition((pos) => {
        if (!alive) return;
        btn.classList.remove('busy'); btn.classList.add('on');
        S.me = { lat: pos.coords.latitude, lon: pos.coords.longitude };
        const ll = [S.me.lat, S.me.lon];
        if (!meMarker) {
          meCircle = L.circle(ll, { radius: pos.coords.accuracy, color: '#2563eb', weight: 1, fillOpacity: 0.08, interactive: false }).addTo(map);
          meMarker = L.marker(ll, { icon: L.divIcon({ className: '', iconSize: [22, 22], iconAnchor: [11, 11], html: '<div class="me-pin"></div>' }), zIndexOffset: 2000, title: 'You are here' }).addTo(map);
        } else { meMarker.setLatLng(ll); meCircle.setLatLng(ll).setRadius(pos.coords.accuracy); }
        if (first) {
          first = false;
          const inDE = S.me.lat > 47 && S.me.lat < 55.5 && S.me.lon > 5.5 && S.me.lon < 15.5;
          inDE ? map.flyTo(ll, 11, { duration: 1 }) : toast('You are outside Germany, so distances are from where you are now.');
          const near = panel.querySelector('#nearest');
          if (near) near.innerHTML = nearestHtml();
          renderCards();
        }
      }, (err) => {
        btn.classList.remove('busy');
        toast(err.code === 1 ? 'Location permission was denied. Allow it in your browser settings to use this.' : 'Could not get your location. Try again outdoors or with Wi-Fi on.');
        navigator.geolocation.clearWatch(watchId); watchId = null;
      }, { enableHighAccuracy: true, maximumAge: 30000, timeout: 20000 });
    }
    root.querySelector('#gps').addEventListener('click', () => {
      if (S.me && meMarker) { map.flyTo(meMarker.getLatLng(), Math.max(map.getZoom(), 12)); return; }
      if (watchId == null) locate();
    });

    // ---------- city cards with budget filter
    const budgetInput = root.querySelector('#budget');
    function renderCards() {
      root.querySelector('#budgetOut').textContent = S.budget ? `≤ €${S.budget}` : 'Any';
      const list = md.cities.filter((c) => c.rent && match(c).ok).sort((a, b) => (S.me ? km(S.me, a) - km(S.me, b) : a.rent - b.rent));
      root.querySelector('#cityCards').innerHTML = list.map((c) => `
        <button type="button" class="card lift city-card ${budgetOk(c) ? '' : 'over'}" data-city="${esc(c.name)}">
          <div class="row" style="justify-content:space-between"><h3 style="margin:0">${esc(c.name)}</h3><span class="tag ${budgetOk(c) ? 'green' : 'red'}">~€${c.rent}</span></div>
          <p class="muted small" style="margin:6px 0 8px">${esc(c.about)}</p>
          <div class="small"><b>${c.unis.length}</b> universit${c.unis.length === 1 ? 'y' : 'ies'} · ${esc(c.state)}${S.me ? ` · ${distTo(c)}` : ''}</div>
        </button>`).join('') || emptyState('building-2', 'No city with rent data matches your filters.');
    }
    budgetInput.addEventListener('input', () => {
      S.budget = +budgetInput.value; store.set('map.budget', S.budget);
      renderCards();
      for (const c of md.cities) cityMarkers.get(c.name)?.setIcon(cityIcon(c));
    });
    root.querySelector('#cityCards').addEventListener('click', (e) => {
      const b = e.target.closest('[data-city]'); if (!b) return;
      go(`city/${b.dataset.city}`);
      root.querySelector('.map-shell').scrollIntoView({ behavior: 'smooth', block: 'start' });
    });

    // ---------- start
    panel.innerHTML = `<div role="status" aria-label="Loading map">${skeleton('line', 7)}</div>`;
    Promise.all([loadLeaflet(), loadMapData(data.universities, data.programs)]).then(([leaflet, m]) => {
      if (!alive) return;
      L = leaflet; md = m;
      map = L.map(root.querySelector('#map'), { zoomControl: true, minZoom: 3, maxZoom: 18, worldCopyJump: true }).fitBounds(GERMANY);
      setBase();
      map.on('zoomend', zoomClass); zoomClass();
      buildMarkers();
      root.querySelector('#mapNote').textContent = md.note;
      kind && targetId ? go(`${kind}/${targetId}`) : showHome();
    }).catch(() => {
      panel.innerHTML = `<div class="notice">${icon('triangle-alert')}<div>The map did not load. Check your connection, then reload the page.</div></div>`;
    });

    return () => {
      alive = false;
      if (watchId != null) navigator.geolocation.clearWatch(watchId);
      map?.remove();
    };
  }

  return { html, mount };
}
