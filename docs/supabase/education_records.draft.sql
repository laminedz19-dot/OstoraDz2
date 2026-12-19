-- Proposed schema for new educational records.
-- Draft only. Review database access, Auth/JWT integration, and RLS policies before deployment.
-- DO NOT deploy to production without enabling Row Level Security (RLS).
create table public.education_records (
    id text primary key,
    user_id text not null,
    kind text not null check (kind in (
        'LessonNote', 'CustomExercise', 'AssessmentDoc', 'PedagogicalLog',
        'StudentGrade', 'TimetableSlot', 'AttendanceRecord'
    )),
    payload jsonb not null check (jsonb_typeof(payload) = 'object'),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create index education_records_user_kind_idx
    on public.education_records (user_id, kind);

-- Specialist review required before enabling in production:
-- 1. Enable RLS on public.education_records:
--      alter table public.education_records enable row level security;
-- 2. Once Supabase Auth (or a verified JWT carrying sub = user_id) is active, add policies:
--      create policy "education_records_owner_select" on public.education_records
--          for select to authenticated using ((select auth.uid())::text = user_id);
--      create policy "education_records_owner_insert" on public.education_records
--          for insert to authenticated with check ((select auth.uid())::text = user_id);
--      create policy "education_records_owner_update" on public.education_records
--          for update to authenticated
--          using ((select auth.uid())::text = user_id)
--          with check ((select auth.uid())::text = user_id);
--      create policy "education_records_owner_delete" on public.education_records
--          for delete to authenticated using ((select auth.uid())::text = user_id);
