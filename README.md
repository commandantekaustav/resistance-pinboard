# Atisa BOS

**Calm execution, team hierarchy, INR/USD runway, and India AI compliance — built for early-stage bootstrapped AI startups and neurodivergent builders.**

- **Product Website (English)**: https://commandantekaustav.github.io/resistance-pinboard/
- **বাংলা সংস্করণ (Bengali Website)**: https://commandantekaustav.github.io/resistance-pinboard/bn/
- **Team Engineering Hub (`devdox`, encrypted)**: https://commandantekaustav.github.io/resistance-pinboard/devdox/login.html
- **Download Latest Android APK (`v1.1.1`)**: https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.1.1
  - **Direct APK**: https://github.com/commandantekaustav/resistance-pinboard/releases/download/atisa-v1.1.1/atisa-os-debug.apk (`sha256:198ca1ca1f1fec0492647390df8ba25f6910699334685443d697c4cde1275b71`)
- **Full Origin Story (English + বাংলা)**: [STORY.md](./STORY.md)

---

## Why Atisa Exists

Named after **Atiśa Dīpaṃkara Śrījñāna** (born ~982 CE in Bikrampur, Bengal) — who distilled sprawling canons into the 68-verse *Bodhipathapradīpa* (*Lamp for the Path*) so practitioners could see one clear step ahead — **Atisa OS** replaces noisy enterprise dashboards with a calm, offline-first Android operating system.

Early bootstrapped Indian AI teams juggle four conflicting worlds at once: shipping code with limited working memory, reconciling USD LLM/GPU bills against INR bank reserves, tracking expiring cloud credits, and staying compliant with Indian statutory law (DPDP Act 2023, MCA/ROC, DPIIT, GST/LUT, TDS, MSME 45-day rules). Atisa brings all four into one crisp, zero-clutter workspace backed by Firebase Firestore.

---

## Architecture at a Glance

| Tab | Purpose | Key Mechanisms |
| :--- | :--- | :--- |
| **Focus** | Single-task execution without backlog paralysis | **2m Ignition** starter timer, **Spoon/Energy** filter (`QUICK · <=10m`, `FLOW`, `DEEP`), **If-Blocked** implementation intentions, **3-second Brain-Dump** parking lot, **Body-Doubling** live peer strip, non-punitive **Momentum** counter |
| **Tasks** | Sprint execution & thought triage | Collapsible **Brain-Dump Triage Tray**, rank-gated assignee selector & task deletion, micro-steps, milestone email automation |
| **Ops** | Indian bootstrapped AI startup finance & compliance | **INR (`₹` Lakh/Crore) + USD (`$`)** runway & AI compute burn share, **Cloud Credits** expiry horizons, **TDS Sec 194J/194C** & **MSME 45-Day Sec 43B(h)** guards, 1-tap **12-item India AI Compliance Pack** |
| **Search** | Instant workspace lookup | Unified offline search across Tasks, Runway Ledger, Cloud Credits, Compliance checkpoints, Indexed Specs/Docs, and live GitHub repository files |
| **Team** | Access control, hierarchy & integrations | Self-healing 6-char invite codes (`0/O` & `1/I` normalization), **Custom Roles (`Rank 1–100`)** with granular permissions (`canManageOps`, `canManageMembers`, `canDeleteAnyTask`), cycle-safe **Org-Chart (`reportsTo`)**, GitHub sync, Home Screen Widget |

---

## Step-by-Step Tutorial

### Step 1: Install the Android App & Sign In
1. Download `atisa-os-debug.apk` from the [GitHub Releases page](https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.1.1) on your Android device (Android 7.0+ / API 24+).
2. Open the APK and allow installation from your browser or file manager if prompted.
3. Launch **Atisa** and sign in using either method on the authentication screen:
   - **Continue with Google (3-Tier Cascade)**: Tapping **Continue with Google** automatically runs a 3-tier authentication cascade in [`AuthManager.kt`](./app/src/main/java/com/example/data/firebase/AuthManager.kt):
     1. *Tier 1*: Android Credential Manager `GetSignInWithGoogleOption`
     2. *Tier 2*: Android Credential Manager `GetGoogleIdOption(filterByAuthorizedAccounts = false)`
     3. *Tier 3*: Firebase Browser OAuth (`startActivityForSignInWithProvider` with `google.com`), which succeeds even on Xiaomi/MIUI, OnePlus/ColorOS, Huawei, or emulators where Play Services Credential Manager has no pre-added Google account.
   - **Use Email & Password instead**: Tap **Use Email & Password instead** below the Google button to expand the direct email card. Enter your display name (optional), work email, and a password (`>= 6` characters). Existing accounts are signed in immediately; new emails are automatically registered and signed in.

