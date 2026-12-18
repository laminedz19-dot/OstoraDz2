-- Draft schema for the academic record adapter. Review before deployment.
-- This draft does not migrate existing records or configure access.
create table public.academic_records (
    user_id text not null,
    collection text not null check (collection in (
        'lesson_notes', 'assessments', 'custom_exercises', 'pedagogical_logs',
        'student_grades', 'timetable_slots', 'attendance_records'
    )),
    document_id text not null,
    data jsonb not null check (jsonb_typeof(data) = 'object'),
    primary key (user_id, collection, document_id)
);
