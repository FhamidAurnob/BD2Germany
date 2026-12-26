// Counts page views and errors with GoatCounter (free, no cookies, nothing stored in the browser).
// SITE_CODE is the name chosen at goatcounter.com/signup: "example" for example.goatcounter.com.
// While it is null nothing is sent. Setup: README, "Usage and errors".
export const SITE_CODE = null;
const LIVE_HOST = 'bd2germany.netlify.app'; // previews and local copies are not counted
const MAX_ERRORS = 5; // per page load, so a loop can't flood the counter

const optedOut = () => navigator.globalPrivacyControl === true || navigator.doNotTrack === '1';
const active = () => SITE_CODE && location.hostname === LIVE_HOST && !optedOut();

function send(data) {
  if (!active()) return;
  const url = `https://${SITE_CODE}.goatcounter.com/count?${new URLSearchParams({ ...data, s: screen.width, rnd: Math.random().toString(36).slice(2, 7) })}`;
  if (!navigator.sendBeacon?.(url)) new Image().src = url;
}

/** The name a page is counted under, or null for pages that are nobody's business. */
export function pageName(path, known) {
  if (path === '/admin') return null;
  if (!known) return '/not-found'; // the address could hold anything, so it isn't sent
  return path.replace(/^\/(report|map)\/.*/, '/$1');
}

let first = true;
export function countPage(path, known = true) {
  const p = pageName(path, known);
  if (!p) return;
  let r = '';
  // Only which website a visitor came from, and only for the first page.
  if (first) { try { const from = new URL(document.referrer); if (from.host !== location.host) r = from.origin; } catch { /* opened directly */ } }
  first = false;
  send({ p, t: document.title, ...(r && { r }) });
}

/** Leaves out whatever could come from a student: quoted text, addresses, links and long numbers. */
export const cleanMessage = (m) => String(m || 'Unknown error').replace(/(["'`“])[^"'`”]*["'`”]/g, '…').replace(/\S+@\S+/g, '…').replace(/https?:\S+/g, '…').replace(/\d{4,}/g, '…').replace(/\s+/g, ' ').trim().slice(0, 120);

const seen = new Set();
export function countError(message, place) {
  const p = `error: ${cleanMessage(message)} (${place})`;
  if (seen.has(p) || seen.size >= MAX_ERRORS) return;
  seen.add(p);
  send({ p, t: p, e: 'true' });
}

/** "js/app.js:120" for a place in this website's own code; null for browser extensions and other scripts. */
export function ownPlace(text, origin) {
  const at = String(text || '').split('\n').find((l) => l.includes(`${origin}/`));
  const m = at && at.slice(at.indexOf(origin) + origin.length + 1).match(/^([\w./-]*)(?:\?[^:]*)?:(\d+)/);
  return m ? `${m[1] || 'page'}:${m[2]}` : null;
}

export function watchErrors() {
  addEventListener('error', (e) => {
    const place = ownPlace(`${e.filename}:${e.lineno}`, location.origin);
    if (place) countError(e.message, place);
  });
  addEventListener('unhandledrejection', (e) => {
    const place = ownPlace(e.reason?.stack, location.origin);
    if (place) countError(e.reason.code || e.reason.message, place);
  });
}