### Step 2: Create a Workspace or Join a Team
- **Founders**: Tap **Create Atisa Workspace**, name your product stream (e.g., `Atisa Core Platform`), set your sprint window, and optionally link a GitHub `owner/repo` and milestone email recipients.
- **Teammates**: Tap **Join with Invite Code** and enter the 6-character code shared by the workspace owner. Spaces, hyphens, lowercase letters, and common `0/O` or `1/I` typos are normalized automatically.
- **Invite Sync & Default Role**: Owners can open **Team -> Team Hierarchy & Roles** to copy the invite code, rotate it with one tap, or choose the **Default Join Role** (`Engineer / Editor`, `Observer / Advisor`, or any custom role on those tiers).

### Step 3: Run Your Daily Neurodivergent Focus Loop
1. Open the **Focus** tab and pick your current cognitive capacity: `QUICK · <=10m` (low energy), `FLOW` (steady build), or `DEEP` (architecture/research).
2. If starting feels heavy, tap **2m Start** (`2-Minute Ignition`). The card isolates only the very first unchecked micro-step for 120 seconds to break initiation friction.
3. Read the **IF BLOCKED -> ...** callout if you hit ambiguity or perfectionism.
4. When an unrelated idea pops into your head mid-block, type it into the **Quick Note** bar and hit **Park** — zero required fields, zero context switch.
5. Toggle **Calm** in the top-right corner anytime to hide forecast charts and secondary metrics.
6. Later, open **Tasks** to triage parked thoughts into `Quick <=10m`, `Flow Task`, or `Compliance` with one tap.

### Step 4: Configure Custom Roles & Org-Chart Hierarchy
1. Open **Team -> Custom Roles & Rank Ladder** and tap **New Role**.
2. Set a title (e.g., `ML Lead`, `Finance & Ops`, `Intern`), choose a **Hierarchy Rank (`1–99`)**, pick a base security tier (`Admin`, `Editor`, `Viewer`), and toggle granular permissions including **Manage Runway, Credits & Compliance**.
3. Tap any lower-ranked member's role chip to assign a custom role, set their **Supervisor / Reports to** line (cycle-safe), or remove them. Lower or equal-ranked roles are automatically blocked from modifying higher-ranked teammates.

### Step 5: Track INR/USD Runway, Cloud Credits & India AI Compliance
1. Open the **Ops** tab.
2. Under **Runway**, tap **Set cash** to enter your INR bank balance (formatted in Indian Lakh/Crore notation) and USD-to-INR conversion rate.
3. Tap **Log Burn / Revenue** to add LLM API spend (`$`), GPU compute, SaaS infra, or CA/contractor retainers. Toggle **TDS applicable** (`10% Sec 194J` / `2% Sec 194C`), **18% GST**, or **Udyam MSME vendor** to activate automatic **45-day Sec 43B(h)** payment alerts.
4. Switch to **Cloud Credits** to log Google for Startups, AWS Activate, Azure, NVIDIA Inception, or SISFS grant pools and track remaining balance before expiry.
5. Switch to **India & AI** and tap **Seed 12-Item India AI Compliance Pack** to populate DPDP Act 2023, MCA/ROC (`INC-20A`, `ADT-1`, `DIR-3 KYC`), DPIIT Startup India (`Sec 80-IAC`, IP/NDAs), and GST/LUT (`SAC 998433`) checkpoints.

---

## Engineering DevLog

A chronological record of the engineering problems, root-cause diagnostics, architectural decisions, and verification runs behind **Atisa OS**.

### Entry 01 — Self-Healing Invite Codes & Dual Hierarchy (`Rank 1–100` + Org-Chart)
- **Problem**: Teammates entering a valid 6-character project invite code received `"Invalid invite code"`. Furthermore, the original role system only had three flat strings (`Owner`, `Editor`, `Viewer`) with no custom startup titles, numeric authority ranks, or reporting lines.
- **Root Cause**:
  1. `createProject()` wrote the `/projects/{projectId}` document first and `/project_invites/{inviteCode}` in a separate non-atomic call. Legacy projects created before the invite collection existed — or projects where the second write failed — had an `inviteCode` field on the project document but no lookup entry in `/project_invites`.
  2. Lookups did not normalize ambiguous characters (`0` vs `O`, `1` vs `I`) or handle idempotent re-joins when a user was already a member.
