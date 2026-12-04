# Atisa BOS — Consolidated V3 Stabilization Backlog (v1.1.1 -> v1.0.0 Launch)

> **Execution Rules for Antigravity:**
> - **Feature Freeze:** Do NOT add new features, new Firestore fields, or new screens.
> - **Wave 1 (Sequential Only):** Fix state & logic bugs one by one (`1 bug = 1 commit = /clear`). Run `gradle testDebugUnitTest --stacktrace` after each fix.
> - **Wave 2 (Parallel / 1-File Scope):** UI/layout fixes are isolated to single Compose files and safe for parallel execution or junior PRs.

---

## Wave 1: State, Logic & Privacy Bugs (Sequential — High Priority)

- [x] ### [BUG-03 / BUG-05] Focus Timer Desync (Hardcoded 15:00 Remaining)
  - **Severity:** P2 - High
  - **Target Files:** `Models.kt`, `ClearSprintViewModel.kt`, `FocusDashboardScreen.kt`
  - **Issue:** Task metadata displays `FLOW · 10m` or `QUICK · ≤10m · 10m`, but the countdown timer remains fixed at `15:00 REMAINING` instead of syncing with the active task's duration.
  - **Acceptance Criteria:**
    - Selecting or switching to a `10m` task sets `totalSeconds` and `remainingSeconds` to `600` (`10:00`) whenever the timer is idle (not running and not in `2m Start` ignition).
    - Unit test added verifying `10m` task selection sets timer state to `600` seconds.
  - **Resolution:** Synced Focus screen countdown timer (`totalSeconds` and `remainingSeconds`) with the selected task duration when idle. Recorded in `README.md` DevLog Entry 08.

- [x] ### [BUG-12] Empty Runway Progress Bar Renders at 50% Filled
  - **Severity:** P2 - High
  - **Target Files:** `StartupOpsEngine.kt`, `OpsVaultScreen.kt`, `StartupOpsEngineTest.kt`
  - **Issue:** On the Ops screen, the survival horizon progress bar renders at **50% filled** even when Cash Reserve is `₹0` and the label reads `0m`.
  - **Acceptance Criteria:**
    - `runwayHorizonFraction()` returns `0f` when cash reserve and net burn are `₹0` (or reserve is `₹0`).
    - Progress bar renders completely empty (`0%`) at `₹0` reserve.
  - **Resolution:** Updated `StartupOpsSummary.runwayHorizonFraction` to return `0f` when `cashReserveInr <= 0.0` (both `₹0` burn and positive burn), guarded the filled bar in `OpsVaultScreen.kt` behind `runwayFraction > 0f`, and added regression coverage in `StartupOpsEngineTest.kt`. Recorded in `README.md` DevLog Entry 08.

- [x] ### [BUG-14] Global Search Displays Green Checkmarks for Incomplete ("To Do") Tasks
  - **Severity:** P2 - High
  - **Target Files:** `SearchScreen.kt`
  - **Issue:** All task items in Global Search render a completed green checkmark icon regardless of status (`To Do` tasks appear as `Done`).
  - **Acceptance Criteria:**
    - Search result leading icon checks `task.status == TaskStatus.DONE` (or equivalent completion boolean): renders green checkmark **only** for `Done` tasks and an open circle/pending icon for `To Do` / `Doing`.

- [x] ### [BUG-09] Missing "Done" Filter Pill on Execution Board
  - **Severity:** P3 - Medium
  - **Target Files:** `TasksScreen.kt`, `ClearSprintViewModel.kt`
  - **Issue:** Completed (`Done`) tasks appear inside the default `All` list on the Execution Board without a dedicated `Done` filter pill in the top filter bar.
  - **Acceptance Criteria:**
    - Add a `Done` filter chip to the Tasks filter row and exclude `Done` tasks from the default active view unless `All` or `Done` is selected.

- [x] ### [BUG-10] Missing Input Validation on Task Creation
  - **Severity:** P3 - Medium
  - **Target Files:** `ClearSprintViewModel.kt`, `TasksScreen.kt`
  - **Issue:** Blank/whitespace-only or junk placeholder entries can be submitted without validation.
  - **Acceptance Criteria:**
    - Trim task titles on submit; disable save/submit button when `title.trim().isEmpty()` (or `< 2` characters).

