# Firebase deployment and security setup

The repository now includes Firestore rules, Firebase Cloud Functions, callable-function App Check enforcement, and emulator/unit tests. Nothing in this change has been deployed to the live Firebase project. Live deployment and the irreversible account-deletion endpoint require explicit owner review.

## Prerequisites and Android configuration

1. Register the Android app with package name `com.aistudio.ostoradz.kmpqrz` in the intended Firebase project, enable Google Authentication, and place the downloaded configuration at `app/google-services.json`. This file is ignored by Git.
2. Create/enable the named Firestore database `ai-studio-android-ostoradz-94d9161e-421d-471e-8869-877d615228cf`. Both the Android client and Firebase Functions target this ID.
3. Configure App Check for Android. Debug builds use the Debug provider; register the debug token from the app in Firebase Console. Release builds currently use the configured reCAPTCHA provider and require the `recaptcha_site_key` string resource (in CI, supplied through `RECAPTCHA_SITE_KEY`). Verify this provider/key against the registered Android app before enabling enforcement.
4. Callable Functions require an authenticated Firebase user and enforce App Check. Do not deploy/enable this backend until the production app's App Check attestation has been configured and verified. Update the deployed App Check policy in a coordinated rollout so older clients are not unexpectedly blocked.

## Review before deployment

- Review `functions/index.js` constants in `PLAN`: amounts and entitlement lengths are currently 1,200 DZD/120 days, 2,500 DZD/365 days, and 3,200 DZD/365 days. Confirm currency, duration, trial policy and current commercial terms with the project owner before rollout.
- Plan a migration for existing profiles. `ensureProfile` supplies missing trial expiry from `createdAt`, and for legacy `ACTIVE` profiles without `proExpiresAt` derives an expiry from `updatedAt`. Inspect real records and decide the migration policy before deploying rules that rely on server-managed timestamps.
- Provision the project on the Firebase plan required for Cloud Functions Gen 2 and Cloud Scheduler; the daily retention function may incur billing. Confirm quotas, billing, logs access, backup/export requirements, and App Check readiness.
- Admin privileges are based only on the Firebase Auth custom claim `admin: true`, never on an email address. Use a trusted operator environment with Application Default Credentials and an exact Auth UID. The user must refresh their ID token after a claim change.
- Deletion is irreversible and requires a recent sign-in (within five minutes). Have the account owner export any needed records first. The function recursively removes owned Firestore data, related payment records and Auth identity; a minimal pseudonymous audit event remains temporarily.

## Data export, deletion and retention policy implemented by this code

- User export is a complete, server-sourced JSON archive of the profile, six teacher-owned subcollections and that user's subscription requests. Export fails rather than presenting a partial archive if any server read fails.
- Account deletion requires a recent authentication event and removes owned teacher/student data, payment requests, receipt-deduplication keys, redeemed-code identity fields and the Firebase Auth account. The function marks the profile before cleanup; Firestore rules then deny owner reads/writes, including direct writes to nested collections. A tombstone keyed only by a one-way UID hash is kept for seven days after successful Auth deletion to reject still-valid ID tokens; it has no expiry while Auth deletion is incomplete. Limited operational audit events contain hashed object references and are purged after 400 days.
- Subscription/payment request records and their receipt keys are automatically purged after 365 days. Educational records (grades, attendance, notes, assessments, timetable and pedagogical logs) are retained until the teacher deletes them or requests account deletion; there is intentionally no automatic academic-record purge that could destroy current teaching records.
- Files already downloaded/shared and local offline cache copies cannot be remotely recalled. Users should export only to a secure location and clear application storage/device backups as appropriate after account deletion.

## CI and local tests

Use Node.js 22 for Functions and CI, Java 21 for Android/emulator work, and a supported Firebase CLI. Node.js 20 is no longer deployable after its Cloud Functions decommission date (2026-10-30), so this project targets Node.js 22; see the [Firebase Functions runtime guide](https://firebase.google.com/docs/functions/manage-functions) and [Google Cloud runtime support schedule](https://docs.cloud.google.com/functions/docs/runtime-support). The Functions lockfile pins `@firebase/util` 1.15.3 because the currently selected 1.15.4 transitive release declares Node.js >=24.12, while 1.15.3 remains compatible with Node.js 22:

```sh
npm ci
npm ci --prefix functions
npm run test:functions
npm run test:firestore:emulator
```

The Functions tests include JavaScript syntax validation and unit tests for entitlement, expiry, activation-code normalization, idempotent/one-way review transitions and receipt hashing. Firestore rules tests run against the Firestore Emulator, including rejection of private-data access after a deletion marker or profile removal. The current suite does not exercise callable Functions end-to-end against an Auth/Functions emulator; complete that test before treating emulator coverage as full backend integration coverage.

## Deploying

First confirm the project ID and database ID with the project owner, App Check status, migration/backup plan and reviewed `PLAN` values. Then, from an authenticated operator environment:

```sh
firebase deploy --only firestore:rules,functions --project YOUR_FIREBASE_PROJECT_ID
```

After the functions are deployed, grant an admin claim using the exact Firebase Auth UID:

```sh
cd functions
GOOGLE_APPLICATION_CREDENTIALS=/secure/path/service-account.json \
  ADMIN_UID=EXACT_FIREBASE_AUTH_UID npm run grant-admin
```

To revoke it, append `-- --revoke` to the npm command. Protect service-account credentials and never commit them. These commands are instructions only; they were not run against a live Firebase project in this task.

GitHub Actions runs Functions syntax/domain tests and Firestore rules tests. Android build/test jobs additionally require the existing Firebase and signing secrets described in `.github/workflows/android-release.yml` and CI configuration.