- **Fix & Architecture** ([`ProjectRepository.kt`](./app/src/main/java/com/example/data/firebase/ProjectRepository.kt), [`Models.kt`](./app/src/main/java/com/example/data/model/Models.kt), [`firestore.rules`](./firestore.rules)):
  - Created `ensureProjectInviteSynced(project)` so whenever a workspace member loads a project, the client automatically upserts `/project_invites/{normalizedCode}` in the background.
  - Added `inviteCodeCandidates(rawInput)` to expand `0/O` and `1/I` permutations and added a fallback query against `projects.whereEqualTo("inviteCode", candidate)`.
  - Designed a dual hierarchy system: **Custom Roles** with numeric `Rank 1–100` (`Owner = 100`, default `Admin = 80`, `Editor = 50`, `Viewer = 20`), granular permission flags (`canManageMembers`, `canManageRoles`, `canEditHierarchy`, `canDeleteAnyTask`, `canManageProjectSettings`, `canManageOps`), rank-gated modification checks (`actorRank > targetRank`), and a cycle-safe **Org-Chart** (`reportsTo: Map<String, String>`) validated by `ProjectHierarchy.wouldCreateCycle()`.

### Entry 02 — Re-Architecting into Atisa OS (Neurodivergent Execution Engine)
- **Problem**: Standard agile boards present a 40-row backlog wall, red overdue badges, and brittle daily streaks that trigger task-initiation paralysis and working-memory overload in ADHD, autistic, and dyslexic engineers.
- **Fix & Architecture** ([`FocusDashboardScreen.kt`](./app/src/main/java/com/example/ui/screens/FocusDashboardScreen.kt), [`TasksScreen.kt`](./app/src/main/java/com/example/ui/screens/TasksScreen.kt), [`ClearSprintViewModel.kt`](./app/src/main/java/com/example/viewmodel/ClearSprintViewModel.kt)):
  - **2-Minute Micro-Start Ignition**: Added `startTwoMinuteIgnition()` — a 120-second countdown mode on the Focus card that hides the full checklist and displays only `nextMicroStep` to overcome initiation friction, then transitions into a full focus block.
  - **Spoon / Energy State Routing**: Added `EnergyLevel` (`QUICK_WIN` `<=10m`, `FLOW` `25–45m`, `DEEP_WORK` `60m+`) so builders filter work by their current cognitive capacity rather than an arbitrary priority label.
  - **Gollwitzer Implementation Intentions**: Added `ifStuckPlan` (`"If blocked -> ping @kaustav or ship stub"`) rendered directly inside active focus blocks.
  - **3-Second Working-Memory Parking Lot**: Added `/projects/{id}/brain_dumps` and `QuickBrainDumpBar` on the Focus tab so intrusive mid-sprint thoughts are parked with zero required fields and triaged later into `Quick <=10m`, `Flow Task`, or `Compliance`.
  - **Body-Doubling Presence & Non-Punitive Momentum**: Added self-scoped `activeFocusSessions` on the project document (with a 2-hour TTL filter in `ProjectHierarchy.activeFocusSessions()` to clear stale sessions) and a cumulative, non-resetting `shippedMomentumCount`.

### Entry 03 — Bootstrapped Indian AI Startup Ops (`₹` Lakh/Crore Runway, Cloud Credits & 12-Item Statutory Pack)
- **Problem**: An early-stage bootstrapped Indian AI startup incurs costs in two currencies (`$` USD for OpenAI/Anthropic APIs and GPU nodes; `₹` INR for bank reserves, stipends, and CA retainers) while navigating Indian tax and AI data laws.
- **Fix & Architecture** ([`StartupOpsEngine.kt`](./app/src/main/java/com/example/domain/StartupOpsEngine.kt), [`OpsVaultScreen.kt`](./app/src/main/java/com/example/ui/screens/OpsVaultScreen.kt), [`StartupOpsEngineTest.kt`](./app/src/test/java/com/example/StartupOpsEngineTest.kt)):
  - Built a dual-currency runway engine formatting reserves in Indian Lakh/Crore notation (`₹4.80L`, `₹1.25Cr`) with tabular monospace numerals (`fontFeatureSettings = "tnum"`), computing monthly net burn, AI Compute burn share (`LLM_API` + `GPU_COMPUTE`), and effective runway extended by active cloud credits.
  - Built statutory guards for **Sec 194J (10%) / Sec 194C (1–2%) TDS** withholding and **Income Tax Act Sec 43B(h)** (flagging Udyam-registered MSME vendor invoices approaching the 45-day payment deadline).
  - Created a 1-tap seedable **12-Item India AI Compliance Pack** across four pillars: **DPDP Act 2023 & AI Governance** (PII prompt scrubbing, Sec 6 consent notice, Grievance Officer & 72h CERT-In playbook, open-weight model license audit), **MCA & ROC** (`INC-20A`, `ADT-1`, `DIR-3 KYC`, `AOC-4`/`MGT-7`), **DPIIT Startup India** (recognition & `Sec 80-IAC`, founder/contractor IP assignment & NDA vault), and **GST/LUT & TDS** (`SAC 998433` zero-rated AI export LUT, `GSTR-1`/`GSTR-3B` & `Form 26Q` reconciliation).

