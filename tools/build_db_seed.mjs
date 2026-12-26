// Prints SQL that copies the JSON programme and university lists into the database.
//   node tools/build_db_seed.mjs > seed.sql     then run seed.sql in the Supabase SQL editor
// Safe to run twice: rows already in the database (and edited there) are left alone.
// Rows that link to daad.de are skipped, because DAAD does not allow storing its data.
import { existsSync, readFileSync } from 'node:fs';

const file = (name) => new URL(`../docs/data/${name}.json`, import.meta.url);
const read = (name) => JSON.parse(readFileSync(file(name), 'utf8'))[name];
const str = (v) => (v == null ? 'null' : `'${String(v).replace(/'/g, "''")}'`);
const isDaad = (o) => /daad\.de/i.test(JSON.stringify(o));

const all = read('programs');
const programs = all.filter((p) => !isDaad(p));
const universities = read('universities');
// Facts checked on an official page (program-details.json) are stored inside the programme as "details".
const details = new Map((existsSync(file('program-details')) ? JSON.parse(readFileSync(file('program-details'), 'utf8')).details : [])
  .filter((d) => !isDaad(d)).map((d) => [d.id, d]));
const programRow = (p) => {
  const d = details.get(p.id);
  const verifiedOn = d?.source && d.lastChecked ? d.lastChecked : null;
  return `(${str(p.id)}, ${str(JSON.stringify(d ? { ...p, details: d } : p))}, true, ${str(d?.source || p.website || null)}, ${str(verifiedOn)})`;
};

console.log(`-- ${programs.length} programmes (${all.length - programs.length} DAAD-linked rows skipped), ${universities.length} universities
begin;
insert into public.universities (id, data) values
${universities.map((u) => `(${str(u.id)}, ${str(JSON.stringify(u))})`).join(',\n')}
on conflict (id) do nothing;
insert into public.programs (id, data, published, source_url, verified_on) values
${programs.map(programRow).join(',\n')}
on conflict (id) do nothing;
commit;`);
