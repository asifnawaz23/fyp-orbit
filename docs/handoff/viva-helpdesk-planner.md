# Handoff: Viva Coach, Help Desk and Auto Planner

Three problem-solving features for real FYP pain points. Core logic is plain Java (unit tested in
`NewToolsTest`); Help Desk data is protected by `firestore.rules` (rules tests `HELP ×3`).

## 1. Problem, users and what they see
| Feature | Problem | Who | What they see |
|---|---|---|---|
| **🎤 Viva Coach** (`VivaActivity`) | Students fear the viva and never practise on *their own* project | Students (dashboard tile "Viva Coach", Smart tools chip) | A question built from their own proposal ("Why did you choose Firebase instead of MySQL or your own server?"). 🔊 Listen reads it aloud; they **type or speak** the answer (🎤). They get a score, stars, a confidence bar, ✓ strengths, → tips ("Drop "I think"", "Mention: Firestore") and a **panel follow-up** on whatever they skipped. Retry shows "Last try ▲ +25". The end of a round shows the average, strongest/weakest area and a progress chart across rounds. |
| **🆘 Help Desk** (`HelpDeskActivity`) | Students stay stuck silently; deadline extensions are begged on WhatsApp; supervisor remarks get forgotten | Group members + their supervisor (Workspace → 🆘 Help Desk, student tile) | **I'm stuck** (supervisor replies and resolves; red after 3 days), **More time** (pick your task + new date ≤ 14 extra days + reason; supervisor approves, which moves the deadline, or rejects with a reason), **To-do** (supervisor's remark stays open until the group marks it fixed with a note and the supervisor verifies or reopens it). Supervisors' Task Reviews list moves groups with stuck students to the top ("🆘 Stuck"). |
| **🗓️ Auto Planner** (`PlannerActivity`) | Groups don't plan backwards from the defense and realise too late | Group + supervisor (Workspace → 🗓️ Planner, student tile) | Days left, a roadmap of 6 phases (SRS 15 %, Design 15 %, Build 35 %, Testing 15 %, Report 12 %, Rehearsal 8 %) with Done/Now/Next, and a forecast: "About 8 weeks late at this pace", "pace 0.5/week · need 1.5/week". Supervisor: **Add as milestones** in one tap. |

## 2. One action traced: a student asks for more time
| Step | Exact location |
|---|---|
| Widget | `activity_help_desk.xml` → `extensionButton` ("⏳ More time") |
| Java | `ui/help/HelpDeskActivity.pickTaskForExtension()` → only the student's own unfinished tasks without an open request (`SupportPolicy.canRequestExtension`) → `pickDate()` (MaterialDatePicker, `SupportPolicy.checkExtension`: after current deadline, ≤ 14 days) → `askText()` reason |
| Repository | `FirestoreSupportRepository.requestExtension()` → `groups/{gid}/support/{sid}` `{kind: extension, status: open, taskId, currentDue, requestedDue, text}` |
| Rules | `firestore.rules` → `match /support/{sid}` create: member, own name, task exists, `requestedDue ≤ currentDue + 14d` |
| Supervisor | Same screen shows **Approve / Reject**; `act()` runs ONE transaction: support → `approved` and task `dueAt` → requested date |
| Backend check | Task rule: a supervisor may change `dueAt` only when `getAfter(support/extensionId)` is an approved extension for this task with exactly this date. A student can never move a deadline. |
| Next screen | The student's Workspace shows the new deadline; the item shows "Approved" in green |

Viva trace: `checkButton` → `VivaActivity.check()` → `AnswerCoach.evaluate(question, answer, spokenSeconds)` → `VivaSession.record()` → `renderFeedback()`. Questions: `VivaQuestionBank.build(VivaProject)` from the latest `ProposalRevision` + task titles. Scores are kept only on the phone (`VivaHistory`, SharedPreferences): practice is private.

## 3. Example (fictional; the scores shown are illustrative)
```text
Q: Why did you choose Firebase instead of MySQL or your own server?
A (typed): "umm I think maybe firebase was easy, pata nahi"
→ 27% · Practice again 🔁 · Confidence 25%
→ Mention: a comparison · Too short · Drop "i think", "maybe", "pata nahi"
→ 🎤 Panel asks next: Give me a reason: why exactly Firebase?
Retry: "We chose Firebase because it gives realtime sync and offline cache ... compared to MySQL ..." → 96% · Panel-ready · Last try ▲ +69
```
Scoring (AnswerCoach): key points covered 55 + length 20 + gave a reason 10 + confidence 15. Confidence loses 25 per hedge
("I think", "shayad", "pata nahi", "maybe" …) and for fillers above 3 per 100 words ("umm", "matlab", "basically" …).
Roman Urdu answers count: project words (Firebase, QR, crash, fix) are matched with stemming.

