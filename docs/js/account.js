// Sign-in and sync across devices (Firebase). Hidden until firebase-config.js is filled in.
// Google's code is loaded only when a student opens the sign-in page or is signed in already,
// so other visitors' browsers never contact Firebase.
import { $, esc, hero, icon, store, toast } from './ui.js';
import { REMIND_DAYS } from './reminders.js';
import { resolve, SYNC_KEYS } from './sync.js';
import { EMULATORS, FIREBASE_CONFIG, REMINDER_EMAILS } from './firebase-config.js';

const SDK = 'https://www.gstatic.com/firebasejs/13.5.1';
export const accountsOn = Boolean(FIREBASE_CONFIG);

let fb = null; // { auth, db, a: auth module, f: firestore module }
let user = null;
let status = ''; // '' | 'saving' | 'saved' | 'offline'
let refresh = () => {};

/** For page texts that say where a student's data is kept. */
export const keptWhere = () => (store.get('sync', null) ? 'Synced with your account.' : 'Kept in this browser only.');

let loading = null;
function load() {
  loading ??= (async () => {
    const [{ initializeApp }, a, f] = await Promise.all(['app', 'auth', 'firestore'].map((m) => import(`${SDK}/firebase-${m}.js`)));
    const app = initializeApp(FIREBASE_CONFIG);
    fb = { a, f, auth: a.getAuth(app), db: f.getFirestore(app) };
    if (EMULATORS) {
      a.connectAuthEmulator(fb.auth, EMULATORS.auth, { disableWarnings: true });
      f.connectFirestoreEmulator(fb.db, ...EMULATORS.firestore);
    }
    await new Promise((ready) => {
      a.onAuthStateChanged(fb.auth, (u) => {
        const changed = u?.uid !== user?.uid;
        user = u;
        paintSlot();
        if (u && changed) startSync();
        if (location.hash.startsWith('#/account')) refresh();
        ready();
      });
    });
  })().catch((e) => { loading = null; throw e; });
  return loading;
}

// ---------------------------------------------------------------- sync
// store "sync" = { uid, seen: { key: time of the account copy we have }, dirty: [keys changed here] }
const meta = () => store.get('sync', null);
const setMeta = (change) => store.set('sync', { ...meta(), ...change });
const ref = (key) => fb.f.doc(fb.db, 'users', user.uid, 'data', key);
let applying = false;
let running = Promise.resolve(true);
let timer = 0;
let lastPull = 0;

function clearLocal() {
  for (const k of [...SYNC_KEYS, 'sync']) localStorage.removeItem(`bd2g.${k}`);
}

function startSync() {
  const m = meta();
  // Another person's synced data must not flow into this account.
  if (m && m.uid !== user.uid) clearLocal();
  if (meta()?.uid !== user.uid) store.set('sync', { uid: user.uid, seen: {}, dirty: SYNC_KEYS.filter((k) => store.get(k, null) != null) });
  sync(true);
}

/** Syncs one key at a time in a transaction, so a change from another device is never overwritten unseen. */
async function syncKey(key) {
  const { f, db } = fb;
  const wasDirty = meta().dirty.includes(key);
  const local = store.get(key, null);
  // The key stays marked as changed until the account has confirmed it, so closing the page
  // halfway loses nothing: the next visit sends it again.
  const result = await f.runTransaction(db, async (t) => {
    const snap = await t.get(ref(key));
    const remote = snap.exists() ? { value: JSON.parse(snap.data().json), at: snap.data().updatedAt.toMillis() } : null;
    const r = resolve(key, { remote, local, seen: meta().seen[key], dirty: wasDirty });
    if (r.write) t.set(ref(key), { json: JSON.stringify(r.value), updatedAt: f.serverTimestamp() });
    return { ...r, at: remote?.at };
  });
  let { at } = result;
  if (result.write) {
    const now = await f.getDocFromServer(ref(key));
    // If yet another device wrote in between, leave `at` unknown so the next sync looks again.
    at = now.exists() && now.data().json === JSON.stringify(result.value) ? now.data().updatedAt.toMillis() : undefined;
  }
  // Compared by value, because the change may also come from another tab.
  const changedMeanwhile = JSON.stringify(store.get(key, null)) !== JSON.stringify(local);
  if (changedMeanwhile) {
    // Without a merge, the account now holds exactly what we sent; the newer change goes next.
    setMeta({ ...(!result.keep && { seen: { ...meta().seen, [key]: at } }), dirty: [...new Set([...meta().dirty, key])] });
    return false;
  }
  if (result.keep) {
    applying = true;
    store.set(key, result.value);
    applying = false;
  }
  setMeta({ seen: { ...meta().seen, [key]: at }, dirty: meta().dirty.filter((k) => k !== key) });
  return result.keep;
}