- [ ] ### [BUG-19] Plain-Text Exposure of Workspace Invite Code & Personal Email
  - **Severity:** P2 - High (Privacy)
  - **Target Files:** `TeamHubScreen.kt`
  - **Issue:** Active workspace invite code (`79JLP3`) and user's personal email are displayed directly in plain text on the primary `Team & Controls` screen.
  - **Acceptance Criteria:**
    - Mask invite code by default (`••••••`) with an eye toggle icon to reveal and a 1-tap copy button.
    - Hide or truncate/mask raw personal email on the top header.

---

## Wave 2: UI Overlaps, Truncation & Layout Alignment (Single-File Scope)

- [ ] ### [BUG-01 / BUG-06] "Ship" Action Button Wraps & Truncates (`"Shi"` / `"n"`)
  - **Severity:** P2 - High
  - **Target File:** `FocusDashboardScreen.kt`
  - **Issue:** Inside the active Focus card, the primary completion button label wraps onto two lines and clips (`"Shi"` / `"n"` instead of `"Ship"`).
  - **Acceptance Criteria:** Set `maxLines = 1`, `softWrap = false`, and give the button sufficient horizontal width/padding so `"Ship"` renders on a single line.

- [ ] ### [BUG-02 / BUG-06] Floating "+" Button Overlaps Working-Memory "Park" Button
  - **Severity:** P2 - High
  - **Target File:** `FocusDashboardScreen.kt`
  - **Issue:** The bottom-right floating `+` action button collides with and obscures the `Park` submit button (`"Pa"` visible) inside the Working-Memory Parking Lot bar.
  - **Acceptance Criteria:** Add bottom/end clearance or hide/reposition the `+` FAB on the Focus tab so the `Park` button is 100% unobstructed and tappable.

- [ ] ### [BUG-04 / BUG-07] Stray Dot Above "MOMENTUM" & Clipped 4th Filter Pill
  - **Severity:** P3 - Medium
  - **Target File:** `FocusDashboardScreen.kt`
  - **Issue:** A stray separator dot renders above `"MOMENTUM 33"` / `"MOMENTUM 36"` when wrapping onto two lines, and the 4th horizontal state filter pill on the right is clipped without scroll affordance.
  - **Acceptance Criteria:** Keep header metadata cleanly aligned without orphaned dots; add trailing `contentPadding` (`16.dp`) to the `LazyRow` of filter pills so the 4th pill scrolls cleanly into view.

- [ ] ### [BUG-08] Floating "+" Button Overlaps Last Task Card on Execution Board
  - **Severity:** P2 - High
  - **Target File:** `TasksScreen.kt`
  - **Issue:** Bottom-right floating `+` button covers the bottom task card, truncating its `Target:` field.
  - **Acceptance Criteria:** Add `contentPadding = PaddingValues(bottom = 88.dp)` to the Tasks `LazyColumn` so the final card scrolls completely above the FAB.

- [ ] ### [BUG-11] Mid-Word Truncation on Ops Sub-Tabs & KPI Labels
  - **Severity:** P2 - High
  - **Target File:** `OpsVaultScreen.kt`
  - **Issue:** Sub-navigation tabs and metric card headers truncate mid-word (`"Runway & ..."`, `"Cloud Cred..."`, `"CASH RES..."`, `"NET BURN..."`, `"AI COMPU..."`).
  - **Acceptance Criteria:** Use concise single-line labels (`Runway`, `Credits`, `India & AI`; `Reserve`, `Net Burn`, `AI Spend`) with `maxLines = 1` and balanced column weights.

- [ ] ### [BUG-13] Asymmetric Height on Ops Action Buttons
  - **Severity:** P4 - Low
  - **Target File:** `OpsVaultScreen.kt`
  - **Issue:** `"Log Burn / Revenue"` wraps onto 3 lines, making it noticeably taller than the adjacent `"Set Cash Reserve"` button.
  - **Acceptance Criteria:** Use concise labels (`"Set Cash"` and `"Log Burn"`) with `maxLines = 1` and equal `Modifier.weight(1f)` + matching `minHeight`.

