# Supabase Migration Status & Deployment Guide

> **Status:** Android application code migration to Supabase is complete (all Firebase runtime SDK dependencies and plugins have been removed from `app/build.gradle.kts`, `build.gradle.kts`, and `gradle/libs.versions.toml`).
> **Backend deployment pending:** SQL migrations and the `gemini-proxy` Edge Function in `supabase/` are prepared for review and have **not** been deployed to a live Supabase project yet.

## 1. Migrated Application Subsystems

1. **Authentication (`AuthManager.kt`, `MainActivity.kt`, `SupabaseClientProvider.kt`):**
   - Replaced `Firebase.auth` with `io.github.jan-tennert.supabase:auth-kt` (`SupabaseClientProvider.getOrNull()?.auth`).
   - Google Sign-In uses Android Credential Manager with a freshly generated SHA-256 `nonce` (`generateNoncePair()`) passed to Google Sign-In and verified via `supabase.auth.signInWith(IDToken)` (`skip_nonce_check = false` in `supabase/config.toml`).
   - `MainActivity` observes `supabase.auth.sessionStatus` (`Initializing`, `Authenticated`, `NotAuthenticated`).
2. **Educational Records (`EducationRecordsRepository.kt`, `SupabaseEducationRecords.kt`, `EducationRecordRow.kt`, `EducationRecordJson.kt`, `EducationRecordValidator.kt`):**
   - All seven types (`LessonNote`, `CustomExercise`, `AssessmentDoc`, `PedagogicalLog`, `StudentGrade` + batch import, `TimetableSlot`, `AttendanceRecord`) read/write `public.education_records` via `postgrest-kt`.
   - Client-side validation, clamping, sorting, and reactive `StateFlow` updates are preserved.
3. **Profiles, Subscriptions, Payments & Activation Codes (`OstoraRepository.kt`, `SupabaseAccountDataSource.kt`, `SupabaseAccountMapper.kt`, `Models.kt`):**
   - Replaced `com.google.firebase.Timestamp` with `AppTimestamp`.
   - Replaced Firestore profile/payment/code collections with Supabase `profiles`, `payment_config`, `subscription_requests`, `activation_codes`, and server-enforced `SECURITY DEFINER` RPCs (`submit_subscription_payment`, `review_subscription_request`, `redeem_activation_code`, `create_activation_codes`, `admin_update_teacher_subscription`).
4. **Pedagogical AI (`PedagogicalAiService.kt`):**
   - Replaced `firebase-ai` and `firebase-appcheck` with `io.github.jan-tennert.supabase:functions-kt` calling the authenticated `gemini-proxy` Edge Function (`supabase/functions/gemini-proxy/index.ts`).
   - Keeps `GEMINI_API_KEY` exclusively on the Supabase server side and enforces Pro/trial access and daily quota via `consume_ai_quota()`.

## 2. Manual Steps Required Before Production Use

1. **Review & Deploy Database Schema (Do Not Deploy Unreviewed):**
   - Review [20261218000000_init.sql](../../supabase/migrations/20261218000000_init.sql) (unified schema combining `profiles`, `education_records` with RLS + validation trigger, `payment_config`, `subscription_requests`, `activation_codes`, and RPCs) and [rls_test.sql](../../supabase/tests/rls_test.sql).
   - Deploy when ready: `npx supabase link --project-ref YOUR_REF && npx supabase db push`.
2. **Deploy Edge Function & Secrets:**
   - Set `GEMINI_API_KEY` and `AI_DAILY_LIMIT`: `npx supabase secrets set GEMINI_API_KEY=... AI_DAILY_LIMIT=60`
   - Deploy function: `npx supabase functions deploy gemini-proxy`
3. **Configure Google Provider in Supabase Auth:**
   - Enable Google in Supabase Dashboard (**Authentication → Providers → Google**) with your Web OAuth Client ID and Client Secret, keeping **Skip nonce check disabled**.
4. **Configure App & CI Secrets:**
   - Set `GOOGLE_WEB_CLIENT_ID`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY` (publishable/anon key only — never `service_role` or `sb_secret_*`) in local `.env` and GitHub Actions Secrets (`.github/workflows/android-ci.yml`).
5. **Legacy Repo Artifacts:**
   - `firebase-blueprint.json`, `firebase.json`, `firestore.rules`, `firestore.test.js`, `OstoraDz2-supabase-backend.patch`, and `docs/supabase/education_records.draft.sql` remain in the repo for reference/review and can be archived once the Supabase project is live.
   - `gradlew.bat` is not present in the repository root (only POSIX `gradlew` is committed).
