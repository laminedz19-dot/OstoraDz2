-- OstoraDz — Unified Supabase schema (replaces Firebase Auth + Firestore + Firebase AI)
-- Draft migration: review carefully before running against a live Supabase project.
-- All subscription state is written ONLY by SECURITY DEFINER functions.

create extension if not exists pgcrypto with schema extensions;

-- ───────────────────────── helpers ─────────────────────────
create or replace function public.is_admin() returns boolean
language sql stable security definer set search_path = public, auth as $$
  select exists (
    select 1 from auth.users u
    where u.id = (select auth.uid())
      and lower(u.email) = 'laminedz.19@gmail.com'
      and u.email_confirmed_at is not null
  );
$$;

create or replace function public.touch_updated_at() returns trigger
language plpgsql set search_path = public as $$
begin new.updated_at := now(); return new; end $$;

create or replace function public.plan_price(p_plan text) returns integer
language sql immutable set search_path = public as $$
  select case p_plan when 'TERM' then 1200 when 'ANNUAL' then 2500 when 'TENURE_PRO' then 3200 end;
$$;

create or replace function public.plan_days(p_plan text) returns integer
language sql immutable set search_path = public as $$
  select case p_plan when 'TERM' then 120 when 'ANNUAL' then 365 when 'TENURE_PRO' then 365 end;
$$;

-- ───────────────────────── profiles ─────────────────────────
create table public.profiles (
  id                  uuid primary key references auth.users(id) on delete cascade,
  full_name           text not null default 'أستاذ الرياضيات' check (char_length(full_name) between 1 and 100),
  wilaya              text not null default 'الجزائر وسط' check (char_length(wilaya) <= 80),
  school_name         text not null default 'متوسطة نموذجية' check (char_length(school_name) <= 120),
  academic_year       text not null default '2026 / 2027' check (char_length(academic_year) <= 30),
  taught_levels       text[] not null default '{1AM,2AM,3AM,4AM}'
                        check (cardinality(taught_levels) <= 4 and taught_levels <@ array['1AM','2AM','3AM','4AM']),
  completed_resources text[] not null default '{}' check (cardinality(completed_resources) <= 200),
  tenure_checklist    text[] not null default '{}' check (cardinality(tenure_checklist) <= 30),
  subscription_status text not null default 'TRIAL' check (subscription_status in ('FREE','TRIAL','PENDING','ACTIVE')),
  subscription_plan   text not null default 'NONE'  check (subscription_plan in ('NONE','TERM','ANNUAL','TENURE_PRO')),
  activated_code      text not null default '',
  activated_at        timestamptz,
  expires_at          timestamptz,
  trial_started_at    timestamptz not null default now(),
  created_at          timestamptz not null default now(),
  updated_at          timestamptz not null default now()
);
create trigger profiles_touch before update on public.profiles
  for each row execute function public.touch_updated_at();

-- Remembers who already consumed a trial, so deleting the account and
-- signing up again does not restart it.
create table public.trial_registry (
  email      text primary key,
  started_at timestamptz not null default now()
);
alter table public.trial_registry enable row level security;  -- no policies: invisible to clients

create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = public, auth as $$
declare
  v_email text := lower(coalesce(new.email, ''));
  v_start timestamptz := now();
  v_name  text := left(coalesce(nullif(trim(new.raw_user_meta_data->>'full_name'), ''),
                                nullif(trim(new.raw_user_meta_data->>'name'), ''),
                                'أستاذ الرياضيات'), 100);
begin
  if v_email <> '' then
    insert into public.trial_registry(email) values (v_email) on conflict do nothing;
    select started_at into v_start from public.trial_registry where email = v_email;
  end if;
  insert into public.profiles(id, full_name, subscription_status, trial_started_at)
  values (new.id, v_name, 'TRIAL', v_start)
  on conflict (id) do nothing;
  return new;
end $$;

create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

alter table public.profiles enable row level security;
create policy profiles_select on public.profiles for select to authenticated
  using (id = (select auth.uid()) or public.is_admin());
create policy profiles_update on public.profiles for update to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