### Entry 04 — Cultural Grounding, Zero-Slop Storytelling & Bilingual (`EN` + `বাংলা`) 3D WebGL Site (`b589bf2`)
- **Problem**: Most startup landing pages and READMEs rely on generic LLM buzzwords and decorative gradient noise, while omitting the cultural history behind the product's name.
- **Fix & Architecture** ([`SKILL.md`](./.agents/skills/seo-zero-slop-storytelling/SKILL.md), [`STORY.md`](./STORY.md), [`docs/index.html`](./docs/index.html), [`docs/bn/index.html`](./docs/bn/index.html), [`docs/assets/atisa-3d.js`](./docs/assets/atisa-3d.js)):
  - Authored the workspace skill `seo-zero-slop-storytelling` enforcing a hard banlist against 25+ AI clichés, a 5-beat concrete narrative spine, `SoftwareApplication` + `FAQPage` JSON-LD, and idiomatic Bengali (`চলিত ভাষা`) standards.
  - Wrote the bilingual origin story in [`STORY.md`](./STORY.md) connecting **Atiśa Dīpaṃkara Śrījñāna** of Bikrampur, Bengal to calm engineering execution.
  - Built and deployed the Three.js 3D architectural lamp & orbital horizon product website in both English (`/`) and Bengali (`/bn/`) with `prefers-reduced-motion` accessibility and reciprocal `hreflang` tags (`en`, `bn-IN`, `x-default`).

### Entry 05 — Fixing Google Sign-In (`DEVELOPER_ERROR`) & Provisioning Live Cloud Firestore in `asia-south1` (`647beaa`)
- **Problem**: Tapping **Continue with Google** on physical Android devices failed to authenticate.
- **Root Cause**:
  1. Firebase project `resistance-pinboard-4d765` only had certificate `5d4fd1e2cebf4a4c156aee602b7e4c093ff9b9e3` registered, whereas the distributed APK is signed by `./debug.keystore` (`SHA-1: 98:5F:CD:25:93:4A:E8:AD:38:15:08:AD:AD:C1:85:D0:63:07:4C:E5`). Google Play Services rejected the Credential Manager token exchange with `DEVELOPER_ERROR`.
  2. [`firebase_fallback.xml`](./app/src/main/res/values/firebase_fallback.xml) contained the placeholder `://googleusercontent.com` instead of the Web OAuth client ID.
  3. [`AuthManager.kt`](./app/src/main/java/com/example/data/firebase/AuthManager.kt) used `context as? Activity` (which can fail when wrapped in a `ContextWrapper`) and had no fallback when Play Services `GetSignInWithGoogleOption` was unavailable.
  4. Project `resistance-pinboard-4d765` did not yet have its `(default)` Cloud Firestore database provisioned, while [`firebase_applet_config.xml`](./app/src/main/res/values/firebase_applet_config.xml) still referenced an old AI Studio database ID.
