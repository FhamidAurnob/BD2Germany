// Interactive Germany map: cities with their universities, student places,
// your GPS position, nearest universities and city cost cards.
// Map tiles © OpenStreetMap contributors, drawn with Leaflet (both free, no key).

const GERMANY = [[47.2, 5.8], [55.1, 15.1]];
const CATEGORIES = {
  city: { label: 'Cities & universities', emoji: '🎓' },
  office: { label: 'Embassies & offices', emoji: '🏛️' },
  airport: { label: 'Airports', emoji: '✈️' },
  station: { label: 'Main stations', emoji: '🚉' },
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
async function loadMapData(universities) {
  if (mapData) return mapData;
  const m = await fetch('data/map.json').then((r) => r.json());
  const byName = new Map(m.cities.map((c) => [c.name, { ...c, unis: [] }]));
  for (const u of universities) {
    const c = byName.get(m.universityCity[u.id]);
    if (c) { c.unis.push(u); u.mapCity = c.name; }
  }
  const cities = [...byName.values()].filter((c) => c.unis.length || c.rent);
  cities.forEach((c) => c.unis.sort((a, b) => a.name.localeCompare(b.name)));
  mapData = { ...m, cities, cityByName: new Map(cities.map((c) => [c.name, c])) };
  return mapData;
}

export function mapView({ data, esc, hero, store, toast, safeUrl }, target = '') {
  const S = { layers: store.get('map.layers', { city: true, office: true, airport: true, station: false }), transit: store.get('map.transit', false), budget: store.get('map.budget', 0), me: null };
  const [kind, ...rest] = target.split('/');
  const targetId = rest.join('/');

  const html = hero({
    eyebrow: 'Map', title: 'Explore Germany',
    text: 'Cities, universities and the places every student needs: embassy, immigration offices, airports and main stations. Use your location to find the nearest universities.',
  }) + `<div class="wrap stack">
    <div class="map-shell card reveal">
      <div class="map-box"><div id="map" role="application" aria-label="Map of Germany"></div>
        <button class="map-gps btn" id="gps" type="button" title="Show my location">📍 <span>My location</span></button>
      </div>
      <aside class="map-panel" id="panel" aria-live="polite"></aside>
    </div>
    <h2 class="reveal" style="margin-top:8px">🏙️ Student cities at a glance</h2>
    <div class="card reveal row budget">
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
    const distTo = (p) => (S.me ? fmtKm(km(S.me, p)) : '');

    // ---------- panel views
    function showHome() {
      const q = panel.querySelector('#mq')?.value || '';
      panel.innerHTML = `
        <div class="search"><input class="input" id="mq" type="search" placeholder="Search a city, university or place…" autocomplete="off" value="${esc(q)}"></div>
        <div id="mres"></div>
        <div class="chips" style="margin:12px 0">${Object.entries(CATEGORIES).map(([k, v]) => `<button type="button" class="chip ${S.layers[k] ? 'on' : ''}" data-layer="${k}">${v.emoji} ${v.label}</button>`).join('')}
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
        ...md.cities.filter((c) => c.name.toLowerCase().includes(t)).slice(0, 5).map((c) => ({ go: `city/${c.name}`, icon: '🏙️', title: c.name, sub: `${c.unis.length} universit${c.unis.length === 1 ? 'y' : 'ies'} · ${c.state}` })),
        ...data.universities.filter((u) => u.mapCity && `${u.name} ${u.city || ''}`.toLowerCase().includes(t)).slice(0, 8).map((u) => ({ go: `uni/${u.id}`, icon: '🎓', title: u.name, sub: u.mapCity })),
        ...md.places.filter((p) => `${p.name} ${p.city}`.toLowerCase().includes(t)).slice(0, 5).map((p) => ({ go: `place/${p.id}`, icon: CATEGORIES[p.category].emoji, title: p.name, sub: p.city })),
      ];
      box.innerHTML = hits.length ? `<div class="map-list">${hits.map((h) => `<button type="button" class="map-item" data-go="${esc(h.go)}"><span>${h.icon}</span><span class="grow"><b>${esc(h.title)}</b><small>${esc(h.sub)}</small></span></button>`).join('')}</div>`
        : '<p class="muted small">Nothing found.</p>';
    }

    function nearestHtml() {
      if (!S.me) {
        return `<div class="notice info"><span>📍</span><div><b>Find universities near you.</b> Tap <i>My location</i> on the map and allow location access. Your position stays in your browser.</div></div>`;
      }
      const list = data.universities.filter((u) => u.mapCity)
        .map((u) => ({ u, d: km(S.me, md.cityByName.get(u.mapCity)) }))
        .sort((a, b) => a.d - b.d).slice(0, 8);
      const offices = md.places.filter((p) => p.category === 'airport').map((p) => ({ p, d: km(S.me, p) })).sort((a, b) => a.d - b.d)[0];
      return `<h3 style="margin-top:4px">Nearest universities</h3>
        <div class="map-list">${list.map(({ u, d }) => `<button type="button" class="map-item" data-go="uni/${esc(u.id)}"><span>🎓</span><span class="grow"><b>${esc(u.name)}</b><small>${esc(u.mapCity)}</small></span><span class="tag">${fmtKm(d)}</span></button>`).join('')}</div>
        ${offices ? `<p class="small muted" style="margin:10px 0 4px">Nearest airport: <a href="#" data-go="place/${esc(offices.p.id)}">${esc(offices.p.name)}</a> · ${fmtKm(offices.d)}</p>` : ''}
        <p class="small" style="margin:4px 0 0"><b>Near me:</b> ${SERVICES.slice(0, 3).map((s) => `<a href="${gmapsSearch(s.q, S.me)}" target="_blank" rel="noopener">${s.label}</a>`).join(' · ')}</p>`;
    }

    function transitChip() {
      return `<button type="button" class="chip transit ${S.transit ? 'on' : ''}" data-transit title="Show bus, tram, U-Bahn, S-Bahn and train lines">🚌 Public transport lines</button>`;
    }
    const howToGet = (dest) => `<a class="btn small" href="${transitDir(dest, S.me)}" target="_blank" rel="noopener">🚌 How to get there</a>`;

    function back() { return '<button type="button" class="btn ghost small map-back" data-go="home">← All places</button>'; }

    function showCity(c) {
      const total = c.rent ? c.rent + OTHER_COSTS : 0;
      panel.innerHTML = `${back()}
        <div class="eyebrow-dark">${esc(c.state)}</div>
        <h2 style="margin:0 0 6px">${esc(c.name)}</h2>
        <div class="row small muted" style="gap:8px;margin-bottom:10px">
          ${c.population ? `<span>👥 ${c.population.toLocaleString('en-US')} people</span>` : ''}${S.me ? `<span>📍 ${distTo(c)} from you</span>` : ''}
        </div>
        ${c.about ? `<p style="margin:0 0 10px">${esc(c.about)}</p>` : ''}
        ${c.rent ? `<div class="cost"><div><small>Room in shared flat</small><b>~€${c.rent}</b></div><div><small>Monthly budget</small><b>~€${total}</b></div></div>
          <p class="muted small" style="margin:6px 0 12px">Rough estimate: rent plus about €${OTHER_COSTS} for food, insurance, phone and transport.</p>` : ''}
        <h3>${c.unis.length ? `Universities here (${c.unis.length})` : 'Universities'}</h3>
        ${c.unis.length ? `<div class="map-list">${c.unis.map((u) => `<button type="button" class="map-item" data-go="uni/${esc(u.id)}"><span>🎓</span><span class="grow"><b>${esc(u.name)}</b><small>${esc(u.type)}${u.programs.length ? ` · ${u.programs.length} program${u.programs.length > 1 ? 's' : ''} in this app` : ''}</small></span></button>`).join('')}</div>` : '<p class="muted small">No universities from our list are in this city.</p>'}
        <h3 style="margin-top:14px">Getting around</h3>
        <div class="chips">${transitChip()}<a class="chip" href="#/guide/transport">🎫 Deutschlandticket & semester ticket</a></div>
        <h3 style="margin-top:14px">Find in ${esc(c.name)}</h3>
        <div class="chips">${SERVICES.map((s) => `<a class="chip" href="${gmapsSearch(`${s.q} ${c.name}`, c)}" target="_blank" rel="noopener" title="${esc(s.hint)}">${esc(s.label)} ↗</a>`).join('')}</div>`;
    }

    function showUni(u) {
      const c = md.cityByName.get(u.mapCity);
      const site = safeUrl(u.website);
      panel.innerHTML = `${back()}
        <div class="eyebrow-dark">${esc(u.type)}</div>
        <h2 style="margin:0 0 6px">${esc(u.name)}</h2>
        <p class="muted small" style="margin:0 0 12px">📍 ${esc([u.mapCity, u.state].filter(Boolean).join(', '))}${S.me ? ` · ${distTo(c)} from you` : ''}</p>
        <div class="row" style="gap:8px">
          ${howToGet(`${u.name}, ${u.mapCity}, Germany`)}
          <a class="btn small secondary" href="#/university/${encodeURIComponent(u.id)}">Details & programs</a>
          ${site ? `<a class="btn small secondary" href="${esc(site)}" target="_blank" rel="noopener">Website ↗</a>` : ''}
        </div>
        <p class="muted small" style="margin-top:10px">The pin shows the city centre. How to get there finds the exact campus and the bus, tram or train route from where you are.</p>
        <button type="button" class="map-item" data-go="city/${esc(c.name)}" style="margin-top:8px"><span>🏙️</span><span class="grow"><b>About ${esc(c.name)}</b><small>${c.rent ? `Rent ~€${c.rent} · ` : ''}${c.unis.length} universit${c.unis.length === 1 ? 'y' : 'ies'}</small></span><span>›</span></button>`;
    }

    function showPlace(p) {
      const cat = CATEGORIES[p.category];
      const site = safeUrl(p.website);
      panel.innerHTML = `${back()}
        <div class="eyebrow-dark">${cat.emoji} ${esc(cat.label)}</div>
        <h2 style="margin:0 0 6px">${esc(p.name)}</h2>
        <p class="muted small" style="margin:0 0 10px">${esc(p.address || p.city)}${S.me ? ` · ${distTo(p)} from you` : ''}</p>
        ${p.details ? `<p style="margin:0 0 12px">${esc(p.details)}</p>` : ''}
        <div class="row" style="gap:8px">
          ${howToGet(p.address || `${p.name}, ${p.city}`)}
          ${p.category === 'station' || p.category === 'airport' ? `<a class="btn small secondary" href="${DB_URL}" target="_blank" rel="noopener">🚆 Train times (DB)</a>` : ''}
          <a class="btn small secondary" href="${osmLink(p)}" target="_blank" rel="noopener">OpenStreetMap ↗</a>
          ${site ? `<a class="btn small secondary" href="${esc(site)}" target="_blank" rel="noopener">Website ↗</a>` : ''}
        </div>
        ${md.cityByName.get(p.city) ? `<button type="button" class="map-item" data-go="city/${esc(p.city)}" style="margin-top:12px"><span>🏙️</span><span class="grow"><b>About ${esc(p.city)}</b><small>Universities, rent and services</small></span><span>›</span></button>` : ''}`;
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
    const cityIcon = (c) => L.divIcon({
      className: '', iconSize: null,
      html: `<div class="city-pin ${budgetOk(c) ? '' : 'over'} ${c.unis.length >= 5 ? 'big' : ''}"><span>🎓 ${c.unis.length}</span><em>${esc(c.name)}</em></div>`,
    });
    const placeIcon = (p) => L.divIcon({ className: '', iconSize: [34, 34], iconAnchor: [17, 17], html: `<div class="place-pin ${p.category}">${CATEGORIES[p.category].emoji}</div>` });

    function buildMarkers() {
      for (const k of Object.keys(CATEGORIES)) groups[k] = L.layerGroup();
      for (const c of md.cities) {
        if (!c.unis.length) continue;
        const m = L.marker([c.lat, c.lon], { icon: cityIcon(c), title: c.name, riseOnHover: true, zIndexOffset: c.unis.length * 10 })
          .on('click', () => go(`city/${c.name}`, false));
        cityMarkers.set(c.name, m); m.addTo(groups.city);
      }
      for (const p of md.places) {
        const m = L.marker([p.lat, p.lon], { icon: placeIcon(p), title: p.name, zIndexOffset: 1000 }).on('click', () => go(`place/${p.id}`, false));
        placeMarkers.set(p.id, m); m.addTo(groups[p.category]);
      }
      syncLayers();
    }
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
      const list = md.cities.filter((c) => c.rent).sort((a, b) => (S.me ? km(S.me, a) - km(S.me, b) : a.rent - b.rent));
      root.querySelector('#cityCards').innerHTML = list.map((c, i) => `
        <button type="button" class="card lift city-card reveal ${budgetOk(c) ? '' : 'over'}" style="--i:${Math.min(i, 12)}" data-city="${esc(c.name)}">
          <div class="row" style="justify-content:space-between"><h3 style="margin:0">${esc(c.name)}</h3><span class="tag ${budgetOk(c) ? 'green' : 'red'}">~€${c.rent}</span></div>
          <p class="muted small" style="margin:6px 0 8px">${esc(c.about)}</p>
          <div class="small"><b>${c.unis.length}</b> universit${c.unis.length === 1 ? 'y' : 'ies'} · ${esc(c.state)}${S.me ? ` · ${distTo(c)}` : ''}</div>
        </button>`).join('');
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
    panel.innerHTML = '<div class="empty"><span class="big">🗺️</span>Loading map…</div>';
    Promise.all([loadLeaflet(), loadMapData(data.universities)]).then(([leaflet, m]) => {
      if (!alive) return;
      L = leaflet; md = m;
      map = L.map(root.querySelector('#map'), { zoomControl: true, minZoom: 3, maxZoom: 18, worldCopyJump: true }).fitBounds(GERMANY);
      setBase();
      map.on('zoomend', zoomClass); zoomClass();
      buildMarkers();
      root.querySelector('#mapNote').textContent = md.note;
      renderCards();
      kind && targetId ? go(`${kind}/${targetId}`) : showHome();
    }).catch(() => {
      panel.innerHTML = '<div class="notice"><span>⚠️</span><div>The map could not load. Check your connection and reload the page.</div></div>';
    });

    return () => {
      alive = false;
      if (watchId != null) navigator.geolocation.clearWatch(watchId);
      map?.remove();
    };
  }

  return { html, mount };
}
