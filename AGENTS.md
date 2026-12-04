# AGENTS.md

Single-module Android app: Kotlin + Jetpack Compose (Material 3), Firebase Auth/Firestore. Root project is `ClearSprint`; the shipped product is named **Atisa**. The `docs/` folder is a separate static marketing site. `private/` is gitignored scratch space.

## Build & test commands

This is a single-module Android project using Kotlin, Jetpack Compose, Material 3, and Gradle.

**Development environment:**
  
  - OS: Windows
  - IDE/AI coding environment: Google Antigravity
  - Terminal: PowerShell
  - JDK: OpenJDK 21
  - Gradle: 9.3.1
  - Android Studio: Not installed
  - Android SDK: 36.1

**IMPORTANT: This project uses the Gradle Wrapper. Always use .\gradlew.bat on Windows. Never assume globally installed gradle is available.**

```powershell
# Run all JVM unit tests
.\gradlew.bat testDebugUnitTest --stacktrace

# Build debug APK
.\gradlew.bat assembleDebug --stacktrace

# Run tests and build APK
.\gradlew.bat testDebugUnitTest assembleDebug --stacktrace

# Run a specific test class
.\gradlew.bat testDebugUnitTest --tests "com.example.StartupOpsEngineTest"

# Run a specific test method
.\gradlew.bat testDebugUnitTest --tests "com.example.StartupOpsEngineTest.indianLakhAndCroreCompactFormattingIsAccurate"

# Run instrumented tests (requires connected device/emulator)
.\gradlew.bat connectedDebugAndroidTest

# Clean project
.\gradlew.bat clean
```

The Gradle Wrapper is present:

- gradlew
- gradlew.bat
- gradle/wrapper/gradle-wrapper.jar
- gradle/wrapper/gradle-wrapper.properties

The configured distribution is Gradle 9.3.1.

Do not delete, overwrite, or regenerate wrapper files unless necessary.

GitHub Actions CI is disabled (account billing lock; .github/workflows/build-apk.yml removed). Run .\gradlew.bat testDebugUnitTest assembleDebug --stacktrace locally and publish releases via gh release create <tag> app/build/outputs/apk/debug/app-debug.apk.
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

## Agent Execution & Stabilization Guardrails

- **Feature Freeze (Through Jan 1, 2027 Launch)**: Do NOT add new Firestore fields, new screens, or new features. Track all fixes in `docs/V3_STABILIZATION_BACKLOG.md`.
- **Prevent Context Bloat & Timeouts**: Never scan `app/build/`, `build/`, `docs/devdox/`, or unrelated screens during targeted bug fixes. Inspect ONLY the files explicitly named in the prompt.
- **Wave Discipline**:
  - **Wave 1 (State/Logic Bugs)**: Fix sequentially (`1 bug = 1 commit = /clear`). Always run `.\gradlew.bat testDebugUnitTest --stacktrace` before committing.
  - **Wave 2 (UI/Layout Bugs)**: Scoped strictly to 1 Compose file per PR/task.
- **Post-Fix Documentation Invariant**: After each verified fix, always update all three records before wrapping up:
  1. `docs/V3_STABILIZATION_BACKLOG.md` — check off the resolved bug (`- [x]`).
  2. `README.md` — update the Engineering DevLog (and Test Suites list if new tests were added), following `.agents/skills/seo-zero-slop-storytelling/SKILL.md`.
  3. **DevDox** (`private/devdox-data.json` & `docs/devdox/data.enc.json`) — record the fix via `node scripts/doc-sync.mjs log ...` / `issue ...` (or let `.githooks/post-commit` run `sync-commit` if committing in the same step).

- **Gradle Invocation on Windows:**
    - Always execute Gradle through .\gradlew.bat from the project root.
    - Never use the bare gradle command.
    - Use PowerShell-compatible commands.
    - Java 21 is installed and working.
    - Gradle Wrapper is configured for version 9.3.1.
    - If the wrapper fails, inspect the actual error before attempting repairs.
    - Never downgrade or upgrade Gradle or Java without checking project compatibility.
    - Do not install Android Studio just to run Gradle commands.

- **Tracker Sync**: Do NOT run `node scripts/doc-sync.mjs` manually mid-edit unless requested; `.githooks/post-commit` runs it automatically on `git commit`.

## Agent Memory & Execution Rules
- Read this AGENTS.md before making project changes.
- Treat these instructions as persistent project-level development rules.
- Preserve existing architecture and stabilization constraints.
- Before modifying code, inspect only the relevant source files.
- After changes, run the relevant tests using the Gradle Wrapper.
- Never claim tests passed unless the command actually completed successfully.
- Report build failures with their actual error messages.
- Do not make unrelated changes while fixing a specific bug.
- Preserve existing functionality and avoid regressions.
- Do not modify signing configurations, Firebase security rules, or application identifiers without explicit authorization.