/** pull = also look for changes from other devices. Resolves to true when everything is saved. */
function sync(pull = false) {
  const uid = user?.uid;
  running = running.then(async () => {
    if (!user || user.uid !== uid || meta()?.uid !== uid) return false;
    setStatus('saving');
    try {
      const keys = new Set(meta().dirty);
      if (pull) {
        lastPull = Date.now();
        const snap = await fb.f.getDocsFromServer(fb.f.collection(fb.db, 'users', uid, 'data'));
        snap.forEach((d) => { if (SYNC_KEYS.includes(d.id) && d.data().updatedAt.toMillis() !== meta().seen[d.id]) keys.add(d.id); });
      }
      let changed = false;
      for (const k of keys) {
        // A key that the published firestore.rules don't know yet must not hold up the others.
        try { changed = (await syncKey(k)) || changed; } catch (e) { if (e.code !== 'permission-denied') throw e; console.warn('Sync refused', k); }
      }
      setStatus('saved');
      // Show data from another device, unless the student is typing.
      if (changed && !/^(INPUT|TEXTAREA|SELECT)$/.test(document.activeElement?.tagName)) refresh();
      return meta().dirty.length === 0;
    } catch (e) {
      console.warn('Sync failed', e.code || e);
      setStatus('offline');
      return false;
    }
  });
  return running;
}

function onStoreChange(e) {
  if (applying || !SYNC_KEYS.includes(e.detail) || !meta()) return;
  setMeta({ dirty: [...new Set([...meta().dirty, e.detail])] });
  clearTimeout(timer);
  timer = setTimeout(() => { if (user) sync(); }, 1500);
}

function setStatus(s) {
  status = s;
  const el = $('#syncStatus');
  if (el) el.textContent = STATUS[s];
}
const STATUS = {
  '': '', saving: 'Saving…', saved: 'Everything is saved to your account.',
  offline: "Couldn't reach your account. Your changes are safe in this browser and will be sent when you're back online.",
};

// ---------------------------------------------------------------- start
function paintSlot() {
  const signedIn = Boolean(user || (!fb && meta()));
  $('#accountSlot').innerHTML = `<a class="btn secondary small" href="#/account">${icon('user')}<span>${signedIn ? 'Account' : 'Sign in'}</span></a>`;
}

export function initAccount(options) {
  if (!accountsOn) return;
  refresh = options.refresh;
  paintSlot();
  addEventListener('bd2g-store', onStoreChange);
  addEventListener('online', () => { if (user) sync(true); });
  document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible' && user && Date.now() - lastPull > 60000) sync(true); });
  if (meta()) load().catch(() => setStatus('offline'));
}

