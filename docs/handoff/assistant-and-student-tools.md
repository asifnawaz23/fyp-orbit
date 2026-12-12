# Handoff: Orbit Assistant, chat upgrade and problem-solving tools

New features that answer real FYP problems. Each is plain Java, unit tested in `P6AndFeaturesTest`, and uses only data
the person may already see (the security rules are unchanged by these features).

| Feature | Problem it solves | Who | Where | Code |
|---|---|---|---|---|
| **Orbit Assistant** ("How may I help you?") | Students and staff don't know where things are or what is due | everyone (Ask Orbit button on the dashboard) | `AssistantActivity` | `core/assistant/AssistantEngine.java` |
| **This week radar** | Deadlines are spread over tasks, milestones, meetings and the defense | students (dashboard card) | `DashboardActivity.renderRadar()` | `core/analytics/DeadlineRadar.java` |
| **Fair-share meter** | "One member does all the work" arguments | group + supervisor (workspace card) | `WorkspaceActivity.renderContribution()` | `core/analytics/ContributionMeter.java` |
| **Needs-attention triage** | Supervisors with several groups notice problems late | supervisors (Task Reviews list, sorted by risk) | `SupervisedGroupsActivity.rebuild()` | `core/analytics/RiskTriage.java` |
| **Defense readiness checklist** | Students find out what is missing only at the defense | students (Results & Badges, dashboard) | `ResultsActivity` | `core/analytics/ReadinessChecklist.java` |
| **Badges** | Motivation for good habits (early submissions, clean milestones) | students | `ResultsActivity` | `core/analytics/BadgeEngine.java` |
| **Workload** | Panel duty always lands on the same teachers | coordinator, teachers | `WorkloadActivity` | `core/analytics/Workload.java` |
| **Chat upgrade** | The old chat looked like a log | group + supervisor | `ChatActivity`, `ChatRowsAdapter` | `core/chat/ChatTimeline.java` |

## How each one works (short)
- **Assistant:** each intent has English and Roman Urdu keywords ("deadline", "kab tak", "mera supervisor kon hai", "result kab"); the intent with most hits wins. Answers combine a help guide with the asker's live data (radar, supervisor, defense, result, readiness; for supervisors: waiting reviews and the riskiest group; for the coordinator: staff requests). Every answer can carry buttons that open the right screen. A short "Orbit is typing…" pause. **Not an AI model**: the screen says so, and nothing typed leaves the phone.
- **Radar:** late items first, then my own items, then soonest; window 7 days (defense 21 days).
- **Fair share:** only APPROVED tasks count (marking your own task done does not help). Members below half of a fair share (100 % ÷ members) are flagged in red.
- **Triage score:** 3 × late tasks + 2 × late milestones + 1 × waiting reviews + 2 if quiet ≥ 7 days + 2 if < 30 % approved (≥ 3 tasks). High ≥ 6, Watch ≥ 3.
- **Readiness:** group, approved proposal, supervisor, ≥ 80 % tasks approved, no late tasks, all milestones, defense scheduled.
- **Chat:** Today/Yesterday separators, grouped runs (name on the first bubble, avatar on the last), gradient bubbles with 🕓/✓ ticks, quick-reply chips, a "↓ New messages" pill when reading older messages, rows rise in, offline-safe sending through `ChatOutbox` (unchanged).

## Repeatable exercise
1. `node tools/seed/seed-emulator.mjs` then `node tools/seed/seed-showcase.mjs`.
2. `sana.iqbal@example.edu` → dashboard: THIS WEEK shows "Late work: 1" (Hamza's task), tomorrow's meeting, readiness %.
3. **Ask Orbit** → tap "What is due this week?" → the same items with an Open Workspace button; type "mera supervisor kon hai" → "Dr. Amna Siddiqui".
4. **Group Chat** → day separators, ticks, quick replies.
5. **Results & Badges** → published 76/90 A-, readiness 71 %, badges 5–6 earned.
6. `amna.siddiqui@example.edu` → **Task Reviews** → Orbit Coders "Watch · 1 late task" → open → TEAM CONTRIBUTION: Hamza flagged.

## Viva questions (Roman Urdu)
1. **Chatbot AI hai? (why this design?)** Nahi. Keyword intents + user ka apna data. Is liye har jawab explainable hai, offline chalta hai, koi API key phone mein nahi, aur unit test se saabit hota hai. Asli AI baad mein server par lagaya ja sakta hai.
2. **Fair share mein sirf approved tasks kyun?** Warna koi khud task "done" karke share barha leta. Approval supervisor deta hai.
3. **Failure case: assistant ka data load na ho?** `quiet()` callbacks: error par assistant help guide se jawab deta rehta hai, crash nahi.
4. **Triage score kaise banta hai?** Late tasks 3 points, late milestones 2, har waiting review 1, 7 din khamoshi 2, 30% se kam approval 2. 6+ High risk.
5. **Code kahan?** `core/assistant/AssistantEngine.java`, `core/analytics/*`, `core/chat/ChatTimeline.java`.

## Evidence and limitations
Unit tests PASS (see TEST_RESULTS.md). Checked by hand on the Pixel 7 emulator (assistant, chat, radar, results) and the
Infinix phone (triage, fair share, results, grade sheet, PDF); screenshots `docs/screenshots/14-assistant.png`, `08-group-chat.png`, `10-results.png`. Limitations: the assistant has a fixed set of intents (unknown questions get the help
menu); conversation is not saved after the screen closes.
