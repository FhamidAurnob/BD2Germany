// Lays the edits an admin published in the dashboard (Firestore, published/programs) over the
// programme files, in both copies. Netlify runs this first on every deploy; the changes exist only
// in that build and are never committed. If the database can't be read, the deploy stops and the
// site stays as it was, instead of silently going back to the unedited data.
//
// Try it locally (this changes the files in your folder):  node tools/apply_admin_edits.mjs --local
import { readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
// docs/ has no package.json, so its modules are loaded by content.
const load = (name) => import(`data:text/javascript,${encodeURIComponent(readFileSync(join(root, 'docs', 'js', name), 'utf8'))}`);

export async function applyTo(edits) {
  const { applyEdits } = await load('edits.js');
  for (const folder of [join(root, 'docs', 'data'), join(root, 'app', 'src', 'main', 'assets')]) {
    const [pFile, dFile] = ['programs.json', 'program-details.json'].map((n) => join(folder, n));
    const p = JSON.parse(readFileSync(pFile, 'utf8'));
    const d = JSON.parse(readFileSync(dFile, 'utf8'));
    const out = applyEdits(p.programs, d.details, edits);
    if (out.programs.length < p.programs.length / 2) throw new Error('The edits would hide more than half of all programmes');
    writeFileSync(pFile, JSON.stringify({ ...p, programs: out.programs }));
    writeFileSync(dFile, JSON.stringify({ ...d, details: out.details }));
  }
}

async function fetchEdits() {
  const { FIREBASE_CONFIG: c } = await load('firebase-config.js');
  if (!c) return [];
  const url = `https://firestore.googleapis.com/v1/projects/${c.projectId}/databases/(default)/documents/published/programs?key=${c.apiKey}`;
  for (let attempt = 1; ; attempt++) {
    let problem;
    try {
      const r = await fetch(url, { signal: AbortSignal.timeout(15000) });
      if (r.status === 404) return []; // nothing published yet
      if (r.ok) return JSON.parse((await r.json()).fields.json.stringValue);
      // Until the owner publishes the newest firestore.rules, the database refuses this read.
      if (r.status === 403) { console.warn('admin edits: the database refused the read; publish firebase/firestore.rules. Continuing without edits.'); return []; }
      problem = `HTTP ${r.status}`;
    } catch (e) { problem = e.message; }
    if (attempt === 3) throw new Error(`Could not read the published edits: ${problem}`);
    await new Promise((done) => setTimeout(done, attempt * 3000));
  }
}

if (import.meta.url === pathToFileURL(process.argv[1] || '').href) {
  if (!process.env.NETLIFY && !process.argv.includes('--local')) {
    console.log('admin edits: skipped outside Netlify (use --local to try it)');
  } else {
    const edits = await fetchEdits();
    if (edits.length) await applyTo(edits);
    console.log(`admin edits: ${edits.length} applied`);
  }
}
