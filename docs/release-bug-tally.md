# Release and bug tally

Prepared 2026-12-02 from the checked-out repository at `C:/Users/KAUSTAV/Desktop/resistance-pinboard-main`.

## Release inventory

| Release | Evidence in repository | Assessment |
|---|---|---|
| v1.0.0 | Mentioned in `private/devdox-data.json` ATS-003 as an uploaded APK; no matching local Git tag or release commit record was found. | Claimed release; provenance and artifact not verified here. |
| v1.1.0 (versionCode 2) | Tag `atisa-v1.1.0` points to `5e92a02`; README says APK was published. DevDox LOG-004 records the bump. | Source tag verified locally; remote artifact/signature not verified. |
| v1.1.1 (versionCode 3) | Remote tag `atisa-v1.1.1` points to `076689cf2cf1f4177f8923e962a483f15a658b78` (verified with GitHub API and `git ls-remote`); the local clone lacks the tag. The published APK is 26,685,214 bytes; local APK SHA-256 matches GitHub's asset digest. `apksigner` confirms it is signed with the Atisa Debug certificate. Later `main` commits remove the CI workflow and close ATS-006. | Tag and bytes are verified; review signoff is unverified and the artifact is debug-signed, not a verified production-signed release. CI did not start for the candidate commit. |

The repository has only one local release tag, `atisa-v1.1.0`. No v2/v3 labels appear in the inspected release records; the available version names are v1.0.0, v1.1.0, and v1.1.1. If “v2” and “v3” mean different builds, their mapping remains unknown.

## Issue tally

The canonical local tracker is `private/devdox-data.json` (21 entries, all currently `RESOLVED`). The encrypted public bundle is in `docs/devdox/data.enc.json`; the tracker is also rendered by `docs/devdox/issues.html`. Status is what the tracker records, not independent proof that each fix shipped in a verified artifact.

| Issue(s) | Tracker description | Classification across available releases | Release/evidence |
|---|---|---|---|
| ATS-001 | Invite codes fail for teammates | Resolved (tracker claim); no later recurrence recorded | Core fix evidence cites `ProjectRepository.kt`, rules, and `RoleHierarchyAndInviteTest`; no release-specific tag link. |
| ATS-002 | Custom roles and reporting hierarchy | Feature delivered / resolved in tracker; not a user-reported regression | Source/test references in tracker; release boundary not explicit. |
| ATS-003 | Ops and neurodivergent execution features | Feature delivered / resolved in tracker | Tracker claims v1.0.0 APK; release not independently verified. |
| ATS-004 | Website/SEO/storytelling | Resolved in tracker; not an app bug | Tracker reports live site checks; unrelated to v2/v3 app defects. |
| ATS-005 | Firestore provisioning and rules | Resolved in tracker | Tracker cites live ruleset `88ec536a-585c-48d7-a20e-604a60c39d6e`; current remote state not rechecked. |
| ATS-006 | GitHub Actions runners paused by billing lock | **Mitigated, not technically resolved**: CI workflow was removed and local release steps documented | Commit `aebb340`; tracker later marks resolved. CI gate is absent, so manual release-gate evidence is required. |
| ATS-007–008 | Kotlin deprecation warnings; duplicate Firebase BOM | Resolved in tracker | Evidence is source/build claims; no regression logged. |
| ATS-009 | Google sign-in failure | Resolved in tracker | Tracker cites auth implementation and rebuilt APK; not tied to a verified release artifact. |
| ATS-010–017 | Status bar contrast, wording/onboarding/density/clipping, role affordance, rank visibility, chart overlap | Resolved per tracker; first reported against v1.1.0 | README Entry 06 and LOG-008/LOG-010 say v1.1.1 addressed the feedback; no post-release recurrence data supplied. |
| ATS-018 | Cannot add another microstep | Resolved per tracker; first reported against v1.1.0 | README Entry 06 and LOG-007/LOG-010 attribute fix to v1.1.1. |
| ATS-019 | Any member can complete another member’s task | Resolved per tracker; first reported against v1.1.0 | README Entry 06 and LOG-009 describe UI, model, Firestore-rule, and test changes; release artifact not independently verified. |
| ATS-020 | Role details cannot be expanded/viewed | Resolved per tracker; first reported against v1.1.0 | LOG-010 and issue record cite expandable cards/dialog. |
| ATS-021 | Empty runway bar appears half full | Resolved per tracker; first reported against v1.1.0 | LOG-007 cites engine fix and unit tests. |

### Cross-release classifications

- **Persistent:** No issue is evidenced as recurring across two or more released versions in the available records.
- **Resolved:** 12 manually reported v1.1.0 feedback items (ATS-010–021) are marked fixed in v1.1.1. The remote tag and APK bytes are now tied to commit `076689c`, but the tracker/README claims do not independently prove each fix works in the binary.
- **Source review:** The investigator found intended ATS-010–021 fix mechanisms at the candidate commit. We independently confirmed the ATS-019 authorization path and ATS-021 zero-runway logic plus their test definitions; those tests were not run. This supports “fix implemented in source,” not “verified in shipped APK.” ATS-019 remains unverified at runtime.
- **Introduced/regressed in v1.1.1:** No new v1.1.1 regression is logged. Absence of a report is not evidence that there were no regressions.
- **Unverified:** Whether fixes were present in the actual downloadable v1.1.1 APK, whether any issue persists in current users’ builds, and any issue history for versions the team calls “v2” and “v3.” No DevDox runtime/user telemetry dataset was found; the available DevDox content is a manually maintained issue/log tracker.
- **Severity/data gap:** No open P0/P1 is documented in the room evidence, but the tracker severity mapping is undefined. There are no post-v1.1.1 dated issue reports or runtime telemetry in the room files, so recurrence and regression status remain unverified.

## Jan 1, 2027 release blockers / evidence gaps

1. Confirm whether v2/v3 mean v1.1.0/v1.1.1 or identify the exact version names, APKs, and release dates to compare.
2. Verify that commit `076689c` has review/signoff, and preserve the verified remote tag relationship. The local repository clone currently lacks the v1.1.1 tag.
3. Decide whether the debug-signed APK is acceptable for the distribution channel or produce a production-signed release. Current checks verify the APK signature, package metadata, alignment, and SHA-256 match to the remote asset; no device install/update was possible because no device is attached.
4. Restore a working CI release gate or document and run the complete manual release gate. The candidate CI job did not start because GitHub reports an account billing lock; CI logs are unavailable, Gradle is not installed in the inspected environment, and no wrapper JAR exists. Unit tests/fresh build, dependency/license, generated-file, and platform checks remain unverified.
5. Obtain actual DevDox telemetry or user feedback after v1.1.1, then classify persistent and newly introduced issues from observations rather than tracker status alone.
6. Reconcile the release changelog and tracker: LOG-010 says 20/21 resolved with ATS-006 open; the current tracker says all 21 resolved, while the “fix” for ATS-006 removes CI rather than restoring runners.

No release decision is made by this tally. Current evidence supports a historical issue inventory, not a verified release-ready claim.
