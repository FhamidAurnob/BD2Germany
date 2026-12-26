-- BD2Germany database (Supabase / Postgres).
-- Every table has row level security: a request can only touch rows a policy below allows.
-- Public:   published programmes and universities (read only).
-- Student:  only their own synced data, settings and correction reports.
-- Admin:    people listed in public.admins, which can only be changed from the Supabase dashboard.

-- ---------------------------------------------------------------- admins
create table public.admins (
  user_id uuid primary key references auth.users (id) on delete cascade,
  added_at timestamptz not null default now()
);
alter table public.admins enable row level security;

-- security definer so policies can ask "is this an admin?" without exposing the list.
create function public.is_admin() returns boolean
language sql stable security definer set search_path = ''
as $$ select exists (select 1 from public.admins where user_id = (select auth.uid())) $$;
revoke all on function public.is_admin() from public;
grant execute on function public.is_admin() to anon, authenticated;

-- ---------------------------------------------------------------- catalogue
-- "data" holds the same object as one entry in programs.json / universities.json, so the
-- website and the app keep reading the format they already know.
create table public.universities (
  id text primary key check (id ~ '^[a-z0-9][a-z0-9-]*$'),
  data jsonb not null check (data ->> 'id' = id and data ->> 'name' <> ''),
  name text generated always as (data ->> 'name') stored,
  updated_at timestamptz not null default now()
);

create table public.programs (
  id text primary key check (id ~ '^[a-z0-9][a-z0-9-]*$'),
  data jsonb not null check (data ->> 'id' = id and data ->> 'name' <> ''),
  name text generated always as (data ->> 'name') stored,
  university text generated always as (data ->> 'university') stored,
  field text generated always as (data ->> 'field') stored,
  degree text generated always as (data ->> 'degree') stored,
  published boolean not null default false,
  -- Verification: which official page was used, when, and by whom.
  source_url text check (source_url ~ '^https?://'),
  verified_on date,
  verified_by uuid references auth.users (id) on delete set null,
  updated_at timestamptz not null default now(),
  constraint verified_needs_source check (verified_on is null or source_url is not null),
  -- DAAD refused storage and redistribution of its programme data (2026-12-14).
  constraint no_daad_data check (data::text !~* 'daad\.de' and coalesce(source_url, '') !~* 'daad\.de')
);
create index programs_field on public.programs (field);

-- Changing a programme's details makes the old check worthless, so it has to be verified again.
create function public.programs_before_update() returns trigger
language plpgsql set search_path = ''
as $$
begin
  new.updated_at := now();
  if (new.data is distinct from old.data or new.source_url is distinct from old.source_url)
     and new.verified_on is not distinct from old.verified_on then
    new.verified_on := null;
  end if;
  if new.verified_on is null then
    new.verified_by := null;
  elsif new.verified_on is distinct from old.verified_on then
    new.verified_by := (select auth.uid());
  end if;
  return new;
end $$;
create trigger programs_before_update before update on public.programs
  for each row execute function public.programs_before_update();

-- Who changed what, kept for undoing mistakes.
create table public.program_history (
  id bigint generated always as identity primary key,
  program_id text not null,
  action text not null,
  old_row jsonb not null,
  changed_by uuid references auth.users (id) on delete set null,
  changed_at timestamptz not null default now()
);
create function public.programs_log() returns trigger
language plpgsql security definer set search_path = ''
as $$
begin
  insert into public.program_history (program_id, action, old_row, changed_by)
  values (old.id, lower(tg_op), to_jsonb(old), (select auth.uid()));
  return null;
end $$;
revoke all on function public.programs_log() from public;
create trigger programs_log after update or delete on public.programs
  for each row execute function public.programs_log();

-- ---------------------------------------------------------------- students
-- One row per thing the website already keeps in the browser. Only these keys can be synced.
create table public.user_data (
  user_id uuid not null default auth.uid() references auth.users (id) on delete cascade,
  key text not null check (key in ('saved', 'apps', 'checklist', 'profile')),
  value jsonb not null check (pg_column_size(value) < 200000),
  updated_at timestamptz not null default now(),
  primary key (user_id, key)
);

-- Emails are off until the student turns them on.
create table public.user_settings (
  user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  email_reminders boolean not null default false,
  remind_days_before int[] not null default '{30,7,1}' check (cardinality(remind_days_before) between 1 and 5),
  updated_at timestamptz not null default now()
);

create table public.corrections (
  id bigint generated always as identity primary key,
  program_id text not null references public.programs (id) on delete cascade,
  user_id uuid default auth.uid() references auth.users (id) on delete set null,
  message text not null check (char_length(message) between 5 and 2000),
  source_url text check (source_url ~ '^https?://' and char_length(source_url) < 500),
  status text not null default 'open' check (status in ('open', 'accepted', 'rejected')),
  created_at timestamptz not null default now()
);

-- A student can erase their account; synced data and settings go with it.
create function public.delete_my_account() returns void
language sql security definer set search_path = ''
as $$ delete from auth.users where id = (select auth.uid()) $$;
revoke all on function public.delete_my_account() from public;
grant execute on function public.delete_my_account() to authenticated;

-- ---------------------------------------------------------------- access rules
alter table public.universities enable row level security;
alter table public.programs enable row level security;
alter table public.program_history enable row level security;
alter table public.user_data enable row level security;
alter table public.user_settings enable row level security;
alter table public.corrections enable row level security;

-- Start from nothing, then allow exactly what is needed.
revoke all on public.admins, public.universities, public.programs, public.program_history,
  public.user_data, public.user_settings, public.corrections from anon, authenticated;
grant select on public.universities, public.programs to anon, authenticated;
grant insert, update, delete on public.universities, public.programs to authenticated;
grant select on public.program_history to authenticated;
grant select, insert, update, delete on public.user_data, public.user_settings to authenticated;
grant select, delete on public.corrections to authenticated;
grant insert (program_id, message, source_url) on public.corrections to authenticated;
grant update (status) on public.corrections to authenticated;

create policy "anyone reads universities" on public.universities for select using (true);
create policy "admins add universities" on public.universities for insert to authenticated with check ((select public.is_admin()));
create policy "admins edit universities" on public.universities for update to authenticated using ((select public.is_admin()));
create policy "admins delete universities" on public.universities for delete to authenticated using ((select public.is_admin()));

create policy "anyone reads published programs" on public.programs for select using (published or (select public.is_admin()));
create policy "admins add programs" on public.programs for insert to authenticated with check ((select public.is_admin()));
create policy "admins edit programs" on public.programs for update to authenticated using ((select public.is_admin()));
create policy "admins delete programs" on public.programs for delete to authenticated using ((select public.is_admin()));

create policy "admins read history" on public.program_history for select to authenticated using ((select public.is_admin()));

create policy "own data" on public.user_data for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "own settings" on public.user_settings for all to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

create policy "students report corrections" on public.corrections for insert to authenticated with check (user_id = (select auth.uid()));
create policy "own or admin reads corrections" on public.corrections for select to authenticated
  using (user_id = (select auth.uid()) or (select public.is_admin()));
create policy "admins resolve corrections" on public.corrections for update to authenticated using ((select public.is_admin()));
create policy "admins delete corrections" on public.corrections for delete to authenticated using ((select public.is_admin()));