- [ ] ### [BUG-15] Clipped 4th Category Filter Pill on Search Screen
  - **Severity:** P3 - Medium
  - **Target File:** `SearchScreen.kt`
  - **Issue:** The 4th category filter pill (`"Co..."` / `Compliance`) is abruptly cut off at the right viewport edge.
  - **Acceptance Criteria:** Add horizontal `LazyRow` padding (`contentPadding = PaddingValues(end = 24.dp)`) or shorten label so all filter pills scroll smoothly without hard clipping.

- [ ] ### [BUG-16] Oversized Search Input Box Height
  - **Severity:** P4 - Low
  - **Target File:** `SearchScreen.kt`
  - **Issue:** The Global Search input box is disproportionately tall relative to its placeholder text, pushing result cards down.
  - **Acceptance Criteria:** Constrain the search bar to a standard single-line `OutlinedTextField` height (`56.dp`) with concise single-line placeholder text.

- [ ] ### [BUG-17] Truncated Segment Tab & Role Subtitles on Team Screen
  - **Severity:** P3 - Medium
  - **Target File:** `TeamHubScreen.kt`
  - **Issue:** Top-right segment tab (`"Focus & Wi..."`) and member role subtitles (`"Top of hierarchy · Foun..."`, `"Reports to K..."`) truncate prematurely.
  - **Acceptance Criteria:** Shorten top segment label to `"Widget"` (or `"Focus & Widget"` in a scrollable tab row) and give member subtitle text `Modifier.weight(1f)` so role lines don't clip unnecessarily.

- [ ] ### [BUG-18] Bottom Team Member Row Clipped Behind Navigation Bar
  - **Severity:** P3 - Medium
  - **Target File:** `TeamHubScreen.kt`
  - **Issue:** The 3rd team member row (`"Sagnik"`) and its role badge are partially hidden behind the fixed bottom navigation bar.
  - **Acceptance Criteria:** Add `contentPadding = PaddingValues(bottom = 88.dp)` to the `TeamHubScreen` scrollable container.

- [ ] ### [BUG-20] Critical Vertical Text Collision on Pace & Forecast Chart (`T/a/r/g/e/t 13%`)
  - **Severity:** P1 - Critical
  - **Target File:** `SprintForecastCard.kt`
  - **Issue:** Chart caption text collides with the right-hand label inside a constrained `Row`, forcing `"Target 13%"` to render vertically one character per line (`T / a / r / g / e / t / 1 / 3 / %`).
  - **Acceptance Criteria:** Move the `"Ideal pace (dashed) vs. actual momentum"` legend and `"Target 13%"` badge into a dedicated `Row(horizontalArrangement = Arrangement.SpaceBetween)` **above** the chart canvas with `softWrap = false`.

- [ ] ### [BUG-21] Truncated KPI Card Headers & Values on Pace & Forecast Card
  - **Severity:** P2 - High
  - **Target File:** `SprintForecastCard.kt`
  - **Issue:** All three KPI card headers and values truncate (`"EST. FIN..."`, `"FOCUS BU..."`, `"DAILY PA..."`, `"1 block..."`).
  - **Acceptance Criteria:** Use concise single-line KPI labels (`Finish`, `Focus`, `Daily Pace`) and compact values (`1 block/d`) with `maxLines = 1`.

- [ ] ### [BUG-22] Pluralization Grammar Bug & FAB Overlap on Upcoming Queue
  - **Severity:** P3 - Medium
  - **Target File:** `SprintForecastCard.kt` / `FocusDashboardScreen.kt`
  - **Issue:** Copy reads `"1 focus blocks/day"` when count is `1`, and the floating `+` button obscures the second queued task (`"d3qj"`) at the bottom.
  - **Acceptance Criteria:**
    - Fix singular/plural string formatting: `if (blocks == 1) "1 focus block/day" else "$blocks focus blocks/day"`.
    - Add bottom scroll padding (`88.dp`) so the queued task list clears the floating `+` button.
