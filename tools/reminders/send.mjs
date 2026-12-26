// Sends the daily reminder emails. Run by .github/workflows/reminder-emails.yml; see README, "Reminder emails".
// The workflow log is public: print only counts and error codes here, never names, addresses or deadlines.
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';
import { daysBetween, addDays } from '../../docs/js/facts.js';
import { dueItems, email, SITE } from './digest.mjs';

const MAX_MAILS = 450; // Gmail stops an account at 500 a day
const dhaka = (date) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Dhaka' }).format(date);

/** Returns { due, sent, failed }. `send({ to, subject, text })` delivers one email. */
export async function run({ db, auth, send, facts, today, since }) {
  // Everyone with reminder settings. settings/deploy (admin) lives in a collection of the same name.
  const all = (await db.collectionGroup('settings').get()).docs
    .filter((d) => d.id === 'reminders' && d.ref.path.startsWith('users/') && d.data().email === true);
  const mails = [];
  for (let i = 0; i < all.length; i += 100) {
    const part = all.slice(i, i + 100);
    const { users } = await auth.getUsers(part.map((d) => ({ uid: d.ref.parent.parent.id })));
    const byId = new Map(users.map((u) => [u.uid, u]));
    for (const d of part) {
      const u = byId.get(d.ref.parent.parent.id);
      // An unconfirmed address may belong to somebody else.
      if (!u?.email || !u.emailVerified || u.disabled) continue;
      const refs = ['deadlineReminders', 'apps', 'reminders'].map((k) => db.doc(`users/${u.uid}/data/${k}`));
      const data = {};
      for (const s of await db.getAll(...refs)) if (s.exists) { try { data[s.id] = JSON.parse(s.data().json); } catch { /* unreadable entry: skip it */ } }
      const items = dueItems({ data, daysBefore: d.data().daysBefore, facts, today, since });
      if (items.length) mails.push({ to: u.email, days: items[0].days, ...email(items) });
    }
  }
  mails.sort((a, b) => a.days - b.days); // the most urgent first, in case the daily limit is reached
  let sent = 0;
  let failed = Math.max(0, mails.length - MAX_MAILS);
  for (const { to, subject, text } of mails.slice(0, MAX_MAILS)) {
    try { await send({ to, subject, text }); sent++; } catch (e) { failed++; console.warn(`One email failed: ${e.responseCode || e.code || 'unknown error'}`); }
  }
  return { due: mails.length, sent, failed };
}

/** Day of the last successful daily run, at most a week back. */
async function lastRun(today) {
  const { GITHUB_REPOSITORY: repo, GITHUB_TOKEN: token, GITHUB_API_URL: api } = process.env;
  const r = await fetch(`${api}/repos/${repo}/actions/workflows/reminder-emails.yml/runs?event=schedule&status=success&per_page=1`, { headers: { Authorization: `Bearer ${token}` }, signal: AbortSignal.timeout(20000) });
  if (!r.ok) throw new Error(`Could not read earlier runs: HTTP ${r.status}`);
  const [run] = (await r.json()).workflow_runs;
  if (!run) return addDays(today, -1);
  const day = dhaka(new Date(run.run_started_at));
  return daysBetween(day, today) > 7 ? addDays(today, -7) : day;
}

/** The facts on the live site, because an admin's published edits exist only there. */
async function liveFacts() {
  const json = await fetch(`${SITE}/data/program-details.json`, { signal: AbortSignal.timeout(20000) })
    .then((r) => (r.ok ? r.json() : Promise.reject(new Error(`HTTP ${r.status}`))))
    .catch(() => { console.warn('The live site did not answer; using the facts in the repository.'); return JSON.parse(readFileSync(new URL('../../docs/data/program-details.json', import.meta.url), 'utf8')); });
  return new Map(json.details.map((d) => [d.id, d]));
}

async function main() {
  const { FIREBASE_SERVICE_ACCOUNT: key, GMAIL_ADDRESS: user, GMAIL_APP_PASSWORD: pass } = process.env;
  const missing = Object.entries({ FIREBASE_SERVICE_ACCOUNT: key, GMAIL_ADDRESS: user, GMAIL_APP_PASSWORD: pass }).filter(([, v]) => !v).map(([k]) => k);
  if (missing.length === 3) { console.log('::notice::Reminder emails are not set up yet. See README, "Reminder emails".'); return; }
  if (missing.length) throw new Error(`Missing repository secrets: ${missing.join(', ')}`);
  let account;
  try { account = JSON.parse(key); } catch { throw new Error('FIREBASE_SERVICE_ACCOUNT must hold the whole JSON key file'); }

  const [{ initializeApp, cert }, { getFirestore }, { getAuth }, { createTransport }] = await Promise.all(
    [import('firebase-admin/app'), import('firebase-admin/firestore'), import('firebase-admin/auth'), import('nodemailer')]);
  const app = initializeApp({ credential: cert(account) });
  const mailer = createTransport({ service: 'gmail', pool: true, maxConnections: 1, auth: { user, pass: pass.replace(/\s/g, '') } });
  const send = (mail) => mailer.sendMail({ from: { name: 'BD2Germany', address: user }, ...mail });
  const today = dhaka(new Date());
  try {
    if (process.argv.includes('--test')) {
      // Reads one entry and one account to prove the key works, then writes only to the sender itself.
      await getFirestore(app).collectionGroup('settings').limit(1).get();
      await getAuth(app).listUsers(1);
      await send({ to: user, subject: 'BD2Germany reminder emails work', text: 'This is a test. The database key and the Gmail password are set up correctly.' });
      console.log('Test passed. Look for the email in the inbox of the sending address.');
      return;
    }
    const since = await lastRun(today);
    const r = await run({ db: getFirestore(app), auth: getAuth(app), send, facts: await liveFacts(), today, since });
    console.log(`Reminder emails for ${today}, since ${since}: ${r.due} due, ${r.sent} sent, ${r.failed} failed`);
    if (r.failed) console.log(`::warning::${r.failed} reminder emails were not sent`);
    if (r.due && !r.sent) throw new Error('No email could be sent');
  } finally { mailer.close(); }
}

if (import.meta.url === pathToFileURL(process.argv[1] || '').href) {
  // Library errors can quote addresses, so only the code or our own message is printed.
  main().then(() => process.exit(0), (e) => { console.error(`::error::${e.responseCode || e.code || (e.constructor === Error ? e.message : e.name)}`); process.exit(1); });
}