- **Fix & Architecture** ([`AuthManager.kt`](./app/src/main/java/com/example/data/firebase/AuthManager.kt), [`AuthScreen.kt`](./app/src/main/java/com/example/ui/screens/AuthScreen.kt), [`FirebaseProvider.kt`](./app/src/main/java/com/example/data/firebase/FirebaseProvider.kt), [`app/google-services.json`](./app/google-services.json)):
  - Registered the APK's `SHA-1` (`985fcd25934ae8ad381508adadc185d063074ce5`) and `SHA-256` (`03e6d4684e1aade25d71c011f9f61c7370cc53c81b56075996201ce4f2ad3660`) in Firebase project `resistance-pinboard-4d765`, minting Android OAuth 2.0 client `579454920935-vbe6e3s08lcp4303t72542gcfccjttc7.apps.googleusercontent.com` alongside Web OAuth 2.0 client `579454920935-cgm2gd9abn6mgo2qj245lv5gs5bhnk5t.apps.googleusercontent.com`.
  - Upgraded [`AuthManager.kt`](./app/src/main/java/com/example/data/firebase/AuthManager.kt) with `Context.findActivity()`, `resolveWebClientId()`, the **3-tier Google Sign-In cascade** (`GetSignInWithGoogleOption` -> `GetGoogleIdOption` -> `Firebase.auth.startActivityForSignInWithProvider`), and `onEmailSignInOrRegisterClicked()` for direct Email & Password authentication.
  - Enabled `firestore.googleapis.com` and `firebaserules.googleapis.com`, provisioned the live `(default)` Cloud Firestore Native database in `asia-south1` (Mumbai), deployed [`firestore.rules`](./firestore.rules) live (`ruleset: 88ec536a-585c-48d7-a20e-604a60c39d6e`), eliminated all Kotlin deprecation warnings, bumped the app version to `1.1.0` (`versionCode = 2`), rebuilt the APK (`49/49` tasks green), and published it to GitHub Release [`atisa-v1.1.0`](https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.1.0).

### Entry 06 — v1.1.0 UI/UX & RBAC Hardening + Encrypted `devdox` Engineering Hub
- **Problem**: Hands-on testing of `v1.1.0` surfaced 12 concrete friction points: white status bar icons on light surfaces, jargon-heavy labels, crowded Focus cards, truncated tab/metric labels, disappearing `R50` rank tags on long names, overlapping chart captions, inability to add microsteps after completing one, non-expandable role cards, a `50%` half-filled runway bar at `₹0` reserve/burn, and any editor being able to mark someone else's assigned task `DONE`. Separately, team issue tracking and progress logs needed a shared, encrypted GitHub Pages portal updated offline without burning LLM tokens.
- **Fix & Architecture**:
  - **Task Completion RBAC** ([`Models.kt`](./app/src/main/java/com/example/data/model/Models.kt), [`ClearSprintViewModel.kt`](./app/src/main/java/com/example/viewmodel/ClearSprintViewModel.kt), [`TasksScreen.kt`](./app/src/main/java/com/example/ui/screens/TasksScreen.kt), [`FocusDashboardScreen.kt`](./app/src/main/java/com/example/ui/screens/FocusDashboardScreen.kt), [`firestore.rules`](./firestore.rules)): Restricted `DONE` transitions to the assigned member or workspace Owner (`Project.canCompleteTask` + `canCompleteTask` Firestore rule), verified in [`ProjectPermissionTest.kt`](./app/src/test/java/com/example/ProjectPermissionTest.kt) and [`firestore.test.js`](./firestore.test.js).
  - **UI/UX & Functionality Fixes** ([`MainActivity.kt`](./app/src/main/java/com/example/MainActivity.kt), [`StartupOpsEngine.kt`](./app/src/main/java/com/example/domain/StartupOpsEngine.kt), [`TeamHubScreen.kt`](./app/src/main/java/com/example/ui/screens/TeamHubScreen.kt), [`SprintForecastCard.kt`](./app/src/main/java/com/example/ui/components/SprintForecastCard.kt)): Enabled light status bar icons (`isAppearanceLightStatusBars = true`), added inline `"Add next microstep…"` inputs (`addSubstep`), made role cards expandable with full permission lists and a member role dialog, fixed `runwayHorizonFraction` to return `0f` at `₹0` reserve/burn, simplified labels (`Quick Note`, `Runway`, `Set cash`), added a dismissible onboarding tip, and fixed rank-tag and chart-caption layout.
  - **Encrypted `devdox` Hub & Zero-Token Sync** ([`docs/devdox/`](./docs/devdox/login.html), [`scripts/doc-sync.mjs`](./scripts/doc-sync.mjs), [`.githooks/post-commit`](./.githooks/post-commit)): Built modular pages (`login.html`, `index.html`, `issues.html`, `telemetry.html`, `logs.html`) decrypted client-side via Web Crypto (`PBKDF2-SHA256` + `AES-256-GCM`) from `docs/devdox/data.enc.json`, synced offline on every commit from `private/devdox-data.json`.

