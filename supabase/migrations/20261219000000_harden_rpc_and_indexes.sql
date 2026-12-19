-- Revoke direct RPC execution of internal SECURITY DEFINER helpers and triggers.
revoke execute on function public._grant_plan(uuid, text, integer, text) from public, anon, authenticated;
revoke execute on function public.handle_new_user() from public, anon, authenticated;

-- Defense in depth: ensure internal bookkeeping tables have zero direct client grants.
revoke all on public.trial_registry, public.code_attempts, public.ai_usage from public, anon, authenticated;

-- Covering indexes for activation_codes foreign keys.
create index if not exists activation_codes_created_by_idx on public.activation_codes (created_by);
create index if not exists activation_codes_redeemed_by_uid_idx on public.activation_codes (redeemed_by_uid);