revoke all on public.profiles from anon, authenticated;
grant select on public.profiles to authenticated;
-- Owners may edit ONLY these columns; subscription columns are untouchable from the client.
grant update (full_name, wilaya, school_name, academic_year, taught_levels,
              completed_resources, tenure_checklist) on public.profiles to authenticated;

create or replace function public.has_pro_access() returns boolean
language sql stable security definer set search_path = public as $$
  select public.is_admin() or coalesce((
    select (p.subscription_status = 'ACTIVE' and (p.expires_at is null or p.expires_at > now()))
        or (p.subscription_status in ('TRIAL','PENDING') and p.trial_started_at + interval '3 days' > now())
    from public.profiles p where p.id = (select auth.uid())
  ), false);
$$;

-- ───────────────────────── unified educational records ─────────────────────────
create table public.education_records (
  id         text primary key,
  user_id    text not null default (auth.uid()::text),
  kind       text not null check (kind in (
    'LessonNote', 'CustomExercise', 'AssessmentDoc', 'PedagogicalLog',
    'StudentGrade', 'TimetableSlot', 'AttendanceRecord'
  )),
  payload    jsonb not null check (jsonb_typeof(payload) = 'object'),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index education_records_user_kind_idx
  on public.education_records (user_id, kind, updated_at desc);

create trigger education_records_touch before update on public.education_records
  for each row execute function public.touch_updated_at();

alter table public.education_records enable row level security;
create policy education_records_select on public.education_records for select to authenticated
  using ((select auth.uid())::text = user_id);
create policy education_records_insert on public.education_records for insert to authenticated
  with check ((select auth.uid())::text = user_id);
create policy education_records_update on public.education_records for update to authenticated
  using ((select auth.uid())::text = user_id)
  with check ((select auth.uid())::text = user_id);
create policy education_records_delete on public.education_records for delete to authenticated
  using ((select auth.uid())::text = user_id);

revoke all on public.education_records from anon, authenticated;
grant select, delete on public.education_records to authenticated;
grant insert (id, user_id, kind, payload) on public.education_records to authenticated;
grant update (kind, payload, updated_at) on public.education_records to authenticated;

-- Server-side equivalent of EducationRecordValidator / legacy Firestore rules.
create or replace function public.validate_education_record() returns trigger
language plpgsql set search_path = public as $$
declare
  d jsonb := new.payload;
  levels constant text[] := array['1AM','2AM','3AM','4AM'];
  terms  constant text[] := array['T1','T2','T3'];
begin
  if char_length(coalesce(new.id, '')) not between 1 and 128 then
    raise exception 'invalid record id';
  end if;
  if octet_length(d::text) > 200000 then
    raise exception 'document too large';
  end if;

  if d ? 'level' and not (d->>'level' = any(levels)) then raise exception 'invalid level'; end if;
  if d ? 'term'  and not (d->>'term'  = any(terms))  then raise exception 'invalid term';  end if;

  case new.kind
  when 'LessonNote' then
    if not (d->>'templateStyle' = any(array['STANDARD','DETAILED','REMEDIATION'])) then raise exception 'invalid templateStyle'; end if;
    if coalesce((d->>'durationMinutes')::int, 0) not between 15 and 240 then raise exception 'invalid durationMinutes'; end if;
    if char_length(coalesce(d->>'resourceTitle','')) not between 1 and 180 then raise exception 'invalid resourceTitle'; end if;
    if char_length(coalesce(d->>'sequenceTitle','')) not between 1 and 150 then raise exception 'invalid sequenceTitle'; end if;
  when 'AssessmentDoc' then
    if not (d->>'docType' = any(array['HOMEWORK','TEST','EXAM','SUPPORT_SERIES'])) then raise exception 'invalid docType'; end if;
    if coalesce((d->>'totalPoints')::int, 0) not between 1 and 40 then raise exception 'invalid totalPoints'; end if;
    if jsonb_typeof(d->'exercises') <> 'array' or jsonb_array_length(d->'exercises') not between 1 and 12 then raise exception 'invalid exercises'; end if;
    if char_length(coalesce(d->>'title','')) not between 1 and 160 then raise exception 'invalid title'; end if;
  when 'CustomExercise' then
    if not (d->>'difficulty' = any(array['EASY','MEDIUM','HARD'])) then raise exception 'invalid difficulty'; end if;
    if coalesce((d->>'points')::int, 0) not between 1 and 20 then raise exception 'invalid points'; end if;
    if char_length(coalesce(d->>'title','')) not between 1 and 120 then raise exception 'invalid title'; end if;
    if char_length(coalesce(d->>'statement','')) not between 1 and 4000 then raise exception 'invalid statement'; end if;
  when 'PedagogicalLog' then
    if not (d->>'activityType' = any(array['LESSON','GUIDED_WORK','TEST','REMEDIATION','DIAGNOSTIC'])) then raise exception 'invalid activityType'; end if;
    if char_length(coalesce(d->>'classGroup','')) not between 1 and 40 then raise exception 'invalid classGroup'; end if;
    if char_length(coalesce(d->>'sessionDate','')) not between 1 and 30 then raise exception 'invalid sessionDate'; end if;
    if char_length(coalesce(d->>'lessonTitle','')) not between 1 and 200 then raise exception 'invalid lessonTitle'; end if;
  when 'StudentGrade' then
    if char_length(coalesce(d->>'classGroup','')) not between 1 and 40 then raise exception 'invalid classGroup'; end if;
    if char_length(coalesce(d->>'studentName','')) not between 1 and 100 then raise exception 'invalid studentName'; end if;
    if coalesce((d->>'continuousEval')::numeric, -1) not between 0 and 20
       or coalesce((d->>'testScore')::numeric, -1) not between 0 and 20
       or coalesce((d->>'examScore')::numeric, -1) not between 0 and 20 then raise exception 'score out of range'; end if;
  when 'TimetableSlot' then
    if coalesce((d->>'dayOfWeek')::int, -1) not between 0 and 4 then raise exception 'invalid dayOfWeek'; end if;
    if char_length(coalesce(d->>'classGroup','')) not between 1 and 40 then raise exception 'invalid classGroup'; end if;
    if char_length(coalesce(d->>'startTime','')) not between 1 and 15
       or char_length(coalesce(d->>'endTime','')) not between 1 and 15 then raise exception 'invalid slot time'; end if;
  when 'AttendanceRecord' then
    if char_length(coalesce(d->>'classGroup','')) not between 1 and 40 then raise exception 'invalid classGroup'; end if;
    if char_length(coalesce(d->>'studentName','')) not between 1 and 100 then raise exception 'invalid studentName'; end if;
    if coalesce((d->>'absencesCount')::int, -1) not between 0 and 60
       or coalesce((d->>'latesCount')::int, -1) not between 0 and 60
       or coalesce((d->>'participationPoints')::int, -1) not between 0 and 20
       or coalesce((d->>'behaviorScore')::int, -1) not between 0 and 20 then raise exception 'counter out of range'; end if;
  end case;
  return new;
end $$;

create trigger education_records_validate before insert or update on public.education_records
  for each row execute function public.validate_education_record();

-- ───────────────────────── payments & activation codes ─────────────────────────
create table public.payment_config (
  id              text primary key default 'payment_config' check (id = 'payment_config'),
  account_holder  text not null default 'إدارة منصة OstoraDz' check (char_length(account_holder) between 1 and 120),
  ccp_account     text not null default 'سيتم إدراج رقم الحساب البريدي قريباً' check (char_length(ccp_account) <= 60),
  baridi_mob_rip  text not null default 'سيتم إدراج رقم بريدي موب قريباً' check (char_length(baridi_mob_rip) <= 60),
  support_contact text not null default 'الدعم الفني — OstoraDz' check (char_length(support_contact) <= 160),
  updated_at      timestamptz not null default now()
);
insert into public.payment_config default values;
create trigger payment_config_touch before update on public.payment_config
  for each row execute function public.touch_updated_at();
alter table public.payment_config enable row level security;
create policy payment_config_read  on public.payment_config for select to authenticated using (true);
create policy payment_config_admin on public.payment_config for update to authenticated
  using (public.is_admin()) with check (public.is_admin());
revoke all on public.payment_config from anon, authenticated;
grant select on public.payment_config to authenticated;
grant update (account_holder, ccp_account, baridi_mob_rip, support_contact) on public.payment_config to authenticated;

create table public.subscription_requests (
  id                   uuid primary key default gen_random_uuid(),
  user_id              uuid not null references auth.users(id) on delete cascade,
  teacher_name         text not null check (char_length(teacher_name) between 1 and 100),
  teacher_email        text not null default '' check (char_length(teacher_email) <= 160),
  plan_id              text not null check (plan_id in ('TERM','ANNUAL','TENURE_PRO')),
  amount_dzd           integer not null,
  payment_method       text not null check (payment_method in ('BARIDIMOB','CCP')),
  receipt_ref          text not null check (char_length(receipt_ref) between 4 and 60),
  receipt_image_base64 text not null default '' check (char_length(receipt_image_base64) <= 160000),
  payer_name           text not null check (char_length(payer_name) between 2 and 100),
  note                 text not null default '' check (char_length(note) <= 400),
  status               text not null default 'PENDING' check (status in ('PENDING','APPROVED','REJECTED')),
  admin_note           text not null default '' check (char_length(admin_note) <= 300),
  created_at           timestamptz not null default now(),
  updated_at           timestamptz not null default now(),
  constraint amount_matches_plan check (amount_dzd = public.plan_price(plan_id))
);
create index on public.subscription_requests (user_id, created_at desc);
create index on public.subscription_requests (status, created_at desc);
create trigger subscription_requests_touch before update on public.subscription_requests
  for each row execute function public.touch_updated_at();
alter table public.subscription_requests enable row level security;
create policy sub_req_select on public.subscription_requests for select to authenticated
  using (user_id = (select auth.uid()) or public.is_admin());
revoke all on public.subscription_requests from anon, authenticated;
grant select on public.subscription_requests to authenticated;   -- writes only through RPCs

create table public.activation_codes (
  code              text primary key check (code ~ '^[A-Z0-9_\-]{6,32}$'),
  plan_id           text not null check (plan_id in ('TERM','ANNUAL','TENURE_PRO')),
  duration_days     integer not null default 365 check (duration_days between 0 and 3650),
  disabled          boolean not null default false,
  redeemed          boolean not null default false,
  redeemed_by_uid   uuid references auth.users(id) on delete set null,
  redeemed_by_name  text not null default '',
  redeemed_by_email text not null default '',
  redeemed_at       timestamptz,
  note              text not null default '' check (char_length(note) <= 200),
  created_by        uuid references auth.users(id) on delete set null,
  created_at        timestamptz not null default now(),
  updated_at        timestamptz not null default now()
);
create trigger activation_codes_touch before update on public.activation_codes
  for each row execute function public.touch_updated_at();
alter table public.activation_codes enable row level security;
create policy codes_admin on public.activation_codes for all to authenticated
  using (public.is_admin()) with check (public.is_admin());
revoke all on public.activation_codes from anon, authenticated;
grant select, delete on public.activation_codes to authenticated;
grant update (disabled, note) on public.activation_codes to authenticated;

create table public.code_attempts (
  id bigint generated always as identity primary key,
  user_id uuid not null,
  at timestamptz not null default now()
);
create index on public.code_attempts (user_id, at desc);
alter table public.code_attempts enable row level security;

-- ───────────────────────── subscription RPCs ─────────────────────────
create or replace function public._grant_plan(p_uid uuid, p_plan text, p_days integer, p_code text)
returns timestamptz language plpgsql security definer set search_path = public as $$
declare
  v_prof public.profiles;
  v_exp  timestamptz;
begin
  select * into v_prof from public.profiles where id = p_uid for update;
  if not found then raise exception 'profile not found'; end if;
  if p_days > 0 then
    v_exp := greatest(now(),
               case when v_prof.subscription_status = 'ACTIVE' then coalesce(v_prof.expires_at, now()) else now() end)
             + make_interval(days => p_days);
  end if;
  update public.profiles set
    subscription_status = 'ACTIVE', subscription_plan = p_plan,
    activated_code = coalesce(p_code, activated_code), activated_at = now(), expires_at = v_exp
  where id = p_uid;
  return v_exp;
end $$;

create or replace function public.submit_subscription_payment(
  p_plan text, p_method text, p_receipt_ref text, p_receipt_image text, p_payer_name text, p_note text
) returns uuid language plpgsql security definer set search_path = public, auth as $$
declare
  v_uid uuid := auth.uid();
  v_id  uuid;
  v_prof public.profiles;
begin
  if v_uid is null then raise exception 'not authenticated'; end if;
  if p_plan not in ('TERM','ANNUAL','TENURE_PRO') then raise exception 'invalid plan'; end if;
  if (select count(*) from public.subscription_requests where user_id = v_uid and status = 'PENDING') >= 3 then
    raise exception 'too many pending requests';
  end if;
  select * into v_prof from public.profiles where id = v_uid for update;
  if not found then raise exception 'profile not found'; end if;

  insert into public.subscription_requests(user_id, teacher_name, teacher_email, plan_id, amount_dzd,
      payment_method, receipt_ref, receipt_image_base64, payer_name, note)
  values (v_uid, v_prof.full_name, left(coalesce(auth.jwt()->>'email',''), 160), p_plan, public.plan_price(p_plan),
      p_method, trim(p_receipt_ref), coalesce(p_receipt_image,''), trim(p_payer_name), left(coalesce(p_note,''), 400))
  returning id into v_id;

  if v_prof.subscription_status <> 'ACTIVE' then
    update public.profiles set subscription_status = 'PENDING', subscription_plan = p_plan where id = v_uid;
  end if;
  return v_id;
end $$;

create or replace function public.review_subscription_request(
  p_id uuid, p_approve boolean, p_note text default '', p_duration_days integer default null
) returns void language plpgsql security definer set search_path = public as $$
declare r public.subscription_requests;
begin
  if not public.is_admin() then raise exception 'admin only'; end if;
  select * into r from public.subscription_requests where id = p_id for update;
  if not found then raise exception 'request not found'; end if;
  if r.status <> 'PENDING' then raise exception 'request already reviewed'; end if;

  update public.subscription_requests
     set status = case when p_approve then 'APPROVED' else 'REJECTED' end,
         admin_note = left(coalesce(p_note,''), 300)
   where id = p_id;

  if p_approve then
    perform public._grant_plan(r.user_id, r.plan_id,
            least(coalesce(p_duration_days, public.plan_days(r.plan_id)), 3650), null);
  else
    -- A rejection only clears PENDING; it never revokes a paid plan.
    update public.profiles set subscription_status = 'TRIAL', subscription_plan = 'NONE'
     where id = r.user_id and subscription_status = 'PENDING';
  end if;
end $$;

create or replace function public.redeem_activation_code(p_code text, p_teacher_name text default '')
returns jsonb language plpgsql security definer set search_path = public, auth as $$
declare
  v_uid  uuid := auth.uid();
  v_code text := upper(trim(coalesce(p_code,'')));
  c public.activation_codes;
  v_exp timestamptz;
  v_fail constant text := 'CODE_INVALID';
begin
  if v_uid is null then raise exception 'not authenticated'; end if;
  if (select count(*) from public.code_attempts where user_id = v_uid and at > now() - interval '1 hour') >= 10 then
    return jsonb_build_object('ok', false, 'error', 'TOO_MANY_ATTEMPTS');
  end if;

  select * into c from public.activation_codes where code = v_code for update;
  if v_code !~ '^[A-Z0-9_\-]{6,32}$' or not found then
    insert into public.code_attempts(user_id) values (v_uid);
    return jsonb_build_object('ok', false, 'error', v_fail);
  end if;
  if c.disabled then return jsonb_build_object('ok', false, 'error', 'CODE_DISABLED'); end if;
  if c.redeemed then return jsonb_build_object('ok', false, 'error', 'CODE_USED'); end if;

  update public.activation_codes set
    redeemed = true, redeemed_by_uid = v_uid,
    redeemed_by_name = left(coalesce(nullif(trim(p_teacher_name),''), 'أستاذ الرياضيات'), 100),
    redeemed_by_email = left(coalesce(auth.jwt()->>'email',''), 160),
    redeemed_at = now()
  where code = v_code;

  v_exp := public._grant_plan(v_uid, c.plan_id, c.duration_days, v_code);
  return jsonb_build_object('ok', true, 'code', v_code, 'plan', c.plan_id,
                            'durationDays', c.duration_days, 'expiresAt', v_exp);
end $$;

create or replace function public.create_activation_codes(
  p_count integer, p_plan text, p_days integer default null, p_note text default ''
) returns setof text language plpgsql security definer set search_path = public, extensions as $$
declare
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v_prefix text; v_code text; v_made int := 0; bytes bytea; i int;
begin
  if not public.is_admin() then raise exception 'admin only'; end if;
  if p_count not between 1 and 200 then raise exception 'count must be 1..200'; end if;
  if p_plan not in ('TERM','ANNUAL','TENURE_PRO') then raise exception 'invalid plan'; end if;
  v_prefix := 'OST-' || case p_plan when 'TERM' then 'TRM' when 'ANNUAL' then 'ANN' else 'TNR' end;
  while v_made < p_count loop
    bytes := gen_random_bytes(10); v_code := v_prefix || '-';
    for i in 0..9 loop v_code := v_code || substr(alphabet, (get_byte(bytes, i) % 32) + 1, 1); end loop;
    begin
      insert into public.activation_codes(code, plan_id, duration_days, note, created_by)
      values (v_code, p_plan, least(coalesce(p_days, public.plan_days(p_plan)), 3650), left(coalesce(p_note,''), 200), auth.uid());
      v_made := v_made + 1; return next v_code;
    exception when unique_violation then null;
    end;
  end loop;
end $$;

create or replace function public.admin_update_teacher_subscription(
  p_target uuid, p_active boolean, p_plan text default 'NONE', p_days integer default 0
) returns void language plpgsql security definer set search_path = public as $$
begin
  if not public.is_admin() then raise exception 'admin only'; end if;
  if not exists (select 1 from public.profiles where id = p_target) then raise exception 'profile not found'; end if;
  if p_active then
    if p_plan not in ('TERM','ANNUAL','TENURE_PRO') then raise exception 'invalid plan'; end if;
    update public.profiles set subscription_status = 'ACTIVE', subscription_plan = p_plan,
           activated_at = now(),
           expires_at = case when p_days > 0 then now() + make_interval(days => least(p_days, 3650)) end
     where id = p_target;
  else
    update public.profiles set subscription_status = 'FREE', subscription_plan = 'NONE', expires_at = null
     where id = p_target;
  end if;
end $$;

-- ───────────────────────── AI quota (used by the gemini-proxy Edge Function) ─────────────────────────
create table public.ai_usage (
  user_id uuid not null references auth.users(id) on delete cascade,
  day     date not null default current_date,
  count   integer not null default 0,
  primary key (user_id, day)
);
alter table public.ai_usage enable row level security;

create or replace function public.consume_ai_quota(p_limit integer default 60) returns text
language plpgsql security definer set search_path = public as $$
declare v_uid uuid := auth.uid(); v_n int;
begin
  if v_uid is null then return 'NO_ACCESS'; end if;
  if not public.has_pro_access() then return 'NO_ACCESS'; end if;
  insert into public.ai_usage(user_id, day, count) values (v_uid, current_date, 1)
  on conflict (user_id, day) do update set count = public.ai_usage.count + 1
  returning count into v_n;
  if v_n > p_limit then return 'QUOTA'; end if;
  return 'OK';
end $$;

-- ───────────────────────── function privileges ─────────────────────────
revoke execute on all functions in schema public from public, anon;
grant execute on function
  public.is_admin(), public.has_pro_access(), public.submit_subscription_payment(text,text,text,text,text,text),
  public.review_subscription_request(uuid,boolean,text,integer), public.redeem_activation_code(text,text),
  public.create_activation_codes(integer,text,integer,text),
  public.admin_update_teacher_subscription(uuid,boolean,text,integer), public.consume_ai_quota(integer)
to authenticated;

-- Realtime (RLS still applies to each subscriber)
do $$ begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table public.profiles, public.education_records,
      public.subscription_requests, public.payment_config;
  end if;
end $$;