### Entry 07 — Hierarchical Task-Assignment Approval, Zero-Trust Local Backups & Firestore Rules Optimization
- **Problem**: Multi-team org-charts require distinct rules when assigning tasks down a subtree, across subtrees, or upward to a manager, as well as Owner sign-off for schedule changes and zero-cost/zero-trust offline backups & notifications. Separately, repeated `get()` helper calls in [`firestore.rules`](./firestore.rules) hit Firestore's 1,000-expression evaluation cap under the emulator suite.
- **Fix & Architecture**:
  - **Hierarchy Approval Engine** ([`HierarchyApprovalEngine.kt`](./app/src/main/java/com/example/domain/HierarchyApprovalEngine.kt), [`Models.kt`](./app/src/main/java/com/example/data/model/Models.kt)):
    - **Direct Subtree & Unrestricted Subtree Roots**: `U` can assign directly within `U`'s subtree; any subtree root has unrestricted completion/management authority inside their own subtree, while Workspace Owner/CEO stays unrestricted globally.
    - **Cross-Subtree Requests (`X` & `W`)**: Routes cross-subtree assignments to the assignee's immediate manager `X` and lowest common ancestor `W`, preserving stakeholder visibility across `[U, V, X, W]`. On any disagreement, **`W` overrides `X`**.
    - **Upward Assignment**: Routed as a separate `UPWARD_REQUEST` category accepted directly by `V`, granting task-scoped completion/tracking authority to `U` for that task only while leaving `V`'s broader authority normal.
    - **Priority-Gated Schedule Changes**: Postponement and preponement requests require Workspace Owner approval (`canApproveScheduleChange`).
  - **Zero-Trust Encrypted Backup & Zero-Cost Notifications** ([`LocalVaultBackupCodec.kt`](./app/src/main/java/com/example/data/backup/LocalVaultBackupCodec.kt), [`StakeholderNotifier.kt`](./app/src/main/java/com/example/notifications/StakeholderNotifier.kt)): Added WhatsApp-style `PBKDF2-SHA256` + `AES-256-GCM` workspace snapshot export/restore and local Android stakeholder notifications (`task_requests` + `notifications` subcollections) without paid backend infrastructure.
  - **Firestore Rules Optimization** ([`firestore.rules`](./firestore.rules)): Refactored `/projects/{projectId}` (`canUpdateProjectDoc`) and `/tasks/{taskId}` (`canUpdateTaskDoc`) into single-fetch `let`-bound helpers with denormalized `memberAncestors` lookups (`isSubtreeRootIn`), eliminating all `1000 expressions` limit errors and enforcing `task_requests` and `notifications` RBAC.
  - **`v1.1.1` Hotfix Release (`versionCode = 3`)**: Shipped all 12 `v1.1.0` UI/UX & functionality fixes, task-completion locking, hierarchy approval engine, zero-trust backup codec, zero-cost notifications, encrypted `devdox` hub, and optimized Firestore rules to `main` and GitHub Release [`atisa-v1.1.1`](https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.1.1) (`sha256:198ca1ca1f1fec0492647390df8ba25f6910699334685443d697c4cde1275b71`).

### Entry 08 — V3 Stabilization Wave 1: Focus Timer Sync (`BUG-03`) & Zero-Reserve Runway Bar (`BUG-12`)
- **Problem**: Two state-to-UI mismatches surfaced under the V3 stabilization audit: selecting a task on the Focus tab left the idle countdown timer stuck at a hardcoded `15:00` instead of matching the task's duration, and the Ops survival horizon progress bar rendered `50%` filled (or clamped to `2%`) even when cash reserve was `₹0` (`0m` runway).
- **Fixes**:
  - **`BUG-03` (Focus Timer Desync)** ([`ClearSprintViewModel.kt`](./app/src/main/java/com/example/viewmodel/ClearSprintViewModel.kt), [`FocusDashboardScreen.kt`](./app/src/main/java/com/example/ui/screens/FocusDashboardScreen.kt)): Synced the Focus screen countdown timer (`totalSeconds` and `remainingSeconds`) with the selected task's duration whenever the timer is idle — not running and not in `2m Start` ignition. A `10m` task now reads `10:00`, not `15:00`.
  - **`BUG-12` (Zero-Reserve Runway Progress Bar)** ([`StartupOpsEngine.kt`](./app/src/main/java/com/example/domain/StartupOpsEngine.kt), [`OpsVaultScreen.kt`](./app/src/main/java/com/example/ui/screens/OpsVaultScreen.kt), [`StartupOpsEngineTest.kt`](./app/src/test/java/com/example/StartupOpsEngineTest.kt)): Updated `StartupOpsSummary.runwayHorizonFraction` to return `0f` whenever `cashReserveInr <= 0.0` (covering both `₹0` burn and positive burn), guarded the filled progress bar `Box` in `RunwayHeroCard` behind `runwayFraction > 0f`, and added regression coverage in `StartupOpsEngineTest`.

