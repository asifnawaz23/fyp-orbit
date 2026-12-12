# FYP Orbit: 5-minute role-switching demo

Before the demo (laptop):
```powershell
npx --prefix tools/rules-tests firebase emulators:start --only auth,firestore,storage --project demo-fyp-orbit
```
In a second terminal:
```powershell
node tools/seed/seed-emulator.mjs
```
```powershell
node tools/seed/seed-showcase.mjs
```
USB phone: `adb reverse tcp:9099 tcp:9099; adb reverse tcp:8080 tcp:8080; adb reverse tcp:9199 tcp:9199`, then install the
fast demo build: `.\gradlew.bat installDemo -PfypOrbit.emulatorHost=127.0.0.1` (APK: `app/build/outputs/apk/demo/app-demo.apk`).
Accounts and password: `docs/DEMO_ACCOUNTS.md` and `tools/seed/seed-emulator.mjs` (`DEV_PASSWORD`). All data is fictional.

| Time | Who | Do | Say |
|---|---|---|---|
| 0:00 | — | Open the app from its icon | "Orbit splash every start; animated aurora, light/dark from the pill." |
| 0:20 | Student `sana.iqbal@` | Dashboard → THIS WEEK card | "Late work first, then meetings and deadlines; readiness %." |
| 0:45 | Student | **Ask Orbit** → "What is due this week?", then type "mera supervisor kon hai" | "Answers from my own data, English or Roman Urdu; buttons open the screen; not an AI model." |
| 1:30 | Student | **Group Chat** | "Day separators, ticks, quick replies; works offline through a producer-consumer thread." |
| 1:50 | Student | **Results & Badges** → Download PDF transcript | "Only published marks are visible; PDF drawn on the phone." |
| 2:20 | Supervisor `amna.siddiqui@` | **Task Reviews** → Orbit Coders → TEAM CONTRIBUTION | "Groups sorted by risk; fair share flags Hamza with evidence." |
| 2:50 | Coordinator `coordinator@` | **Defense Schedule** → Schedule a defense → pick a teacher who is already booked | "Clash shown live; the server books 30-minute slots atomically, so double booking is impossible." |
| 3:30 | Coordinator | **Grades & Reports** → Orbit Coders | "Live total 76/90 A- from raw panel marks; publish / unpublish; results PDF; grade chart." |
| 4:10 | Committee `committee@` | **Similarity Check** → a proposal | "Near match with the shared words and the past project's year and supervisor." |
| 4:40 | Any | **Staff Workload** / **Topic Trends** | "Fair panel duty; which domains are rising." |
| 5:00 | — | End | "Security is in the rules: 42 rules tests, 110 unit tests, device tests per phase." |

## One independent exercise per module (for a teammate, no agent needed)
| Module | Exercise |
|---|---|
| Login, roles, session (P0–P1) | `docs/handoff/p1-auth-roles.md` §5 |
| Groups, proposals, allocation (P2) | `docs/handoff/p2-groups-proposals-allocation.md` §5 |
| Workspace, tasks, charts (P3) | `docs/handoff/p3-workspace-tasks-charts.md` §5 |
| Chat, meetings, QR, announcements (P4) | `docs/handoff/p4-communication.md` §5 |
| Staff portal | `docs/handoff/staff-portal.md` §5 |
| Archive and insights (P5) | `docs/handoff/p5-archive-insights.md` §5 |
| Defense, grades, PDF (P6) | `docs/handoff/p6-defense-grading.md` §5 |
| Assistant, radar, fair share, triage | `docs/handoff/assistant-and-student-tools.md` |
| Viva Coach, Help Desk, Auto Planner | `docs/handoff/viva-helpdesk-planner.md` §5 |
| Design, splash, animations | `docs/handoff/design-system.md` |
