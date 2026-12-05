# AGENTS.md

Single-module Android app (**ClearSprint**; shipped product: **Atisa**). Kotlin, Jetpack Compose (Material 3), Firebase Auth/Firestore. `docs/` is a separate bilingual static site; `private/` is gitignored scratch space.

## Environment & Build Commands

- **Host**: Windows, PowerShell, OpenJDK 21, Gradle 9.3.1, Android SDK 36.1 (No Android Studio).
- **Gradle Invocation**: Never run bare `gradle`. Use `.\gradlew.bat` (do not delete/regenerate wrapper files). If `gradlew.bat` is missing from root, use the cached binary:
  `& "C:\Users\KAUSTAV\.gradle\wrapper\dists\gradle-9.3.1-bin\23ovyewtku6u96viwx3xl3oks\gradle-9.3.1\bin\gradle.bat" <task>`

```powershell
# Core build & test
.\gradlew.bat testDebugUnitTest --stacktrace
.\gradlew.bat assembleDebug --stacktrace
.\gradlew.bat testDebugUnitTest assembleDebug --stacktrace
.\gradlew.bat connectedDebugAndroidTest   # Requires device/emulator
.\gradlew.bat clean

# Targeted tests
.\gradlew.bat testDebugUnitTest --tests "com.example.StartupOpsEngineTest"
.\gradlew.bat testDebugUnitTest --tests "com.example.StartupOpsEngineTest.indianLakhAndCroreCompactFormattingIsAccurate"
```

- **CI/Releases**: GitHub Actions is disabled (billing lock; workflow removed). Build/test locally and release via:
  `gh release create <tag> app/build/outputs/apk/debug/app-debug.apk`

## Fresh-Clone Setup

1. **`local.properties`** (untracked): Set `sdk.dir=...` so Gradle locates Android SDK 36.1.
2. **`debug.keystore`** (gitignored, required by `debugConfig` in `app/build.gradle.kts`):
   ```bash
   keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey \
     -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Atisa Debug,O=Atisa,C=IN"
   ```

## Architecture & Testing Boundaries

- **UI (`app/src/main/java/com/example/`)**: `MainActivity.kt` → `ui/ClearSprintApp.kt` (tabs: Focus, Tasks, Ops, Search, Team). State lives in `viewmodel/ClearSprintViewModel.kt`; screens in `ui/screens/`; shared UI in `ui/components/` and `ui/theme/`.
- **Domain (`domain/`)**: Pure, unit-tested business logic (`StartupOpsEngine`, `SprintForecastEngine`). Place new rules here, not in ViewModels/screens.
- **Data & Platform**:
  - `data/firebase/`: `ProjectRepository` (Firestore I/O, invites, rank checks), `AuthManager` (3-tier Google sign-in + email/password), `FirebaseProvider` (offline cache), `FirestoreErrorHandler`.
  - `data/model/Models.kt`: Firestore schema. Mirror any changes in `firestore.rules` and `firestore.test.js`.
  - `data/local/` (DataStore + network monitor), `data/github/` (Retrofit/Moshi), `notifications/`, `widget/`.
- **Firebase & Rules Testing**:
  - Deploy rules (`resistance-pinboard-4d765`, `(default)` in `asia-south1`): `firebase deploy --only firestore:rules`
  - Unit tests use JVM + Robolectric (`@Config(sdk = [36])`). Only `ExampleInstrumentedTest` needs a device.
  - Rules suite (`firestore.test.js`, Node `node:test`, no `package.json`):
    `npx firebase-tools emulators:exec --only firestore "node --test firestore.test.js"` (emulator at `127.0.0.1:8085`; override via `FIRESTORE_EMULATOR_HOST`).

## Conventions & Hard Constraints

- **ID Mismatch**: Package/namespace is `com.example`; `applicationId` is `com.aistudio.clearsprint.krmvxq`. Intentional—do not change.
- **Protected Configs**: Never alter `signingConfigs`, `debug`/`release` signing assignments, `firestore.rules`, or application IDs without explicit authorization.
- **Dependencies**: Use `gradle/libs.versions.toml` (`libs.*`) aliases only. Leave commented-out libraries (Room, navigation-compose, camera, Coil, Firebase AI) disabled.
- **Secrets**: Reads `.env` (fallback `.env.example`). `GEMINI_API_KEY` is a placeholder; AI is not wired. `google-services.json` is committed (missing builds warn/passthrough).
- **Docs & Copy**: Keep `docs/index.html` and `docs/bn/index.html` synced (reciprocal `hreflang`, `docs/sitemap.xml`). Follow `.agents/skills/seo-zero-slop-storytelling/SKILL.md` for marketing/README/STORY copy.