### Entry 09 — V3 Stabilization Wave 1: Search Status Icons (`BUG-14`), Active Filter (`BUG-09`), Title Validation (`BUG-10`) & Team Hub Masking (`BUG-19`)
- **Problem**: Four smaller defects told users the wrong thing or showed too much: Global Search marked every task with a green checkmark, including `To Do` work; the Execution Board mixed `Done` tasks into its default list; the task form accepted blank or one-character titles; and Team Hub printed the workspace invite code and the signed-in email in plain text on the main screen.
- **Fixes**:
  - **`BUG-14` (Search Status Icons)** ([`SearchScreen.kt`](./app/src/main/java/com/example/ui/screens/SearchScreen.kt)): The leading icon now checks task status. Only `Done` tasks get the green checkmark; `To Do` and `Doing` tasks show an open circle.
  - **`BUG-09` (Active Default Filter)** ([`TasksScreen.kt`](./app/src/main/java/com/example/ui/screens/TasksScreen.kt), [`ClearSprintViewModel.kt`](./app/src/main/java/com/example/viewmodel/ClearSprintViewModel.kt)): The Execution Board opens on an `Active` filter pill that hides completed work. `Done` tasks appear only under `All` or `Done`.
  - **`BUG-10` (Task Title Validation)** ([`ClearSprintViewModel.kt`](./app/src/main/java/com/example/viewmodel/ClearSprintViewModel.kt), [`TasksScreen.kt`](./app/src/main/java/com/example/ui/screens/TasksScreen.kt)): Titles are trimmed on submit, and save stays disabled until the trimmed title has at least 2 characters.
  - **`BUG-19` (Invite Code & Email Masking)** ([`TeamHubScreen.kt`](./app/src/main/java/com/example/ui/screens/TeamHubScreen.kt)): The invite code renders as `••••••` until the user taps the eye toggle, with a 1-tap copy button beside it. The header email is masked instead of printed in full.

### Entry 10 — V3 Stabilization Wave 2: Single-File Compose Layout, Truncation & FAB Clearance Fixes
- **Problem**: Narrow viewports exposed 12 UI/layout defects across all five tabs and the forecast card: the Focus `Ship` button wrapped mid-word, the `+` FAB covered the `Park` button, the last task card, and the queued task list, `MOMENTUM` showed an orphaned separator dot, horizontal filter pills clipped at the right edge, Ops sub-tabs/KPIs/buttons truncated or grew asymmetric, the Search bar was oversized, Team Hub's segment tab and bottom member row clipped, and the Pace & Forecast chart collided `"Target 13%"` vertically (`T/a/r/g/e/t`) alongside `"1 focus blocks/day"` grammar.
- **Fixes**:
  - **[`FocusDashboardScreen.kt`](./app/src/main/java/com/example/ui/screens/FocusDashboardScreen.kt)** (`BUG-01`/`BUG-02`/`BUG-04`/`BUG-06`/`BUG-07`/`BUG-22`): Locked `"Ship"` to a single line, kept `MOMENTUM` metadata free of orphaned dots, added trailing `contentPadding` to filter pills, and added bottom/end clearance so the `Park` button and upcoming queue clear the `+` FAB.
  - **[`TasksScreen.kt`](./app/src/main/java/com/example/ui/screens/TasksScreen.kt)** (`BUG-08`): Added `88.dp` bottom `contentPadding` to the task `LazyColumn` so the final card scrolls above the `+` FAB.
  - **[`OpsVaultScreen.kt`](./app/src/main/java/com/example/ui/screens/OpsVaultScreen.kt)** (`BUG-11`, `BUG-13`): Shortened sub-tabs (`Runway`, `Credits`, `India & AI`), KPI headers (`Reserve`, `Net Burn`, `AI Spend`), and action buttons (`Set Cash`, `Log Burn`) to single-line labels with balanced column weights and matching `minHeight`.
  - **[`SearchScreen.kt`](./app/src/main/java/com/example/ui/screens/SearchScreen.kt)** (`BUG-15`, `BUG-16`): Added trailing `LazyRow` `contentPadding` (`24.dp`) for the 4th filter pill and constrained the search bar to a standard `56.dp` single-line `OutlinedTextField`.
  - **[`TeamHubScreen.kt`](./app/src/main/java/com/example/ui/screens/TeamHubScreen.kt)** (`BUG-17`, `BUG-18`): Shortened the right segment tab label, gave member role subtitles `Modifier.weight(1f)`, and added `88.dp` bottom `contentPadding` so the last member row clears the navigation bar.
  - **[`SprintForecastCard.kt`](./app/src/main/java/com/example/ui/components/SprintForecastCard.kt)** (`BUG-20`, `BUG-21`, `BUG-22`): Moved the legend and `"Target 13%"` badge into a dedicated `SpaceBetween` `Row` above the chart canvas with `softWrap = false`, shortened KPI headers (`Finish`, `Focus`, `Daily Pace`), and fixed singular/plural formatting (`1 focus block/day`).

