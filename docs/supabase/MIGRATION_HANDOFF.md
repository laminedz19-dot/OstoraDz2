# Supabase Migration Status & Specialist Handoff

> **Status:** Partial migration (educational records data layer only). The app **still depends on Firebase** for Authentication, Profiles/Subscriptions, and AI/App Check.

## 1. What Was Migrated to Supabase (`education_records`)

All seven educational record types are routed through the Supabase data layer (`EducationRecordsRepository` + `SupabaseEducationRecords` + `EducationRecordRow` + `EducationRecordJson` + `EducationRecordValidator`):

- `LessonNote` (مذكرات الدروس)
- `CustomExercise` (بنك التمارين المخصصة)
- `AssessmentDoc` (الفروض والاختبارات)
- `PedagogicalLog` (دفتر النصوص اليومي)
- `StudentGrade` (دفتر التنقيط، بما فيها الحفظ الجماعي `saveStudentGradesBatch`)
- `TimetableSlot` (جدول التوقيت الأسبوعي)
- `AttendanceRecord` (دفتر الغيابات والمشاركة)

### Behavior Preserved
- Client-side validation, field trimming, max lengths, and numeric clamping (`EducationRecordValidator`) match the previous Firestore rules/repository guards.
- List sorting matches prior UI expectations (`updatedAt`/`createdAt` descending for notes/assessments/exercises, `sessionDate` descending for logs, `(classGroup, studentName)` for grades/attendance, `(dayOfWeek, startTime)` for timetable slots).
- Reactive UI updates are preserved by refreshing per-`(userId, kind)` `StateFlow` caches after `save`, `saveBatch`, and `delete` (with optimistic fallback if post-write refresh fails).
- Unconfigured environments (`SUPABASE_URL=not-configured` or `SUPABASE_ANON_KEY=not-configured`) fail writes gracefully instead of crashing at app startup.

## 2. What Still Depends on Firebase (Kept Intentionally)

Firebase dependencies in `gradle/libs.versions.toml` and `app/build.gradle.kts` must **not** be removed yet because the following subsystems still use Firebase:

1. **Authentication (`AuthManager.kt`, `MainActivity.kt`):**
   - Uses `Firebase.auth` + Credential Manager Google Sign-In (`GoogleAuthProvider`).
2. **Teacher Profile, Payments, Subscriptions & Activation Codes (`OstoraRepository.kt`):**
   - `TeacherProfile`, `PaymentConfig`, `SubscriptionRequest`, and `ActivationCode` still read/write Cloud Firestore (`users`, `app_settings/payment_config`, `subscription_requests`, `activation_codes`).
3. **Pedagogical AI & App Check (`PedagogicalAiService.kt`, `AppCheckInit.kt`):**
   - Uses `com.google.firebase.ai` and `firebase-appcheck`.

## 3. Items Requiring a Supabase / Security Specialist

1. **Authentication & JWT Session Integration (Critical):**
   - `SupabaseClientProvider` currently installs only `Postgrest` with `SUPABASE_ANON_KEY`.
   - `OstoraRepository` passes the Firebase `uid` string into `education_records.user_id`.
   - Before production use, either migrate Google Sign-In to Supabase Auth (`io.github.jan-tennert.supabase:auth-kt`) so PostgREST receives a Supabase `authenticated` JWT, or bridge Firebase Auth via a verified JWT strategy.
2. **Row Level Security (RLS) & Table Privileges (Critical):**
   - `docs/supabase/education_records.draft.sql` is a **draft schema** and has **not** been deployed.
   - Do **not** deploy `public.education_records` without enabling RLS and adding `to authenticated` ownership policies (`(select auth.uid())::text = user_id` or `uuid = auth.uid()`).
   - Never embed `service_role` or `sb_secret_*` keys in `.env` or the Android app; use only the public `anon` / publishable key in `SUPABASE_ANON_KEY`.
3. **Schema Strategy Reconciliation:**
   - Note that the repository root also contains an unapplied patch (`OstoraDz2-supabase-backend.patch`) with a 7-table schema (`lesson_notes`, `assessments`, etc.), `profiles`, subscription RPCs, and a `gemini-proxy` Edge Function. Reconcile whether production will use `education_records` (PR #3) or the multi-table schema before applying SQL migrations.
4. **Realtime Listeners (Optional Enhancement):**
   - Currently `EducationRecordsRepository` refreshes on subscription start, explicit `refreshEducationRecords()`, and after local `save`/`delete` mutations. If multi-device live sync is needed, add Supabase Realtime (`realtime-kt`) after Auth + RLS are in place.
5. **CI / Environment Variables & Windows Wrapper:**
   - Set `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `GOOGLE_WEB_CLIENT_ID` in `.env` (local) and GitHub Actions Secrets (`.github/workflows/android-ci.yml`).
   - Note: `gradlew.bat` is not present in the repository root (only the POSIX `gradlew` script is committed).
