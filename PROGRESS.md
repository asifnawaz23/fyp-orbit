# Development log

Current state: **P0–P5 implemented**, plus the staff registration portal, the redesign (welcome splash, student-orbit logo,
light/dark mode) and the Java lab concurrency classes. Verified on the PC, the Firebase Emulator Suite, the Android emulator
and a physical phone (Infinix X625C, Android 9). Pending: two-device Jitsi call, QR scan with the real camera, FCM push
(hosted).
Next work: P6 (defense scheduling, rubric and milestone grades, workload, badges, analytics, PDF export).

| Date | Phase | Command or action | Observed result | Remaining work |
|---|---|---|---|---|
| 2026-12-05 | Setup | Scaffolded Java/XML app `com.fyporbit.app`, Gradle 8.11.1 wrapper, AGP 8.9.1, compileSdk 36, minSdk 24, JDK = Android Studio JBR 21 | Gradle sync OK | — |
| 2026-12-05 | P0 | `.\gradlew.bat assembleDebug` | BUILD SUCCESSFUL, `app/build/outputs/apk/debug/app-debug.apk` (11.4 MB) | Phone check |
| 2026-12-05 | P0/P1 | `.\gradlew.bat testDebugUnitTest` | 28 tests, 0 failures | — |
| 2026-12-05 | P0/P1 | `.\gradlew.bat lintDebug` | 0 errors, 0 warnings (after fixing 1 RecyclerView error and 3 warnings) | — |
| 2026-12-05 | P1 | `cd tools/rules-tests; npm test` (Firestore emulator 1.19.8) | 5/5 rules tests pass | — |
| 2026-12-05 | P1 | `node tools/seed/seed-emulator.mjs` on local Auth + Firestore emulators | 7 fictional accounts seeded | — |
| 2026-12-05 | P1 | REST checks against emulator with real ID tokens | committee reads own profile 200 (role=committee); student reads committee profile 403; student PATCH role→committee 403; wrong password 400 INVALID_PASSWORD | — |
| 2026-12-05 | P0 | Start Android emulator `Pixel_7` | **FAILED**: "not enough disk space" — C: drive has 1.2 GB free | Free space (≈8 GB) or use the physical Pixel 7 |
| 2026-12-05 | P0 | `.\gradlew.bat connectedDebugAndroidTest` (`LoginActivityTest`) | Pending at that time (no device) → later PASS on AVD, see below | — |
| 2026-12-05 | P1 | Hosted Firebase project | **Pending** — owner creates project and `google-services.json` | — |
| 2026-12-05 | P2 | Rules tests `cd tools/rules-tests; npm test` (Firestore + Storage emulators) | 19/19 pass: profiles, create/join group, invite listing denied, full group, v1→changes→v2→approve, revisions immutable, stale review refused, self-approval refused, group isolation, assignment, cap enforced, last-slot race (exactly one wins), reassignment revokes old supervisor, PDF type/size/outsider/frozen rules | — |
| 2026-12-05 | P2 | `.\gradlew.bat testDebugUnitTest` | 49 tests, 0 failures (new: ProposalModelTest 12, ProposalValidatorTest 9) | — |
| 2026-12-05 | P2 | `.\gradlew.bat lintDebug` | 0 errors, 0 warnings (fixed DefaultLocale ×2, UselessParent ×3, TooDeepLayout ×1) | — |
| 2026-12-05 | P0+P2 | Android emulator started after disk space rose to 2.6 GB (`emulator -avd Pixel_7 -read-only`) | Booted Android 16 | — |
| 2026-12-05 | P0+P2 | `.\gradlew.bat connectedDebugAndroidTest` on Pixel_7 AVD + local Firebase emulators + seed | 2/2 pass: `LoginActivityTest.emptyEmail_showsInlineError`, `P2FlowTest.studentCommitteeSupervisorFlow` (2 new students, join retry, v1 with PDF, duplicate refused, changes requested, v2, stale review refused, approve, assign within cap, supervisor sees group) | — |
| 2026-12-05 | P2 | Manual walk-through on the AVD via adb (screenshots taken) | Login 3D screen, inline errors, student dashboard, create group, proposal form validation, submit v1, committee queue → request changes, student sees remark + Revise (pre-filled) → v2, committee approve → allocation dialog with live loads (0/3, 1/3) → assign → supervisor2 sees group | — |
| 2026-12-05 | P2 | Bug found in walk-through: "You are not allowed to do this." right after creating a group | Cause: listener reacted to the local unconfirmed write. Fixed in `FirestoreGroupRepository.observeMyGroup` (ignore pending writes, listen with `MetadataChanges.INCLUDE`); re-verified on AVD, error gone | — |
| 2026-12-05 | P0+P1 | **Physical phone** Infinix X625C, Android 9 (API 28), USB: `adb reverse` 9099/8080/9199, `.\gradlew.bat installDebug -PfypOrbit.emulatorHost=127.0.0.1` | Installed; 3D login renders; with keyboard open email, password and Sign in stay visible; `student.a@example.edu` signs in through the laptop's emulators and reaches the Student dashboard; no crash in logcat | Full P2 flow by hand on the phone |
| 2026-12-05 | P2 | PDF chosen through the phone's file picker | **Pending** manual check (upload path covered by `P2FlowTest` with a file URI) | Teammate on a phone |
| 2026-12-05 | P3 | Rules tests (`node --test` against running emulators) | 26/26 pass incl. 7 P3: member task create, full task cycle, student cannot approve, changes need remark, submit needs evidence, 2-of-5 data, isolation + old supervisor, milestones supervisor-only, remarks immutable, evidence type/outsider/approved-freeze | — |
| 2026-12-05 | P3 | `.\gradlew.bat testDebugUnitTest` | 60 tests, 0 failures (new `WorkspaceModelTest` 11: 40%, "No tasks yet", rounding, late, milestones separate, transitions, validation, ISO week) | — |
| 2026-12-05 | P3 | `.\gradlew.bat lintDebug` | 0 issues after fixing 2 errors + 4 warnings | — |
| 2026-12-05 | P3 | `P3FlowTest` on Infinix X625C (Android 9) via `connectedDebugAndroidTest` and `adb shell am instrument` | PASS: 5 tasks, 2 approved ⇒ "40% approved tasks", 1 late, self-approval PERMISSION_DENIED, needs-changes without remark refused, milestone + weekly remark visible to student | — |
| 2026-12-05 | P2 | Phone, WiFi **off**: PDF upload | Storage SDK reports "network unavailable" although USB `adb reverse` works → upload hung ~10 min. **Fixed**: 20 s retry limit + message "No internet connection for the file transfer. Turn on WiFi or mobile data and retry." | — |
| 2026-12-05 | P0+P2 | Phone, WiFi on, screen unlocked: `LoginActivityTest`, `P2FlowTest` run individually | PASS both (P2 incl. PDF upload to Storage emulator) | — |
| 2026-12-05 | P0–P3 | Full device suite in one Gradle run on the phone | First **blocked**: phone /data 99% full (527 MB free) → `INSTALL_FAILED_INSUFFICIENT_STORAGE` | Owner freed space (2.3 GB) |
| 2026-12-05 | P0–P3 | Same run after freeing space | "Process crashed" traced to Infinix XOS cleaner: `PM/Clean: Pre Kill app:com.fyporbit.app 3rd not whitList active for 12s` (kills apps with no visible screen). Fixed in tests: `P2FlowTest`/`P3FlowTest` keep `LoginActivity` in front while running | — |
| 2026-12-05 | P0–P3 | `.\gradlew.bat connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` on Infinix X625C | **3/3 PASS in one run**: P2FlowTest (incl. PDF upload), P3FlowTest, LoginActivityTest | — |
| 2026-12-05 | P3 | Manual walk-through on the phone (screenshots in `docs/screenshots/phone-*.png`) | Supervisor bar chart (Workspace Test 40% · 1 late; Team Orbit Test "Not started"), workspace donut 40% "approved: 2 of 5", coloured legend, 1 late task, milestone bar, weekly remark 2026-W49, task list with LATE badge, committee pipeline donut (2 proposals, approved 2) | — |
| 2026-12-05 | P3 | Polish from the phone walk-through | Greeting skipped titles ("Good evening, Ms." → "Hina", avatar "MH" → "HR"); groups with no tasks say "Not started"; legend bullets use chart colours. Unit 60/60, lint 0 | — |
| 2026-12-05 | Lab | `ConcurrencyLabTest` (real threads) | 12/12 PASS: 64 threads → 1 check-in, invokeAll, worker start/sleep/stop, 60 s sleep interrupted at once, consumer WAITING, 3 producers in order, retry keeps order, stop refuses new messages, QR payload | — |
| 2026-12-05 | Staff + P4 | Rules tests (`node --test` against running emulators) | 36/36 PASS (STAFF ×5, P4 ×5: chat member-only/immutable, meetings supervisor-only, attendance token + expiry + once, announcement audience) | — |
| 2026-12-05 | All | `.\gradlew.bat testDebugUnitTest` / `lintDebug` / `assembleDebug` | 79 tests, 0 failures; lint 0 issues (fixed InflateParams, PluralsCandidate, UnusedResources, UselessParent ×3, SmallSp); build OK | — |
| 2026-12-05 | Staff + P4 | `.\gradlew.bat connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` on Infinix X625C | P4FlowTest, P3FlowTest, LoginActivityTest PASS. P2FlowTest FAILED only at the PDF upload: "No internet connection…" because phone WiFi was off (`wifi_on 0`); it passed earlier with WiFi on | Rerun with WiFi on |
| 2026-12-05 | UI | Redesign checked on the phone | Welcome splash shows 2.8 s after the system splash (timer starts after first draw), then login; compact login fits one screen; dashboard orbit highlights "1 GROUP"; light and dark mode via the theme pill. Fixed: tinted pill buttons, clipped stage labels, "→" glyph shown as "ʼn" on the phone font | Tablet screenshots |
| 2026-12-05 | P4 | Manual: two-device Jitsi call, camera QR scan, reminder notification, FCM push | **Pending** | Teammate with two phones; hosted Firebase for FCM |
| 2026-12-06 | P0–P4 | Phone WiFi on; same full run | First run: P2FlowTest + P3FlowTest FAILED at the supervisor check (`expected <uid> but was <uid>`): approved teachers created by P4FlowTest had free capacity and were picked, but the test cannot sign in as them. Fixed the tests to choose only seeded supervisors (`isSeededSupervisor`), then `seed-emulator.mjs --reset` | — |
| 2026-12-06 | P0–P4 | `.\gradlew.bat connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` on Infinix X625C | **4/4 PASS, 0 skipped** in one run: LoginActivityTest, P2FlowTest (incl. PDF upload), P3FlowTest, P4FlowTest | — |
| 2026-12-06 | P5 | `.\gradlew.bat testDebugUnitTest` (new `InsightEngineTest` on `tools/seed/archive-fixtures.json`) | 96 tests, 0 failures. Near copy 81% (Near match) vs unrelated 7%; first run found 2 issues (plural "buses" stem, wrong expected count), fixed | — |
| 2026-12-06 | P5 | Rules tests | 38/38 PASS (archive read by active roles only; coordinator-only create for approved projects, id = group, once, immutable) | — |
| 2026-12-06 | P5 | `lintDebug`, `assembleDebug` | No issues (1 PluralsCandidate fixed); BUILD SUCCESSFUL | — |
| 2026-12-06 | P0–P5 | `seed-emulator.mjs --reset`, then `connectedDebugAndroidTest -PfypOrbit.emulatorHost=127.0.0.1` on Infinix X625C | **5/5 PASS, 0 skipped**: LoginActivityTest, P2, P3, P4, P5FlowTest | — |
| 2026-12-06 | P5 | Manual on the phone (screenshots `docs/screenshots/p5-*.png`) | Idea Lab: profile skills prefilled, near-copy idea flagged 73% vs 2022 bus tracker, unrelated 7%, starter ideas with closest-archive %. Archive domain filter "SHOWING 2 OF 16". Topic Trends bar chart + rising domain. Proposal insights: near match 61%, best fit Dr. Usman Tariq 92% with reasons | Advisory Matching by hand: Pending |

Last working screen: coordinator → Similarity Check → Proposal insights on the physical phone.
First failing check: none open. Pending: evidence/PDF picked by hand through the phone's file picker, hosted Firebase/Storage (Blaze decision by owner).
Environments: local PC builds, Firebase Emulator Suite (demo-fyp-orbit), Android emulator. Physical phone: Infinix X625C (Android 9) over USB. No hosted service used yet.
