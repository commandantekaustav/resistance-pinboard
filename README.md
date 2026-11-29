# Atisa OS

**Calm execution, team hierarchy, INR/USD runway, and India AI compliance — built for early-stage bootstrapped AI startups and neurodivergent builders.**

- **Product Website (English)**: https://commandantekaustav.github.io/resistance-pinboard/
- **বাংলা সংস্করণ (Bengali Website)**: https://commandantekaustav.github.io/resistance-pinboard/bn/
- **Download Latest Android APK (`v1.0.0`)**: https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.0.0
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

### Step 1: Install the Android App
1. Download `atisa-os-debug.apk` from the [GitHub Releases page](https://github.com/commandantekaustav/resistance-pinboard/releases/tag/atisa-v1.0.0) on your Android device (Android 7.0+ / API 24+).
2. Open the APK and allow installation from your browser/file manager if prompted.
3. Launch **Atisa** and tap **Continue with Google** to sign in with your Firebase-backed Google account.

### Step 2: Create a Workspace or Join a Team
- **Founders**: Tap **Create Atisa Workspace**, name your product stream (e.g., `Atisa Core Platform`), set your sprint window, and optionally link a GitHub `owner/repo` and milestone email recipients.
- **Teammates**: Tap **Join with Invite Code** and enter the 6-character code shared by the workspace owner. Spaces, hyphens, lowercase letters, and common `0/O` or `1/I` typos are normalized automatically.
- **Invite Sync & Default Role**: Owners can open **Team -> Team Hierarchy & Roles** to copy the invite code, rotate it with one tap, or choose the **Default Join Role** (`Engineer / Editor`, `Observer / Advisor`, or any custom role on those tiers).

### Step 3: Run Your Daily Neurodivergent Focus Loop
1. Open the **Focus** tab and pick your current cognitive capacity: `QUICK · <=10m` (low energy), `FLOW` (steady build), or `DEEP` (architecture/research).
2. If starting feels heavy, tap **2m Start** (`2-Minute Ignition`). The card isolates only the very first unchecked micro-step for 120 seconds to break initiation friction.
3. Read the **IF BLOCKED -> ...** callout if you hit ambiguity or perfectionism.
4. When an unrelated idea pops into your head mid-block, type it into the **Working-Memory Parking Lot** bar and hit **Park** — zero required fields, zero context switch.
5. Toggle **Calm** in the top-right corner anytime to hide forecast charts and secondary metrics.
6. Later, open **Tasks** to triage parked thoughts into `Quick <=10m`, `Flow Task`, or `Compliance` with one tap.

### Step 4: Configure Custom Roles & Org-Chart Hierarchy
1. Open **Team -> Custom Roles & Rank Ladder** and tap **New Role**.
2. Set a title (e.g., `ML Lead`, `Finance & Ops`, `Intern`), choose a **Hierarchy Rank (`1–99`)**, pick a base security tier (`Admin`, `Editor`, `Viewer`), and toggle granular permissions including **Manage Runway, Credits & Compliance**.
3. Tap any lower-ranked member's role chip to assign a custom role, set their **Supervisor / Reports to** line (cycle-safe), or remove them. Lower or equal-ranked roles are automatically blocked from modifying higher-ranked teammates.

### Step 5: Track INR/USD Runway, Cloud Credits & India AI Compliance
1. Open the **Ops** tab.
2. Under **Runway & Burn**, tap **Set Cash Reserve** to enter your INR bank balance (formatted in Indian Lakh/Crore notation) and USD-to-INR conversion rate.
3. Tap **Log Burn / Revenue** to add LLM API spend (`$`), GPU compute, SaaS infra, or CA/contractor retainers. Toggle **TDS applicable** (`10% Sec 194J` / `2% Sec 194C`), **18% GST**, or **Udyam MSME vendor** to activate automatic **45-day Sec 43B(h)** payment alerts.
4. Switch to **Cloud Credits** to log Google for Startups, AWS Activate, Azure, NVIDIA Inception, or SISFS grant pools and track remaining balance before expiry.
5. Switch to **India & AI** and tap **Seed 12-Item India AI Compliance Pack** to populate DPDP Act 2023, MCA/ROC (`INC-20A`, `ADT-1`, `DIR-3 KYC`), DPIIT Startup India (`Sec 80-IAC`, IP/NDAs), and GST/LUT (`SAC 998433`) checkpoints.

---

## Developer Setup & Verification

### Deploy Firestore Security Rules
Before inviting teammates to a live Firebase project, deploy the strict RBAC rules in [`firestore.rules`](./firestore.rules):

```bash
firebase deploy --only firestore:rules
```

### Run Unit Tests & Build Locally
Requires **JDK 21**, **Gradle 9.3.1**, and **Android SDK Platform 36.1**:

```bash
# Run all Kotlin & Robolectric unit tests
gradle testDebugUnitTest --stacktrace

# Build the signed debug APK
gradle assembleDebug --stacktrace
```

### Test Suites Included
- [`StartupOpsEngineTest.kt`](./app/src/test/java/com/example/StartupOpsEngineTest.kt) — Indian Lakh/Crore formatting, dual-currency runway, cloud credit expiry, TDS, MSME 45-day alerts, and 12-item compliance seed coverage.
- [`RoleHierarchyAndInviteTest.kt`](./app/src/test/java/com/example/RoleHierarchyAndInviteTest.kt) — Invite code normalization, numeric rank protection, cycle-safe org-chart reporting, `canManageOps`, `EnergyLevel`, and body-doubling TTL.
- [`SprintForecastEngineTest.kt`](./app/src/test/java/com/example/SprintForecastEngineTest.kt) — Velocity projection and delay risk detection.
- [`firestore.test.js`](./firestore.test.js) — Firestore emulator RBAC and anti-escalation tests across `/projects`, `/tasks`, `/files`, `/ledger`, `/compliance`, and `/brain_dumps`.