Planner example: 1 task approved in the last 14 days (0.5/week), 6 left, defense in 31 days (work deadline = 28 days)
→ needs 1.5/week → finishes in 12 weeks → "About 8 weeks late at this pace".

## 4. Setup
No new configuration. Speech uses the phone's own recognizer (Google app) and text-to-speech; the manifest declares
`<queries>` for both (Android 11+). If the phone has no recognizer the button says "🎤 Not on this phone" and typing
still works. Help Desk needs the Firestore emulator/hosted rules from this commit (`firestore.rules`).
Planner uses the scheduled defense date; before one exists the group picks a target (saved on the phone).

## 5. Repeatable exercise
1. `node tools/seed/seed-emulator.mjs` and `node tools/seed/seed-showcase.mjs`.
2. `sana.iqbal@example.edu` → **Viva Coach** → the first question names "Smart Campus Navigator". Type "I think maybe it is good" → low score, hedge tip, follow-up. **Try again** with a full answer → higher score and "Last try ▲".
3. Tap 🎤 **Speak** and answer aloud → the text appears; check → a pace tip (words/min).
4. **Help Desk** → **I'm stuck** "Map does not load on Android 9" → **More time** → pick a task, +3 days, reason.
5. `amna.siddiqui@example.edu` → **Task Reviews**: Orbit Coders shows "🆘 2 in Help Desk" → open → 🆘 Help Desk → reply & resolve the stuck item → **Approve** the extension → the task's deadline in Workspace moves.
6. Amna → **Add a to-do** "Add input validation" → Sana marks it fixed with a note → Amna **Verify ✓** (confetti on the student side).
7. Sana → **Auto Planner** → defense date (held defense yesterday → "The deadline has passed"; on a fresh group pick a target) → forecast. Amna → **Add as milestones**.

## 6. Viva questions (Roman Urdu)
1. **Viva Coach AI hai? (why this design?)** Nahi. Sawal student ke apne proposal se bante hain (title, problem, objectives, technologies), aur jawab ko rules check karte hain: key points, length, reason, aur confidence (hedge/filler words). Har number explain ho sakta hai, offline chalta hai, aur score sirf phone par rehta hai.
2. **Extension approve karne par deadline kaise badalti hai?** Ek transaction mein do kaam hote hain: support item `approved` aur task ka `dueAt` requested date. Rules `getAfter` se check karte hain ke isi write mein approved extension maujood hai, warna deadline nahi badal sakti.
3. **Failure case: student khud apni deadline badal de?** Rules mein student ki task update mein `dueAt` allowed hi nahi; supervisor bhi sirf approved extension ke saath badal sakta hai (rules test `HELP extension`).
4. **Planner ka forecast kaise banta hai?** Pichle 14 din mein approved tasks ÷ 2 = pace per week. Bache tasks ÷ pace = kitne hafte. Defense se 3 din pehle tak finish na ho to "late" batata hai.
5. **Code kahan?** `core/viva/AnswerCoach.java`, `core/viva/VivaQuestionBank.java`, `core/support/SupportPolicy.java`, `data/repository/FirestoreSupportRepository.java` (`act`), `core/plan/AutoPlanner.java`, `firestore.rules` (`match /support/{sid}`).

## 7. Evidence and limitations
| Check | Command / device | Result |
|---|---|---|
| Unit | `.\gradlew.bat testDebugUnitTest` | 123/123 PASS (`NewToolsTest` 10: questions from the proposal, strong vs hesitant answer, Roman Urdu, pace, retry gain, generic project, button permissions, extension limits, plan split, forecast) |
| Rules | `cd tools\rules-tests; npm test` | 45/45 PASS (`HELP ×3`: stuck, extension + deadline move, to-do cycle) |
| Lint | `.\gradlew.bat lintDebug` | No issues |
| Build | `.\gradlew.bat assembleDebug` | BUILD SUCCESSFUL |
| Device | Infinix X625C (Android 9), emulators restarted + re-seeded | PASS by hand: Viva typed answers (weak 4% with hedge tips and follow-up, strong 92% Panel-ready); Help Desk stuck → resolved, Hamza's extension approved by Amna and the task moved Dec 7 ➡️ Dec 12 under the real rules, to-do marked fixed; supervisor list shows "🆘 2 in Help Desk"; Planner shows a held defense. Speech: opens Google speech but the phone was offline → **Pending** |
| Fixes found on the phone | | The phone's font drew "→" as "'n" → arrows changed to ➡️/👉; Help Desk buttons not centred → fixed; Viva restarted on rotation → kept on rotation; Planner said "pick a future date" for a held defense → "🎓 Defense done" |

Limitations: answer coaching is keyword-based (it cannot judge whether an explanation is *correct*, only whether it covers
the project's key points and sounds confident); speech needs the phone's recognizer (usually online); viva history is
per phone; the planner's phase split is a fixed departmental template (change `AutoPlanner.WEIGHTS`).
