# Handoff: P6 Defense scheduling, rubric and milestone grades, publishing, results, workload, badges, PDF reports

## 1. Problem, users and what they see
Defense week is usually a spreadsheet: double-booked teachers, marks in emails, and students who hear their grade
by word of mouth. P6 schedules defenses without clashes, collects marks from each panel member, publishes one
official result, and gives everyone a PDF.

| User | Screen | What they see / do |
|---|---|---|
| Coordinator | **Defense Schedule** (`DefenseScheduleActivity`) | List of defenses (Upcoming / Held), **Schedule a defense** (group, date, 30-minute slot, 30/60/90 min, room, 2–4 panel members), a live clash preview ("⚠ Dr. Usman Tariq is already on the panel of …"), **Cancel defense**, **Export schedule PDF** |
| Panel member (supervisor / committee / faculty) | **Defense Panels** → **Grade sheet** (`PanelsActivity`, `GradeSheetActivity`) | Six rubric sliders 0–10 (problem, design, implementation, testing, presentation, viva), **Save my marks**; ✓ beside each panel member who saved |
| Group supervisor | Grade sheet | Slider per COMPLETED milestone (0–10), **Save milestone marks** |
| Coordinator / committee | **Grades & Reports** (`GradesActivity`) | Grade-distribution chart (A–F) of published results, Draft/Published per group, **Export results PDF**; open a group → live result with count-up total and letter, **Publish results** / update / **Unpublish**, **Download PDF transcript** |
| Student | **Results & Badges** (`ResultsActivity`) | Published result only (draft marks are never visible), defense time/room/panel, readiness checklist, badges, **Download PDF transcript**; confetti the moment a result is published |
| Supervisor / faculty / coordinator | **Workload** (`WorkloadActivity`) | Load points (2 per supervised group + 1 per upcoming panel), Heavy/Balanced/Light, chart per teacher (coordinator) |

## 2. One action traced: the coordinator schedules a defense
| Step | Exact location |
|---|---|
| Widget | Header button "Schedule a defense" → `dialog_defense.xml` (`groupInput`, `dateButton`, `timeButton`, `durationInput`, `roomInput`, `panelButton`, `conflictText`) |
| Form rules | `core/validation/DefenseValidator.validate()`: future start on a 30-minute boundary, 30/60/90 min, room 2–30 chars, 2–4 panel members, **not the group's own supervisor** |
| Clash preview | `core/schedule/DefenseScheduler.conflicts(candidate, existing)`: same room or same panel member at an overlapping time → a readable reason |
| Repository | `FirestoreDefenseRepository.schedule()`: ONE transaction reads `defenses/{gid}` and every `bookings/{slotKey}`; if any slot is taken → `CONFLICT` "X is already on another panel at that time"; otherwise writes the defense and all bookings |
| Slot keys | `DefenseScheduler.slotKeys()`: one key per 30-minute slot for the room (`room_lab2_986212`) and each panel member (`staff_<uid>_986212`) |
| Backend check | `firestore.rules` → `match /defenses/{gid}` (coordinator, fields, `slotKeys.size() * 30 == duration × (1 + panel)`, first key booked in the same write, supervisor not on panel) and `match /bookings/{key}` (create only, **never update**: a taken slot cannot be overwritten, so two coordinators cannot double-book even at the same instant) |
| Next screen | The group's students see it in Results & Badges and the dashboard radar; panel members see it in Defense Panels |

Marks trace: `saveMarksButton` → `GradeSheetActivity.saveMyMarks()` → `savePanelMarks()` (merge of `panel.<myUid>` only) →
rules `match /gradeSheets/{gid}` (on the panel, only own key, each mark int 0–10) → `GradeCalculator.compute()` everywhere.
Publish trace: `publishButton` → `FirestoreDefenseRepository.publish()` → `results/{gid}` (coordinator only, a grade sheet
must exist, points ≤ max) → the student's `observeResult` listener shows it (confetti).

## 3. Example (fictional)
```text
Panel marks (Orbit Coders): Dr. Usman 8,8,8,7,8,8   Ms. Hina 9,9,9,8,9,9
→ averages 8.5, 8.5, 8.5, 7.5, 8.5, 8.5 = rubric 50/60
Milestones (supervisor): 9 + 8 + 9 = 26/30
Total 76/90 = 84.4% → A-   (equal-point marks simply add: 8/10 + 9/10 = 17/20)
Clash: Group B at 10:30 with Dr. X, who sits on Group A 10:00–11:00 → refused, nothing written
```
- **Permission:** a student cannot read `gradeSheets/` (draft) and only reads `results/` after publishing; a panel member cannot change another member's marks or give 11/10; only the coordinator publishes (rules tests P6 ×4, `P6FlowTest`).
- **Validation/recovery:** a modified client sending 14/10 is refused by the rules and also clamped by `GradeCalculator`; a booking race simply fails the second transaction with a clear message; reschedule = **Cancel defense** (frees every slot) + schedule again.
- **Letter scale** (departmental decision, change in `GradeCalculator.letter()`): A ≥ 85, A- ≥ 80, B+ ≥ 75, B ≥ 70, B- ≥ 65, C+ ≥ 61, C ≥ 58, C- ≥ 55, D ≥ 50, F < 50.
- **Departmental decisions recorded here:** publishing authority = coordinator; the group's own supervisor may not sit on its panel; panel size 2–4; slots are 30 minutes.

