# v1.1.1 candidate provenance and ship-gate evidence

Checked 2026-12-02 for shared task #3. The user-facing v2/v3 mapping remains unconfirmed.

## Candidate identity and provenance

- Repository version: `1.1.1`, versionCode `3`, package `com.aistudio.clearsprint.krmvxq`.
- Remote GitHub tag: `atisa-v1.1.1` points directly to commit `076689cf2cf1f4177f8923e962a483f15a658b78` (verified with GitHub API and `git ls-remote`). The local checkout did not have this tag when inspected.
- Release commit review/signoff evidence: not found in the inspected repository or release metadata; whether this commit was reviewed remains unverified.
- Published asset: `atisa-os-debug.apk`, 26,685,214 bytes, [GitHub release download](https://github.com/commandantekaustav/resistance-pinboard/releases/download/atisa-v1.1.1/atisa-os-debug.apk).
- Local candidate file: `app/build/outputs/apk/debug/app-debug.apk`, 26,685,214 bytes. Its SHA-256 is `198ca1ca1f1fec0492647390df8ba25f6910699334685443d697c4cde1275b71`, matching the GitHub asset API digest and the README digest.
- The candidate is publicly downloadable from the GitHub release link above. An attempted Band room upload of the 26.7 MB APK remains `local_only` in the room catalogue, so the room shares this evidence report and direct GitHub link rather than a remotely accessible APK attachment.

## Signing and package checks

- `apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk` — **PASS**. APK signature verifies (v2); one signer, `CN=Atisa Debug, O=Atisa, C=IN`; signer certificate SHA-256 `03e6d4684e1aade25d71c011f9f61c7370cc53c81b56075996201ce4f2ad3660`.
- `aapt dump badging` — **PASS**. The APK itself declares versionName `1.1.1`, versionCode `3`, min SDK 24, target SDK 36, matching the release record.
- `zipalign -c -v 4` — **PASS**.
- Trust limitation: the distributed artifact is the debug variant and is signed by the debug certificate. The repository’s configured `my-upload-key.jks` release key is absent locally. This verifies the current GitHub asset’s bytes and debug signature; it does not establish production release signing trust.
- Install/update verification — **NOT RUN**. `adb devices -l` returned no attached devices.

## Build and CI gate

- GitHub Actions run `46564549630`, workflow `Build Atisa OS Android APK`, head SHA `076689cf2cf1f4177f8923e962a483f15a658b78` — **FAILED BEFORE START**. `gh run view --verbose` reports the job was not started because the account was locked due to a billing issue. The run log endpoint returned `log not found`; no test/build steps ran in this job.
- Local `gradle testDebugUnitTest assembleDebug --stacktrace` — **NOT RUN**. No system Gradle executable, no committed `gradlew`, and no `gradle-wrapper.jar` are available in the inspected checkout/environment.
- Manual package checks above passed, but they are not a full release gate. Unit tests, a fresh build, dependency/license checks, generated-artifact drift checks, and device install/update remain unverified.

## Limited source review of reported fixes

The investigator reviewed commit `076689cf2cf1f4177f8923e962a483f15a658b78` and reported that the intended ATS-010–021 fix mechanisms are present in source. A direct source check confirmed the ATS-019 Kotlin/Firestore completion-authorization mechanisms and a `ProjectPermissionTest` definition; it also confirmed the ATS-021 zero-reserve/zero-burn runway behavior and test definition. These test definitions were not run. Source presence is not runtime verification of the APK.

No open P0/P1 issue is documented in the room evidence, but the tracker does not define or consistently map issue severities. ATS-019 remains unverified until its test and candidate behavior are validated. No post-v1.1.1 dated reports or runtime telemetry are present in the room files; recurrence and regressions remain unverified. The investigator marked shared task #4 blocked pending device/QA support and versioned evidence.

## Ship assessment

The remote tag and candidate bytes are now evidenced, correcting the earlier local-only tag gap: the remote tag points at the version-bump commit and the local APK matches the published asset digest. Source review found intended mechanisms for ATS-010–021, but test execution and candidate behavior are unverified. The candidate is not release-ready for a production trust claim: reviewer signoff is unverified, it is debug-signed, no release keystore is present, CI never started, a complete manual gate has not run, and no device was available for install/update verification. Do not report these incomplete gates as passed.
