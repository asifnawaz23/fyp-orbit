# Handoff index

| Phase | Feature | Handoff | Status |
|---|---|---|---|
| P0 | Futuristic 3D login screen and field validation | [handoff/p0-login-ui.md](handoff/p0-login-ui.md) | Built; unit, lint and AVD instrumented test pass; physical phone Pending |
| P1 | Email/password auth, five roles, session, security | [handoff/p1-auth-roles.md](handoff/p1-auth-roles.md) | Built; unit, rules, REST and AVD sign-in pass; physical phone Pending |
| P2 | Groups, invites, proposals + PDFs, revisions, committee review, supervisor allocation | [handoff/p2-groups-proposals-allocation.md](handoff/p2-groups-proposals-allocation.md) | Built; 19 rules tests, 49 unit tests, AVD end-to-end pass; physical phone Pending |
| P3 | Workspace, tasks + evidence, milestones, weekly remarks, task review, live donut/bar charts | [handoff/p3-workspace-tasks-charts.md](handoff/p3-workspace-tasks-charts.md) | Built; 26 rules tests, 60 unit tests, full device suite 3/3 PASS on physical phone |
| P1+ | Staff registration portal (teachers request a role, coordinator approves) | [handoff/staff-portal.md](handoff/staff-portal.md) | Built; 5 rules tests, unit tests, `P4FlowTest` step 1 PASS on physical phone |
| UI | Redesign: welcome splash, student-orbit logo, light/dark mode, journey orbit | [handoff/design-system.md](handoff/design-system.md) | Built; lint 0; screenshots on physical phone (both themes) |
| Lab | Java lab: threads start/sleep/stop, synchronization, wait/notifyAll, executors, optimization | [JAVA_LAB_CONCEPTS.md](JAVA_LAB_CONCEPTS.md) | 12 real-thread unit tests PASS |
| P4 | Group chat, announcements, meetings, Jitsi calls, reminders, rotating QR attendance, summaries | [handoff/p4-communication.md](handoff/p4-communication.md) | Built; 36 rules tests, 79 unit tests, `P4FlowTest` PASS on physical phone; two-device call, camera scan and FCM push Pending |
| P5 | Archive + filters, topic trends, similarity, domain check, summaries, supervisor/project recommendations, idea lab, advisory Gale–Shapley | [handoff/p5-archive-insights.md](handoff/p5-archive-insights.md) | Built; 38 rules tests, 96 unit tests, device suite 5/5 PASS on physical phone; no AI provider (on-device, labelled) |
| P6 | Defense scheduling (atomic clash-proof booking), rubric + milestone grades, publishing, results, workload, badges, PDF reports | [handoff/p6-defense-grading.md](handoff/p6-defense-grading.md) | Built; rules 42/42, unit 110/110, `P6FlowTest` PASS on Pixel 7 emulator, manual on Infinix; full phone re-run Pending |
| + | Orbit Assistant chatbot, chat upgrade, this-week radar, fair-share meter, risk triage, readiness, badges | [handoff/assistant-and-student-tools.md](handoff/assistant-and-student-tools.md) | Built; unit tests PASS; checked on emulator + phone |
| + | Viva Coach (typed/spoken mock viva from your own proposal), Help Desk (stuck / extension / to-do), Auto Planner (roadmap + pace forecast) | [handoff/viva-helpdesk-planner.md](handoff/viva-helpdesk-planner.md) | Built; unit 123/123, rules 45/45, lint clean; device check Pending |
| P7 | Reproducible build, test results, viva bank, 5-minute demo, showcase seed | [../TEST_RESULTS.md](../TEST_RESULTS.md), [../VIVA.md](../VIVA.md), [../DEMO.md](../DEMO.md) | Docs done; teammate repeat-run and hosted Firebase Pending |
