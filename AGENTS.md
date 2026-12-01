# AGENTS.md

Single-module Android app: Kotlin + Jetpack Compose (Material 3), Firebase Auth/Firestore. Root project is `ClearSprint`; the shipped product is named **Atisa**. The `docs/` folder is a separate static marketing site. `private/` is gitignored scratch space.

## Build & test commands

There is **no `gradlew` wrapper script committed** (only `gradle/wrapper/*.properties`). Use the system `gradle` 9.3.1, JDK 21, and Android SDK 36.1.

```bash
gradle testDebugUnitTest --stacktrace                        # all JVM unit tests
gradle assembleDebug --stacktrace                            # debug APK
gradle testDebugUnitTest assembleDebug --stacktrace          # combined unit tests + debug APK
gradle testDebugUnitTest --tests "com.example.StartupOpsEngineTest"
gradle testDebugUnitTest --tests "com.example.StartupOpsEngineTest.indianLakhAndCroreCompactFormattingIsAccurate"
gradle connectedDebugAndroidTest                             # needs device/emulator
```

GitHub Actions CI is disabled (account billing lock; `.github/workflows/build-apk.yml` removed). Run `gradle testDebugUnitTest assembleDebug --stacktrace` locally and publish releases via `gh release create <tag> app/build/outputs/apk/debug/app-debug.apk`.

## Fresh-clone setup gotchas

- `local.properties` is untracked: set `sdk.dir=...` or the build cannot find the SDK.
- `debug.keystore` is **gitignored but required** by `debugConfig` in `app/build.gradle.kts`. CI regenerates it; locally create it:

```bash
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey \
  -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Atisa Debug,O=Atisa,C=IN"
```

- Do not change the `signingConfigs` block or the `debug`/`release` `signingConfig` assignments; AI Studio/CI depend on them.

## Architecture

- `app/src/main/java/com/example/MainActivity.kt` → `ui/ClearSprintApp.kt` (tab shell: Focus, Tasks, Ops, Search, Team). One large `viewmodel/ClearSprintViewModel.kt` owns UI state; screens are in `ui/screens/`, shared UI in `ui/components/` and `ui/theme/`.
- `domain/` holds pure, test-covered logic (`StartupOpsEngine`, `SprintForecastEngine`). Put new business rules here rather than in a ViewModel or screen.
- `data/firebase/` is the backend boundary: `ProjectRepository` (all Firestore reads/writes, invite normalization, rank checks), `AuthManager` (3-tier Google sign-in cascade plus email/password), `FirebaseProvider` (offline persistent cache), `FirestoreErrorHandler`.
- `data/model/Models.kt` is the Firestore schema; changes must be mirrored in `firestore.rules` and `firestore.test.js`. `data/local/` is DataStore prefs + network monitor. `data/github/` is Retrofit/Moshi GitHub sync. `notifications/` and `widget/` are Android integrations.
- `firestore.rules` deploys to Firebase project `resistance-pinboard-4d765`, `(default)` database in `asia-south1`: `firebase deploy --only firestore:rules`.

## Testing notes

- Unit tests run on the JVM; Robolectric tests use `@Config(sdk = [36])`. Only `ExampleInstrumentedTest` needs a device.
- `firestore.test.js` is a separate Node `node:test` suite against the Firestore emulator at `127.0.0.1:8085`. The repo has **no `package.json`**, so install `@firebase/rules-unit-testing` and firebase-tools ad hoc, or prefer the one-shot runner: `npx firebase-tools emulators:exec --only firestore "node --test firestore.test.js"` (override host with `FIRESTORE_EMULATOR_HOST`).

## Conventions & gotchas
- **Progress Log & Issue Tracker**: Updates run automatically on `git commit` via `.githooks/post-commit` (`scripts/doc-sync.mjs`), writing canonical data to `private/devdox-data.json` and encrypting `docs/devdox/data.enc.json` (when `DEVDOX_TEAM_ID` and `DEVDOX_PASSWORD` are set in `.env`). For manual milestone/issue updates, run `node scripts/doc-sync.mjs log ...` or `node scripts/doc-sync.mjs issue ...` instead of editing data files directly.

- Kotlin package/namespace is `com.example`, but `applicationId` and `BuildConfig.APPLICATION_ID` are `com.aistudio.clearsprint.krmvxq`. This mismatch is intentional; don't "fix" it.
- Declare dependencies via aliases in `gradle/libs.versions.toml` (`libs.*`), not raw coordinates. Room, navigation-compose, camera, Coil, and Firebase AI are present but commented out — don't enable casually.
- The Secrets plugin reads `.env` with `.env.example` defaults (`GEMINI_API_KEY` is only a placeholder; Gemini/Firebase AI is not wired).
- `google-services.json` is committed; missing-file builds are tolerated (`WARN` + `passthrough`).
- `docs/` must stay bilingual: update `docs/index.html` and `docs/bn/index.html` together (reciprocal `hreflang`, `docs/sitemap.xml`). Marketing/README/STORY copy follows `.agents/skills/seo-zero-slop-storytelling/SKILL.md`.
- `app/build/` and root `build/` contain stale generated output; read source, not build reports.