---

## Developer Setup & Verification

### Live Firebase & Cloud Firestore Configuration
The repository is pre-configured against Firebase project **`resistance-pinboard-4d765`**:
- **Cloud Firestore Database**: `(default)` Native database provisioned in **`asia-south1` (Mumbai)** (see [`firebase_applet_config.xml`](./app/src/main/res/values/firebase_applet_config.xml) and [`FirebaseProvider.kt`](./app/src/main/java/com/example/data/firebase/FirebaseProvider.kt)).
- **Registered OAuth 2.0 Clients** ([`app/google-services.json`](./app/google-services.json)):
  - Android OAuth Client (`com.example`, `debug.keystore` SHA-1 `98:5F:CD:25:93:4A:E8:AD:38:15:08:AD:AD:C1:85:D0:63:07:4C:E5`): `579454920935-vbe6e3s08lcp4303t72542gcfccjttc7.apps.googleusercontent.com`
  - Web OAuth 2.0 Client (`client_type: 3`): `579454920935-cgm2gd9abn6mgo2qj245lv5gs5bhnk5t.apps.googleusercontent.com`
- **Deploy Updated Firestore Security Rules**:
  Whenever you modify [`firestore.rules`](./firestore.rules), deploy them to the `(default)` database:

  ```bash
  firebase deploy --only firestore:rules
  ```

### Run Unit Tests & Build Locally
Requires **JDK 21**, **Gradle 9.3.1**, and **Android SDK Platform 36.1**:

```bash
# Run all Kotlin & Robolectric unit tests + build the signed debug APK
gradle testDebugUnitTest assembleDebug --stacktrace

# Run Firestore security rules tests against the local emulator
npx firebase-tools emulators:exec --only firestore "node --test firestore.test.js"

# Run zero-token doc-sync & encryption tests
node --test scripts/doc-sync.test.mjs
```

### Test Suites Included
- [`StartupOpsEngineTest.kt`](./app/src/test/java/com/example/StartupOpsEngineTest.kt) — Indian Lakh/Crore formatting, dual-currency runway, 0% empty-state horizon, cloud credit expiry, TDS, MSME 45-day alerts, and 12-item compliance seed coverage.
- [`ProjectPermissionTest.kt`](./app/src/test/java/com/example/ProjectPermissionTest.kt) — Owner, assignee, and subtree-root task completion rules (`Project.canCompleteTask`).
- [`HierarchyApprovalAndBackupTest.kt`](./app/src/test/java/com/example/HierarchyApprovalAndBackupTest.kt) — Direct subtree assignment, cross-subtree `X`/`W` routing & `W`-override resolution, upward delegation scoped authority, Owner schedule gate, and `PBKDF2+AES-256-GCM` local vault backup codec.
- [`RoleHierarchyAndInviteTest.kt`](./app/src/test/java/com/example/RoleHierarchyAndInviteTest.kt) — Invite code normalization, numeric rank protection, cycle-safe org-chart reporting, `canManageOps`, `EnergyLevel`, and body-doubling TTL.
- [`SprintForecastEngineTest.kt`](./app/src/test/java/com/example/SprintForecastEngineTest.kt) — Velocity projection and delay risk detection.
- [`firestore.test.js`](./firestore.test.js) — Firestore emulator RBAC, anti-escalation, subtree-root, upward-delegation, `task_requests`, and `notifications` security rules tests.
- [`scripts/doc-sync.test.mjs`](./scripts/doc-sync.test.mjs) — Offline `devdox` data retention and `AES-256-GCM` encryption/decryption round-trip tests.