## 4. Setup
Local emulators as before. Optional realistic data: `node tools/seed/seed-showcase.mjs` (group "Orbit Coders" with a held
defense, marks and a published result: the numbers match `GradeCalculator`). PDFs are drawn with Android's `PdfDocument`
into the app's private `cache/pdf/` and opened/shared through the existing read-only FileProvider. A sample is in
`docs/samples/transcript-orbit-coders.pdf`. Hosted: the same rules work; for full server-side slot verification
(every key, not only the count and the first one) add a Cloud Function (Pending, see limitations).

## 5. Repeatable exercise
1. `node tools/seed/seed-emulator.mjs`, then follow the P2 exercise so a group is approved and assigned.
2. `coordinator@example.edu` → **Defense Schedule** → **Schedule a defense** → the group, tomorrow 10:00, 60 min, room "Lab 2", panel = two teachers who do NOT supervise it → Save (confetti).
3. Schedule a second approved group at 10:30 with one of the same teachers → the dialog shows the clash in red; Save is refused.
4. Sign in as each panel teacher → **Defense Panels** → the group → move the sliders → **Save my marks**.
5. As the group's supervisor → complete and grade the milestones in the grade sheet.
6. Coordinator → **Grades & Reports** → group → "Ready to publish" → **Publish results**. Student → **Results & Badges** shows it; **Download PDF transcript** opens the PDF.
7. Before step 6, the student's Results screen says "Not published yet" (verify the draft is hidden).

## 6. Viva questions (Roman Urdu)
1. **Clash ko server par kaise rokte hain? (why this design?)** Har 30-minute slot ka room aur har teacher ke liye ek `bookings/{key}` document banta hai. Rules mein `update` mana hai, is liye jo slot pehle book ho gaya usay koi doosri transaction dobara nahi likh sakti, chahe do coordinators ek hi second mein save karein.
2. **8/10 aur 9/10 ka total kya?** 17/20. `GradeCalculator.sum()`: points aur max dono jor do. Unit test `equalPointScoresExportAsSeventeenOutOfTwenty`.
3. **Failure case: student draft marks dekh le?** Draft `gradeSheets/` mein hain jinhein student padh hi nahi sakta (rules). Student sirf `results/` padhta hai jo publish ke baad banta hai. Device test mein `PERMISSION_DENIED` aaya.
4. **Supervisor apne group ke panel par kyun nahi?** Conflict of interest. `DefenseValidator` aur rules dono rokte hain.
5. **Code kahan?** `core/schedule/DefenseScheduler.java`, `core/grading/GradeCalculator.java`, `data/repository/FirestoreDefenseRepository.java` (`schedule`, `publish`), `firestore.rules` (`defenses`, `bookings`, `gradeSheets`, `results`).

## 7. Evidence and limitations
| Check | Command / device | Result |
|---|---|---|
| Unit | `.\gradlew.bat testDebugUnitTest` | 110/110 PASS (`P6AndFeaturesTest` 14: clash, slot keys, form rules, 17/20, averages + letter, clamping, readiness, badges, fair share, triage, radar, workload, assistant, chat timeline) |
| Rules | `cd tools\rules-tests; npm test` (own emulator, ports 8180/9299) | 42/42 PASS (P6 ×4: booking + clash + no booking-less defense, own-marks-only + hidden draft, publish authority, milestone marks) |
| Lint | `.\gradlew.bat lintDebug` | No issues |
| Device | `P6FlowTest` on Pixel 7 emulator (Android 16) | PASS (1/1, 0 skipped): real clash refused with CONFLICT, draft hidden from student, marks 8s + 9s → 51/60 A, publish, student reads "51/60 (85%) · A", transcript PDF written |
| Phone (manual) | Infinix X625C | Defense schedule, grade sheet 76/90 A- computed live from raw marks, transcript PDF generated (23 KB) and opened in the phone's PDF chooser; screenshots `docs/screenshots/22-defense-schedule.png`, `23-grades.png`, `10-results.png` |
| Phone (automated) | `connectedDebugAndroidTest` on Infinix X625C | 6/6 PASS incl. `P6FlowTest` (2026-12-09) |
| **Pending** | | A real defense day with several coordinators; hosted Cloud Function that re-checks every slot key |

Limitations: the rules check the number of booking keys and that the first is booked, not every key (a modified client could under-book; the Cloud Function closes this). Reschedule is cancel + new. PDF layout is one simple template.