// ---------------------------------------------------------------- account page
const ERRORS = {
  'auth/invalid-credential': 'That email and password do not match an account.',
  'auth/wrong-password': 'That password is not right.',
  'auth/user-not-found': 'There is no account with that email.',
  'auth/email-already-in-use': 'There is already an account with that email. Sign in instead, or use Google if you signed up that way.',
  'auth/weak-password': 'Choose a password with at least 6 characters.',
  'auth/invalid-email': 'Check the email address.',
  'auth/too-many-requests': 'Too many tries. Wait a few minutes, then try again.',
  'auth/network-request-failed': 'No connection. Check your internet and try again.',
  'auth/popup-blocked': 'Your browser blocked the Google window. Allow pop-ups for this site and try again.',
};
const QUIET = ['auth/popup-closed-by-user', 'auth/cancelled-popup-request'];
const PRIVACY = `<p class="muted small">Your account keeps your email address, saved programmes, applications, checklist, reminders, German grade and chances profile, so you can use them on another device. Google Firebase stores this data in Frankfurt and handles sign-in, for which Google may keep your email address in the United States. The rules let only you open them on this site; the person who runs BD2Germany can see them in the database. Don't write passport or bank details in your notes. You can delete the account here at any time.</p>`;

export function accountView() {
  const title = user ? 'Your account' : 'Sign in to keep your data on every device';
  return {
    html: hero({ title, text: user ? `Signed in as ${esc(user.email)}.` : 'Optional. Everything on BD2Germany works without an account.' }) + '<div class="wrap" id="account"></div>',
    mount(root) {
      const box = $('#account', root);
      if (!fb) {
        box.innerHTML = '<div class="card"><p>Loading…</p></div>';
        load().then(() => { if (box.isConnected) refresh(); })
          .catch(() => { box.innerHTML = '<div class="notice"><div>Sign-in could not load. Check your connection, then reload the page.</div></div>'; });
        return;
      }
      user ? signedInPage(box) : signInPage(box);
    },
  };
}

/** Shows `page(box)` once signed in; otherwise says that this page needs an account. */
function forMembers(title, text, page) {
  return {
    html: hero({ title, text }) + '<div class="wrap" id="account"><div class="card"><p>Loading…</p></div></div>',
    mount(root) {
      const box = $('#account', root);
      load().then(() => {
        if (!box.isConnected) return;
        if (user) page(box);
        else box.innerHTML = `<div class="card stack"><p>Sign in first, then come back to this page.</p><p><a class="btn" href="#/account">Sign in</a></p></div>`;
      }).catch((e) => { console.warn(e.code || e); box.innerHTML = '<div class="notice"><div>This page could not load. Check your connection, then reload.</div></div>'; });
    },
  };
}

export const adminView = () => forMembers('Admin dashboard', 'Edit programmes, answer student reports and publish changes.',
  (box) => import('./admin.js').then((m) => m.mountAdmin(box, { fb, user })));

/** Lets a signed-in student tell the admins about a mistake in one programme. */
export function reportView(program) {
  return forMembers('Report a mistake', `${esc(program.name)}, ${esc(program.university)}`, (box) => {
    box.innerHTML = `<form class="card stack">
      <div class="field"><label for="msg">What is wrong, and what should it say?</label><textarea class="input" id="msg" rows="5" minlength="5" maxlength="2000" required></textarea></div>
      <div class="field"><label for="src">Link to the official page (optional)</label><input class="input" id="src" type="url" maxlength="490" placeholder="https://"></div>
      <p class="muted small">The people who run BD2Germany see your message together with your account id.</p>
      <p class="form-error" role="alert"></p><div class="row"><button class="btn">Send report</button><a class="btn ghost" href="#/program/${encodeURIComponent(program.id)}">Cancel</a></div></form>`;
    $('form', box).addEventListener('submit', (e) => {
      e.preventDefault();
      attempt(box, $('button', e.target), async () => {
        await fb.f.addDoc(fb.f.collection(fb.db, 'corrections'), {
          uid: user.uid, programId: program.id, message: $('#msg', box).value.trim(), sourceUrl: $('#src', box).value.trim() || null, status: 'open', createdAt: fb.f.serverTimestamp(),
        });
        toast('Thank you. We will check it.');
        location.hash = `#/program/${encodeURIComponent(program.id)}`;
      });
    });
  });
}

