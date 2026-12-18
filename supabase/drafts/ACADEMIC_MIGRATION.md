# Academic records migration draft

The Android repository also supports an optional `SupabaseProfileStore` for reading existing profiles and updating ordinary profile fields. The destination profile must already exist and the caller must supply the legacy-to-destination ID mapping. Subscription changes remain on the existing path.

The Android repository supports an optional `SupabaseAcademicStore` for lesson notes, assessments, custom exercises, pedagogical logs, grades, timetable slots and attendance records. The default constructor still uses Firebase.

`supabase/drafts/academic_records.sql` describes the expected table. It is a draft and has not been deployed. The project needs a separately reviewed access setup and a configured REST transport before this path can be enabled.

## Data transfer

The offline exporter in `tools/migration` converts Firestore REST document JSON to JSONL staging records. Supply a legacy-to-destination user ID mapping with `--user-map`. Staging output is not a direct database import. Its `user_id`, `collection`, `document_id` and `data` fields correspond to the draft table.

## Current limitations

- Authentication, subscriptions and AI still use Firebase. Profile and academic stores are optional and are not enabled by the application.
- No existing production data has been copied.
- The application does not yet construct or enable the Supabase store.
- The store refreshes lists every 15 seconds. Updates read and replace the JSON payload, so concurrent edits may overwrite each other.
- Android build and end-to-end Supabase tests remain to be run.
