# Firebase setup

The repository contains the Android client, Firestore rules, and emulator tests, but it does not include a Firebase project configuration file or production App Check key. Those values must come from the owner of the Firebase project.

## Firebase Console configuration

1. Register an Android app with package name `com.aistudio.ostoradz.kmpqrz` in the Firebase project, enable Google as a Firebase Authentication provider, and download its `google-services.json` file.
2. Place the downloaded file at `app/google-services.json` for local Android builds. It is intentionally ignored by Git.
3. Create/enable the named Firestore database whose ID is `ai-studio-android-ostoradz-94d9161e-421d-471e-8869-877d615228cf`. The app and `firebase.json` target that database ID.
4. Configure Firebase App Check for the Android app with the reCAPTCHA provider. Set the resulting reCAPTCHA site key in the environment variable `RECAPTCHA_SITE_KEY` when building a release. Debug builds use the App Check debug provider; register the debug token printed by the app in the Firebase Console.

## GitHub Actions configuration

Add these repository secrets before expecting a production build:

- `GOOGLE_SERVICES_JSON_BASE64`: base64-encoded contents of the Firebase Android `google-services.json` file. On Linux, produce it with `base64 -w0 app/google-services.json`.
- `RECAPTCHA_SITE_KEY`: the Firebase App Check reCAPTCHA site key. It is a client-side key, but store it as a secret for convenient build configuration.
- `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`: signing credentials already required by the release workflow.

The CI workflow runs Firestore rules tests independently. It builds and uploads a debug APK only when `GOOGLE_SERVICES_JSON_BASE64` is available (for example, fork pull requests do not receive repository secrets). The release workflow stops with an explicit error if the Firebase configuration or production App Check key is missing.

## Test and deploy rules

Install Node.js 20 or later and Java 21 or later, then run:

```sh
npm ci
npm run test:firestore:emulator
```

This starts the Firestore Emulator and executes `firestore.test.js`. To deploy the rules to the intended Firebase project, first confirm the selected project and database in the Firebase Console, then run:

```sh
firebase deploy --only firestore --project YOUR_FIREBASE_PROJECT_ID
```

Deploying rules is a change to the live project's access controls. Review the target project and the diff before running the deploy command.