/** Runs an account action with its button disabled, and shows a readable error. */
async function attempt(box, button, action) {
  const err = $('.form-error', box);
  err.textContent = '';
  button.disabled = true;
  try { await action(); } catch (e) {
    if (!QUIET.includes(e.code)) { console.warn(e.code || e); err.textContent = ERRORS[e.code] || 'That did not work. Try again in a moment.'; }
  } finally { button.disabled = false; }
}

function signInPage(box) {
  const { a, auth } = fb;
  box.innerHTML = `<div class="split">
    <div class="card stack">
      <button type="button" class="btn" id="google">Continue with Google</button>
      <form class="stack" id="emailForm">
        <div class="field"><label for="email">Email</label><input class="input" id="email" type="email" autocomplete="email" required></div>
        <div class="field"><label for="password">Password</label><input class="input" id="password" type="password" autocomplete="current-password" minlength="6" required></div>
        <p class="form-error" role="alert"></p>
        <div class="row"><button class="btn" value="in">Sign in</button><button class="btn secondary" value="up">Create account</button><button type="button" class="btn ghost" id="forgot">Forgot password?</button></div>
      </form>
    </div>
    <div class="card"><h2>${icon('lock')}What is stored</h2>${PRIVACY}<p class="muted small">What you have already saved in this browser is added to your account when you sign in.</p></div>
  </div>`;
  const email = () => $('#email', box).value.trim();
  $('#google', box).addEventListener('click', (e) => attempt(box, e.currentTarget, () => a.signInWithPopup(auth, new a.GoogleAuthProvider())));
  $('#emailForm', box).addEventListener('submit', (e) => {
    e.preventDefault();
    const password = $('#password', box).value;
    attempt(box, e.submitter || $('[value="in"]', box), async () => {
      if (e.submitter?.value !== 'up') { await a.signInWithEmailAndPassword(auth, email(), password); return; }
      const { user: u } = await a.createUserWithEmailAndPassword(auth, email(), password);
      a.sendEmailVerification(u).then(() => toast('We sent you an email to confirm your address')).catch(() => {});
    });
  });
  $('#forgot', box).addEventListener('click', (e) => attempt(box, e.currentTarget, async () => {
    if (!email()) { $('.form-error', box).textContent = 'Type your email above first.'; return; }
    // Same message whether or not the account exists, so nobody can probe for emails.
    await a.sendPasswordResetEmail(auth, email()).catch((x) => { if (x.code !== 'auth/user-not-found') throw x; });
    toast('If that email has an account, a reset link is on its way');
  }));
}

/** The switch for reminder emails (tools/reminders). Only confirmed addresses get any. */
async function reminderEmails(box) {
  const { a, f, db } = fb;
  const settings = f.doc(db, 'users', user.uid, 'settings', 'reminders');
  let on;
  try {
    if (!user.emailVerified) await user.reload(); // it may have been confirmed since signing in
    on = (await f.getDoc(settings)).data()?.email === true;
  } catch (e) { console.warn(e.code || e); return; }
  if (!box.isConnected) return;
  box.innerHTML = `<h2>${icon('bell')}Reminder emails</h2>
    ${user.emailVerified ? `<label class="toggle">Email me before my deadlines <input type="checkbox" ${on ? 'checked' : ''}></label>` : '<p>Confirm your email address first, using the link we sent you. Then reload this page.</p><button type="button" class="btn secondary small">Send the link again</button>'}
    <p class="muted small">You get an email ${REMIND_DAYS.slice(0, -1).join(', ')} and ${REMIND_DAYS.at(-1)} days before deadlines where you pressed "Remind me", and before the dates in My applications and your own reminders. It is sent through Gmail to ${esc(user.email)}. An email can be late or land in spam, so keep your own note of important dates.</p>
    <p class="form-error" role="alert"></p>`;
  $('input', box)?.addEventListener('change', async (e) => {
    const input = e.target;
    input.disabled = true;
    await attempt(box, input, async () => {
      try { await f.setDoc(settings, { email: input.checked, daysBefore: REMIND_DAYS }); } catch (x) { input.checked = !input.checked; throw x; }
      toast(input.checked ? 'Reminder emails are on' : 'Reminder emails are off');
    });
  });
  $('button', box)?.addEventListener('click', (e) => attempt(box, e.currentTarget, async () => { await a.sendEmailVerification(user); toast('Sent. Check your inbox and spam folder.'); }));
}

