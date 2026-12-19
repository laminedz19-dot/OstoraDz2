\set ON_ERROR_STOP on
\set QUIET on
create or replace function t_login(p_email text) returns void language plpgsql as $$
declare v uuid; begin
  select id into v from auth.users where email = p_email;
  perform set_config('request.jwt.claim.sub', v::text, false);
  perform set_config('request.jwt.claim.email', p_email, false);
end $$;
create or replace function t_expect_fail(p_sql text, p_label text) returns void language plpgsql as $$
begin
  begin execute p_sql; exception when others then raise notice 'PASS  %  (%)', p_label, left(sqlerrm, 60); return; end;
  raise exception 'FAIL  % — statement succeeded but must be denied', p_label;
end $$;
create or replace function t_assert(p_cond boolean, p_label text) returns void language plpgsql as $$
begin if p_cond then raise notice 'PASS  %', p_label; else raise exception 'FAIL  %', p_label; end if; end $$;

insert into auth.users(email, email_confirmed_at, raw_user_meta_data) values
 ('laminedz.19@gmail.com', now(), '{"name":"Admin"}'),
 ('alice@example.com', now(), '{"full_name":"Alice"}'),
 ('bob@example.com', now(), '{}');

select t_assert((select count(*) from profiles) = 3, 'profile auto-created for each new user');

-- ── Alice ──
select t_login('alice@example.com');
set role authenticated;
select t_assert((select count(*) from profiles) = 1, 'user sees only own profile');
select t_assert((select subscription_status from profiles) = 'TRIAL', 'new profile starts in TRIAL');
select t_expect_fail($$update profiles set subscription_status='ACTIVE'$$, 'cannot self-activate');
select t_expect_fail($$update profiles set subscription_plan='ANNUAL'$$, 'cannot set plan');
select t_expect_fail($$update profiles set trial_started_at=now()$$, 'cannot reset trial clock');
select t_expect_fail($$insert into profiles(id) values (gen_random_uuid())$$, 'cannot insert profiles');
select t_expect_fail($$delete from profiles$$, 'cannot delete profile');
update profiles set school_name = 'CEM Test', taught_levels = '{4AM}';
select t_assert((select school_name from profiles) = 'CEM Test', 'owner can edit header fields');
select t_expect_fail($$update profiles set taught_levels='{9AM}'$$, 'invalid level rejected');

-- education_records
insert into education_records(id, kind, payload)
  values ('grade-1', 'StudentGrade', '{"studentName":"Ali","classGroup":"4M1","level":"4AM","term":"T1","continuousEval":15,"testScore":12,"examScore":14}');
select t_expect_fail($$insert into education_records(id, kind, payload) values ('grade-bad','StudentGrade','{"studentName":"X","classGroup":"4M1","level":"4AM","term":"T1","continuousEval":25,"testScore":1,"examScore":1}')$$, 'score > 20 rejected');
select t_expect_fail($$insert into education_records(id, user_id, kind, payload) values ('grade-forged', gen_random_uuid()::text, 'StudentGrade', '{"studentName":"X","classGroup":"4M1","level":"4AM","term":"T1","continuousEval":1,"testScore":1,"examScore":1}')$$, 'cannot write for another user');
select t_expect_fail($$insert into education_records(id, kind, payload) values ('slot-bad', 'TimetableSlot', '{"dayOfWeek":6,"classGroup":"4M1","startTime":"08:00","endTime":"09:00","level":"4AM"}')$$, 'dayOfWeek 6 rejected');
insert into education_records(id, kind, payload)
  values ('note-1', 'LessonNote', '{"level":"1AM","term":"T2","templateStyle":"STANDARD","durationMinutes":55,"resourceTitle":"R","sequenceTitle":"S"}');
select t_expect_fail($$update education_records set user_id = gen_random_uuid()::text$$, 'user_id is immutable');

-- payments
select t_expect_fail($$insert into subscription_requests(user_id,teacher_name,plan_id,amount_dzd,payment_method,receipt_ref,payer_name) values (auth.uid(),'A','TENURE_PRO',1200,'CCP','12345','Alice')$$, 'direct insert of request denied');
select submit_subscription_payment('ANNUAL','CCP','REF12345', '', 'Alice Payer', '');
select t_assert((select amount_dzd from subscription_requests) = 2500, 'amount fixed server-side by plan');
select t_assert((select subscription_status from profiles) = 'PENDING', 'profile moves to PENDING');
select t_expect_fail($$select submit_subscription_payment('GOLD','CCP','REF12345','','Alice','')$$, 'invalid plan rejected');
select t_expect_fail($$select review_subscription_request((select id from subscription_requests),true)$$, 'user cannot approve own request');
select t_assert((select count(*) from activation_codes) = 0, 'user sees no activation codes');
select t_expect_fail($$select create_activation_codes(1,'ANNUAL')$$, 'user cannot create codes');
select t_expect_fail($$select admin_update_teacher_subscription(auth.uid(), true, 'ANNUAL', 365)$$, 'user cannot call admin RPC');
select t_assert(consume_ai_quota(2) = 'OK', 'AI quota ok (trial user has access)');
select t_assert(consume_ai_quota(2) = 'OK', 'AI quota 2nd call');
select t_assert(consume_ai_quota(2) = 'QUOTA', 'AI quota enforced');
reset role;

