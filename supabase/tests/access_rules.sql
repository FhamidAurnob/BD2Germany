-- Checks the access rules in a throwaway Postgres (never run this on the real project).
--   createdb t && psql -d t -v ON_ERROR_STOP=1 -f supabase/tests/access_rules.sql
-- It stubs the parts Supabase provides, applies the migration, then acts as each kind of visitor.
\set QUIET on
do $$ begin
  if not exists (select from pg_roles where rolname = 'anon') then create role anon; end if;
  if not exists (select from pg_roles where rolname = 'authenticated') then create role authenticated; end if;
end $$;
create schema auth;
create table auth.users (id uuid primary key);
create function auth.uid() returns uuid language sql stable as $$ select nullif(current_setting('test.uid', true), '')::uuid $$;
grant usage on schema auth, public to anon, authenticated;
\ir ../migrations/0001_init.sql

-- Runs a statement and fails unless it is refused or touches no rows.
create function public.must_fail(q text) returns void language plpgsql as $$
declare n int;
begin
  begin
    execute q; get diagnostics n = row_count;
  exception when others then return;
  end;
  if n > 0 then raise exception 'should have been refused: %', q; end if;
end $$;
create function public.must_count(expected int, q text) returns void language plpgsql as $$
declare n int;
begin
  execute 'select count(*) from (' || q || ') s' into n;
  if n <> expected then raise exception 'expected % rows, got %: %', expected, n, q; end if;
end $$;

\set alice '''00000000-0000-0000-0000-00000000000a'''
\set bob '''00000000-0000-0000-0000-00000000000b'''
\set boss '''00000000-0000-0000-0000-00000000000c'''
insert into auth.users values (:alice), (:bob), (:boss);
insert into public.admins (user_id) values (:boss);
insert into public.programs (id, data, published, source_url, verified_on) values
  ('p1', '{"id":"p1","name":"One"}', true, 'https://uni.de', '2026-12-01'),
  ('p2', '{"id":"p2","name":"Draft"}', false, null, null);

-- Visitor without an account
set role anon;
select must_count(1, 'select * from programs');
select must_fail('insert into programs (id, data) values (''x'', ''{"id":"x","name":"X"}'')');
select must_fail('update programs set published = false');
select must_fail('select * from user_data');
select must_fail('select * from admins');
select must_fail('insert into corrections (program_id, message) values (''p1'', ''spam spam'')');
select must_fail('select delete_my_account()');

-- Alice, a student
set role authenticated;
set test.uid = :alice;
insert into user_data (key, value) values ('saved', '["p1"]');
insert into user_settings default values;
insert into corrections (program_id, message) values ('p1', 'Deadline is wrong');
select must_count(1, 'select * from user_data');
select must_fail('insert into user_data (user_id, key, value) values (''00000000-0000-0000-0000-00000000000b'', ''saved'', ''[]'')');
select must_fail('insert into user_data (key, value) values (''anything'', ''[]'')');
select must_fail('insert into admins (user_id) values (''00000000-0000-0000-0000-00000000000a'')');
select must_fail('update programs set published = false');
select must_fail('delete from programs');
select must_fail('update corrections set status = ''accepted''');
select must_fail('select * from program_history');

-- Bob must not see or change anything of Alice's
set test.uid = :bob;
select must_count(0, 'select * from user_data');
select must_count(0, 'select * from user_settings');
select must_count(0, 'select * from corrections');
select must_fail('update user_data set value = ''[]''');
select must_fail('delete from user_data');

-- Admin: manages programmes, but does not see students' data
set test.uid = :boss;
select must_count(2, 'select * from programs');
select must_count(1, 'select * from corrections');
select must_count(0, 'select * from user_data');
update programs set data = data || '{"ieltsMin":6.5}' where id = 'p1';
select must_count(1, 'select * from programs where id = ''p1'' and verified_on is null');
update programs set verified_on = '2026-12-26' where id = 'p1';
select must_count(1, 'select * from programs where id = ''p1'' and verified_by = auth.uid()');
select must_count(2, 'select * from program_history');
select must_fail('update programs set verified_on = ''2026-12-26'' where id = ''p2''');
select must_fail('update programs set source_url = ''https://www2.daad.de/x'' where id = ''p1''');

-- Alice deletes her account: her data goes, her correction stays without her name
set test.uid = :alice;
select delete_my_account();
reset role;
select must_count(0, 'select * from user_data');
select must_count(0, 'select * from user_settings');
select must_count(1, 'select * from corrections where user_id is null');
select must_count(2, 'select * from auth.users');
\echo access rules: all checks passed