function signedInPage(box) {
  const { a, f, auth, db } = fb;
  const byPassword = user.providerData.some((p) => p.providerId === 'password');
  box.innerHTML = `<div class="split">
    <div class="card stack">
      <h2>${icon('smartphone')}Sync</h2>
      <p id="syncStatus" role="status">${STATUS[status]}</p>
      <div class="row"><button type="button" class="btn secondary" id="syncNow">Sync now</button><button type="button" class="btn secondary" id="signOut">Sign out</button></div>
      <p id="adminLink" hidden><a href="#/admin">Open the admin dashboard</a></p>
      <p class="muted small">Signing out also removes your saved data from this browser. It stays in your account.</p>
      <p class="form-error" role="alert"></p>
      ${REMINDER_EMAILS ? '<div id="mails"></div>' : ''}
    </div>
    <div class="card"><h2>${icon('lock')}What is stored</h2>${PRIVACY}
      <details><summary>Delete my account</summary>
        <form class="stack" id="deleteForm" style="margin-top:12px"><p>This erases your account and everything stored in it. It can't be undone. The copy in this browser stays.</p>
          ${byPassword ? '<div class="field"><label for="confirmPw">Your password</label><input class="input" id="confirmPw" type="password" autocomplete="current-password" required></div>' : '<p>Google will ask you to confirm that it is you.</p>'}
          <button class="btn accent">Delete my account</button></form></details></div>
  </div>`;
  f.getDoc(f.doc(db, 'admins', user.uid)).then((d) => { if (d.exists() && box.isConnected) $('#adminLink', box).hidden = false; }).catch(() => {});
  if (REMINDER_EMAILS) reminderEmails($('#mails', box));
  $('#syncNow', box).addEventListener('click', (e) => attempt(box, e.currentTarget, () => sync(true)));
  $('#signOut', box).addEventListener('click', (e) => attempt(box, e.currentTarget, async () => {
    if (!(await sync())) { $('.form-error', box).textContent = "Your latest changes aren't saved to your account yet. Connect to the internet and try again."; return; }
    clearLocal();
    await a.signOut(auth);
    toast('Signed out');
  }));
  $('#deleteForm', box).addEventListener('submit', (e) => {
    e.preventDefault();
    attempt(box, $('button', e.target), async () => {
      // Confirm first: otherwise the data could be erased while the account itself is refused.
      if (byPassword) await a.reauthenticateWithCredential(user, a.EmailAuthProvider.credential(user.email, $('#confirmPw', box).value));
      else await a.reauthenticateWithPopup(user, new a.GoogleAuthProvider());
      await running;
      const { uid } = user;
      localStorage.removeItem('bd2g.sync'); // stop syncing before erasing
      const mine = await f.getDocs(f.query(f.collection(db, 'corrections'), f.where('uid', '==', uid)));
      await Promise.all([
        ...SYNC_KEYS.map((k) => f.deleteDoc(f.doc(db, 'users', uid, 'data', k))),
        f.deleteDoc(f.doc(db, 'users', uid, 'settings', 'reminders')),
        ...mine.docs.map((d) => f.deleteDoc(d.ref)),
      ]);
      await a.deleteUser(user);
      toast('Your account is deleted');
    });
  });
}