## Stabilization Guardrails (Feature Freeze Through Jan 1, 2027)

- **Scope Freeze**: No new Firestore fields, screens, or features. Track fixes in `docs/V3_STABILIZATION_BACKLOG.md`.
- **Context Hygiene**: Never scan `app/build/`, `build/`, `docs/devdox/`, or unrelated files. Inspect only files named in the prompt and make no unrelated edits.
- **Wave Execution**:
  - **Wave 1 (State/Logic)**: Fix sequentially (`1 bug = 1 commit = /clear`). Run `testDebugUnitTest --stacktrace` before every commit.
  - **Wave 2 (UI/Layout)**: Strictly 1 Compose file per PR/task.
- **Verification Integrity**: Never downgrade/upgrade Gradle or Java blindly, inspect raw build errors on failure, and never claim tests pass without full command execution.
- **Tracker & Post-Fix Invariant**: Do **not** run `node scripts/doc-sync.mjs` mid-edit; `.githooks/post-commit` automatically syncs `private/devdox-data.json` and encrypts `docs/devdox/data.enc.json` (using `.env` `DEVDOX_*` vars) on `git commit`. After every verified fix, update:
  1. `docs/V3_STABILIZATION_BACKLOG.md` (mark `- [x]`).
  2. `README.md` (Engineering DevLog + Test Suites if tests were added).
  3. **DevDox** (via `git commit` hook, or `node scripts/doc-sync.mjs log` / `issue` if committing separately).

## Post-Fix & Commit Documentation Workflow

1. **Verify Fix**: Run `.\gradlew.bat testDebugUnitTest --stacktrace` (or cached `gradle.bat`). Confirm 0 failures before touching docs.
2. **Update Backlog**: Mark the resolved item `- [x]` in `docs/V3_STABILIZATION_BACKLOG.md`.
3. **Update README**: Add an entry to the Engineering DevLog in `README.md` (plus the Test Suites list if new tests were added), adhering to `.agents/skills/seo-zero-slop-storytelling/SKILL.md`.
4. **Stage & Commit**: Stage the code fix, `docs/V3_STABILIZATION_BACKLOG.md`, and `README.md`, then run `git commit` (Wave 1: strictly 1 bug per commit).
5. **Automated DevDox Sync**: Do **not** run `doc-sync.mjs` mid-edit. `.githooks/post-commit` automatically runs `scripts/doc-sync.mjs` on commit to update `private/devdox-data.json` and encrypt `docs/devdox/data.enc.json` (requires `DEVDOX_TEAM_ID` and `DEVDOX_PASSWORD` in `.env`).
6. **Manual Override (Only if explicitly requested / outside commit)**:
   - Log milestone: `node scripts/doc-sync.mjs log ...`
   - Log/close issue: `node scripts/doc-sync.mjs issue ...`
   - Never edit `private/devdox-data.json` or `docs/devdox/data.enc.json` manually.
7. **Reset Context**: Run `/clear` before starting the next bug.

## Wave Closeout DevDox Milestone

At the end of each Wave (before merging into `main`):
1. Log a Wave summary: `node scripts/doc-sync.mjs log --tag MAINT --branch <wave-branch> --title "Wave N stabilization complete" --desc "<fixed BUG IDs + summary>" --evidence "<backlog/commit refs>"`.
2. Close resolved issues: `node scripts/doc-sync.mjs issue --id ATS-XXX --status RESOLVED --evidence "<commit>"`. Only `ATS-xxx` IDs in `private/devdox-data.json` are valid. If backlog `BUG-xx` items aren't tracked, skip this and report it (or `issue-add` them only if the user asks).
3. Stage only `docs/devdox/data.enc.json` and commit: `docs(devdox): log Wave N stabilization milestone and sync portal`. If `.git/index.lock` is permission-denied in the sandbox, rerun just the git step outside it.
4. Never edit `private/devdox-data.json` or `docs/devdox/data.enc.json` by hand.