-- ── Bob: isolation ──
select t_login('bob@example.com');
set role authenticated;
select t_assert((select count(*) from education_records) = 0, 'Bob cannot read Alice''s education_records');
select t_assert((select count(*) from subscription_requests) = 0, 'Bob cannot read Alice''s payment requests');
update education_records set payload = '{}';   -- affects 0 rows under RLS
reset role;
select t_assert((select count(*) from education_records) = 2, 'Bob''s update did not touch Alice''s rows');

-- ── Admin ──
select t_login('laminedz.19@gmail.com');
set role authenticated;
select t_assert((select count(*) from profiles) = 3, 'admin reads all profiles');
select t_assert((select count(*) from subscription_requests) = 1, 'admin reads all requests');
create temp table codes as select create_activation_codes(3, 'TERM', null, 'batch') as code;
grant all on codes to authenticated;
select t_assert((select count(*) from codes) = 3, 'admin generates codes');
select t_assert((select bool_and(code ~ '^OST-TRM-[A-Z2-9]{10}$') from codes), 'code format OST-TRM-XXXXXXXXXX');
select review_subscription_request((select id from subscription_requests), true, 'ok');
select t_expect_fail($$select review_subscription_request((select id from subscription_requests), false)$$, 'cannot review twice');
update payment_config set ccp_account = '0012345 67';
select t_assert((select ccp_account from payment_config) = '0012345 67', 'admin edits payment config');
reset role;

-- ── Alice after approval ──
select t_login('alice@example.com');
set role authenticated;
select t_assert((select subscription_status from profiles) = 'ACTIVE', 'approval activates profile');
select t_assert((select expires_at from profiles) between now() + interval '364 days' and now() + interval '366 days', 'ANNUAL expires in ~365 days');
update payment_config set ccp_account='evil';
select t_assert((select ccp_account from payment_config) = '0012345 67', 'user cannot edit payment config');

-- redeem: stacking, reuse, brute force
select t_assert((select redeem_activation_code((select code from codes limit 1), 'Alice')->>'ok')::boolean, 'valid code redeems');
select t_assert((select expires_at from profiles) > now() + interval '480 days', 'redeemed days stack on active subscription');
select t_assert((select redeem_activation_code((select code from codes limit 1), 'Alice')->>'error') = 'CODE_USED', 'code cannot be reused');
select redeem_activation_code('BAD-CODE-1','x'); select redeem_activation_code('BAD-CODE-2','x'); select redeem_activation_code('BAD-CODE-3','x');
select redeem_activation_code('BAD-CODE-4','x'); select redeem_activation_code('BAD-CODE-5','x'); select redeem_activation_code('BAD-CODE-6','x');
select redeem_activation_code('BAD-CODE-7','x'); select redeem_activation_code('BAD-CODE-8','x'); select redeem_activation_code('BAD-CODE-9','x');
select redeem_activation_code('BAD-CODE-10','x');
select t_assert((select redeem_activation_code((select code from codes offset 1 limit 1),'Alice')->>'error') = 'TOO_MANY_ATTEMPTS', 'brute force throttled after 10 failures');
reset role;

-- ── Trial cannot be restarted by re-registering ──
delete from auth.users where email = 'bob@example.com';
update trial_registry set started_at = now() - interval '10 days' where email = 'bob@example.com';
insert into auth.users(email, email_confirmed_at) values ('bob@example.com', now());
select t_assert((select trial_started_at from profiles p join auth.users u on u.id=p.id where u.email='bob@example.com') < now() - interval '9 days', 'new account keeps the original trial start');

-- ── Reject never revokes an ACTIVE plan; reject restores TRIAL from PENDING ──
select t_login('bob@example.com');
set role authenticated;
select submit_subscription_payment('TERM','BARIDIMOB','BRD-0001','','Bob Payer','');
reset role;
select id as bobreq from subscription_requests where user_id = (select id from auth.users where email='bob@example.com') \gset
select t_login('laminedz.19@gmail.com');
set role authenticated;
select review_subscription_request(:'bobreq'::uuid, false, 'blurry');
reset role;
select t_assert((select subscription_status from profiles p join auth.users u on u.id=p.id where u.email='bob@example.com') = 'TRIAL', 'rejection returns PENDING → TRIAL');

-- ── anon ──
set role anon;
select t_expect_fail($$select * from profiles$$, 'anon cannot read profiles');
select t_expect_fail($$select * from education_records$$, 'anon cannot read education_records');
select t_expect_fail($$select * from payment_config$$, 'anon cannot read payment config');
reset role;
\echo ALL TESTS PASSED
