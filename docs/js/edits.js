// Admin edits: checking them, and laying them over programs.json and program-details.json.
// Used by the admin page and by the Netlify build (tools/apply_admin_edits.mjs). No page code here.
//
// One edit = { id, data, details, hidden }
//   data     the full programs.json entry when its basics were changed or it is new, otherwise null
//   details  the full program-details.json entry when checked facts were entered, otherwise null
//   hidden   true to leave the programme out of the website and the app

const text = (v) => typeof v === 'string' && v.trim() !== '';
const url = (v) => typeof v === 'string' && /^https?:\/\/[^\s/]+\.[^\s]+$/i.test(v);
const whole = (v) => Number.isInteger(v) && v >= 0;
const numberOrNull = (v) => v == null || (typeof v === 'number' && Number.isFinite(v) && v >= 0);
const date = (v) => /^\d{4}-\d{2}-\d{2}$/.test(v || '') && !Number.isNaN(Date.parse(v));
const monthDay = (v) => /^\d{2}-\d{2}$/.test(v || '') && !Number.isNaN(Date.parse(`2024-${v}`)) && new Date(`2024-${v}`).toISOString().slice(5, 10) === v;
const SEMESTERS = ['Winter', 'Summer'];

/** An empty entry with every field the Android app needs to read it. */
export const BLANK_PROGRAM = {
  id: '', university: '', city: '', state: '', uniType: 'University', name: '', degree: 'Master', field: '', language: 'English',
  intakes: ['Winter'], winterDeadline: null, summerDeadline: null, ieltsMin: null, germanLevel: null, competitiveGrade: null,
  uniAssist: false, tuitionPerSemester: 0, semesterContribution: 0, durationSemesters: 4, ects: 0, requirements: '', website: '', lastChecked: null,
};

/** Problems with an edit, in words an admin can act on. Empty when it is safe to publish. */
export function problems(edit) {
  const out = [];
  const need = (ok, message) => { if (!ok) out.push(message); };
  need(/^[a-z0-9][a-z0-9-]*$/.test(edit.id || '') && edit.id !== 'subjects', 'The id may use only small letters, numbers and hyphens');
  const { data: p, details: d } = edit;
  if (p) {
    need(p.id === edit.id, 'The programme id does not match');
    for (const [k, label] of [['name', 'name'], ['university', 'university'], ['city', 'city'], ['field', 'subject'], ['language', 'language'], ['uniType', 'university type']]) need(text(p[k]), `Fill in the ${label}`);
    need(typeof p.state === 'string' && typeof p.requirements === 'string', 'State and requirements must be text');
    need(['Bachelor', 'Master'].includes(p.degree), 'Choose Bachelor or Master');
    need(Array.isArray(p.intakes) && p.intakes.length && p.intakes.every((x) => SEMESTERS.includes(x)), 'Choose at least one intake');
    need(url(p.website), 'The website must be a full link starting with https://');
    need(whole(p.durationSemesters) && whole(p.ects) && whole(p.tuitionPerSemester) && whole(p.semesterContribution), 'Duration, ECTS and fees must be whole numbers');
    need(typeof p.uniAssist === 'boolean', 'uni-assist must be yes or no');
  }
  if (d) {
    need(d.id === edit.id, 'The checked facts belong to another programme');
    need(url(d.source), 'Checked facts need a link to the official page');
    need(date(d.lastChecked), 'Checked facts need the date they were checked');
    need([null, undefined, 'uni-assist', 'direct', 'vpd'].includes(d.applyVia), 'Choose how to apply');
    need(['ieltsMin', 'toeflMin', 'minGermanGrade', 'tuitionPerSemester', 'tuitionMin', 'semesterContribution', 'applicationFee'].every((k) => numberOrNull(d[k])), 'Scores and fees must be numbers, or empty when unknown');
    need(d.ieltsMin == null || d.ieltsMin <= 9, 'IELTS goes up to 9');
    need(d.minGermanGrade == null || (d.minGermanGrade >= 1 && d.minGermanGrade <= 4), 'The German grade is between 1.0 and 4.0');
    need(Array.isArray(d.deadlines) && d.deadlines.every((x) => SEMESTERS.includes(x.semester) && monthDay(x.closes) && (x.opens == null || monthDay(x.opens))
      && [null, undefined, 'uni-assist', 'direct', 'vpd'].includes(x.via) && (x.year == null || (Number.isInteger(x.year) && x.year > 2020 && x.year < 2100))), 'Each deadline needs a semester and a real closing date');
    need(Array.isArray(d.ectsRequired) && d.ectsRequired.every((x) => text(x.area) && typeof x.group === 'string' && typeof x.ects === 'number' && x.ects > 0), 'Each ECTS line needs a number and a subject area');
  }
  return out;
}

/** Returns new lists with the edits laid on top. Throws on an invalid edit, so bad data never goes out. */
export function applyEdits(programs, details, edits) {
  const p = new Map(programs.map((x) => [x.id, x]));
  const d = new Map(details.map((x) => [x.id, x]));
  for (const e of edits) {
    const wrong = problems(e);
    if (wrong.length) throw new Error(`${e.id}: ${wrong.join('; ')}`);
    if (e.hidden) { p.delete(e.id); d.delete(e.id); continue; }
    if (e.data) p.set(e.id, e.data);
    if (e.details && p.has(e.id)) d.set(e.id, e.details);
  }
  return { programs: [...p.values()], details: [...d.values()] };
}
