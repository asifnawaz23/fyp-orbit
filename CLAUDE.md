# FYP Orbit — repository instructions for Claude Code

Build and verify the native Android application described below. Treat a user message such as “Start FYP Orbit” or “Resume” as an implementation request. Work in the open project. This file is sufficient to begin even if no other documentation exists. Use simple Roman Urdu for team explanations, English for code identifiers, and actual repository paths when teaching.

## First action

Inspect the project tree, existing instructions, Gradle wrapper, app module, Git changes and any previous PROGRESS.md. Preserve existing work. If this directory contains only documentation, scaffold a Java + XML Android application using the installed Android toolchain. If the SDK or wrapper is unavailable, identify the specific dependency and give one Windows setup action. Continue independent work where possible. In an existing app, use its application ID and Gradle DSL.

Begin at the first incomplete phase. Implement a working slice, run its checks, write its handoff, then continue in dependency order unless the user asks for one phase only. Track actual progress in PROGRESS.md so another teammate or session can resume. A pending phone test should remain explicitly pending while independent work continues.

## Product and technical choices

FYP Orbit follows one university project from student group formation to defense and archival. Students own group submissions. The committee reviews proposals and assigns supervisors. A supervisor guides assigned groups. Faculty maintain expertise and availability. The coordinator manages the archive and academic scheduling. Document departmental decisions such as publishing authority.

Use Android Studio, Java, XML Views, Material components and Firebase. Make screens readable on a phone with the keyboard open. Use ViewBinding, ViewModels and repositories where appropriate. Firebase Authentication identifies the user. Firestore stores structured project records. Storage holds documents. RTDB can carry scoped chat, FCM notifications and Jitsi audio/video. Backend rules and trusted operations enforce ownership, roles, supervisor capacity and grade publication. Keep privileged credentials and AI provider secrets outside the Android client. Use development emulators and fictional records where hosted services are unavailable. Record cloud setup and device checks separately.

## Implementation phases and proof

| Phase | Build | Acceptance example |
|---|---|---|
| P0 | Native scaffold, theme and login form with field validation | Build a debug APK. Empty email shows an inline error. Record device result when observed. |
| P1 | Email/password auth, five role profiles, session restoration and logout | Each role reaches its dashboard. Student cannot self-assign committee rights. Switching accounts clears old group data. |
| P2 | Groups, invite/join, proposal fields and PDFs, revisions, committee decisions and supervisor assignment | Student submits v1, receives a remark, submits v2 and gets approval. Both revisions persist. Assigning the last free slot concurrently respects the configurable default cap of three groups. |
| P3 | Group workspace, assignees, files, deadlines, milestones, weekly remarks, task review and charts | Two approved out of five tasks displays 40% approved tasks. Supervisor can compare assigned groups and inspect late work. |
| P4 | Group chat, announcements, invitations, reminders, audio/video, QR attendance and meeting summaries | Two devices join the same authorized meeting. Repeat scan gives one attendance record. Verify push separately. |
| P5 | Coordinator archive, filters by year/domain/supervisor/language/technology, topic trends, proposal summary, domain classification, similarity, skill-based project and supervisor recommendations, related projects and idea generation | Compare a near match and an unrelated project. Show the source and reason for a suggestion. Manual review works during AI outage. Optional Gale–Shapley matching remains advisory. |
| P6 | Defense scheduling, rubric and milestone grades, workload, badges, analytics and PDF export | Overlapping panel bookings surface a conflict. Equal-point scores 8/10 and 9/10 export as 17/20. Unpublished grades stay restricted. |
| P7 | Reproducible build, runnable APK, independent test guide, viva bank and demo | A second member can follow the setup and repeat the student → committee → supervisor flow. Record outstanding checks and owners. |

Keep submission metadata and file bytes linked by stable IDs. Save each review against its revision. Handle retries, expired sessions, failed uploads and duplicate taps. Use atomic updates for capacity and reassignment. Restrict file reads to authorized users. Use actual provider responses for AI claims and label development fixtures clearly.

## Deliver a handoff with every implemented feature

Maintain docs/HANDOFF_INDEX.md and one docs/handoff/<feature>.md per feature. Reuse equivalent existing docs. Each handoff must contain:

1. What problem the feature solves, who uses it and what that user sees.
2. One action traced from the exact XML widget to Java class and method, repository operation, persisted record and the next account's screen. Include actual file paths.
3. A fictional before/after record, transition, permission check and validation or recovery example. Mark illustrative records as examples.
4. Setup, prerequisites, local versus hosted behavior, configuration names and how to recover after failure.
5. A repeatable exercise for a teammate without the agent. Give starting account, test data, numbered taps, expected result and where to verify it.
6. Five viva questions with short Roman Urdu answers. Include one “why this design?” question, one failure case and one code location the student should open.
7. Build/test evidence and current limitations. Record commands, device or emulator, observed output, commit if available, and next action. Mark unperformed tests Pending.

## Testing and final handover

Run the project Gradle wrapper from the root. On Windows use these commands as applicable:

~~~powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat connectedDebugAndroidTest
~~~

The final command requires a connected device or emulator and instrumentation tests. Record whether tests actually ran. Add targeted automated coverage for access rules, competing assignments, retries, stale revisions and score totals. For manual testing prepare two unrelated fictional groups plus authorized staff accounts. Cover account switching, group isolation, proposal revision, task approval, PDF retry, meeting/notification delivery, QR duplicates, AI failure, archive filtering and grade export.

At handover, link the actual APK location, setup instructions, HANDOFF_INDEX.md, TEST_RESULTS.md, VIVA.md and DEMO.md from README.md. Include a five-minute role-switching demo and one independently repeatable exercise per module. Use the implemented stack and actual evidence for viva answers. For every session report what changed, how to test it on a phone, which checks passed or remain pending, and where work resumes.
