-- Proposed schema for new educational records.
-- Draft only. Review database access and application integration before deployment.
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
