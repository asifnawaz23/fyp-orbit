# Handoff — P3 Group workspace, tasks, milestones, weekly remarks, task review and live charts

## 1. Problem, users and what they see
Supervisors need to see which work is late and why; students need one place to plan and submit work.

| User | Screen | What they see / do |
|---|---|---|
| Student | Dashboard → **Workspace** (`WorkspaceActivity`) | Live **3D donut** of task statuses with the headline "40% approved tasks" (or "No tasks yet"), counts per status, late count, milestone progress bar, latest weekly remarks, task list with filters All / Mine / Late / To review, **New task** (title, assignee from the group, deadline). |
| Student | `TaskDetailActivity` | **Start work**, then **Submit for review** with a note and/or evidence file (PDF/PNG/JPG ≤ 10 MB). After review: the supervisor's remark. |
| Supervisor | Dashboard → **Task Reviews / Late Work / Analytics** (`SupervisedGroupsActivity`) | Live **bar chart** comparing "% approved tasks" across assigned groups, each row: approved/total, late count, "N to review". Tap → that group's workspace. |
| Supervisor | Workspace + task detail | **Approve** or **Request changes** (remark required), **Add milestone**, tick milestones done, **Add weekly remark** (saved with ISO week, e.g. 2026-W49). |
| Committee / coordinator | Dashboard → **Pipeline Charts** (`PipelineActivity`) | Live donut of all proposals by status with counts, and the list. |

## 2. One action traced — supervisor approves a submitted task
| Step | Exact location |
|---|---|
| Widget | `approveButton` in `app/src/main/res/layout/activity_task_detail.xml` |
| Activity | `TaskDetailActivity` → `TaskDetailViewModel.review(TaskStatus.APPROVED, remark)` (`ui/workspace/`) |
| Validation | `TaskValidator.validateText(required=false…)`; remark required only for NEEDS_CHANGES |
| Repository | `FirestoreWorkspaceRepository.reviewTask()` — transaction: re-reads the task, refuses unless it is still `submitted` (stale screen), writes status, reviewer, remark, `reviewedAt` |
| Backend check | `firestore.rules` → `match /tasks/{tid}` supervisor branch: only `supervises(gid)`, only from `submitted`, only `approved`/`needs_changes`, remark required for changes |
| Persisted | `groups/{gid}/tasks/{tid}.status = "approved"`, `reviewedBy`, `reviewerName`, `reviewedAt` |
| Next screen | Student's `WorkspaceViewModel` task listener → `ProgressStats.of()` → `DonutChartView.setData()` animates to the new %, without refresh. Supervisor's bar chart updates the same way. |

## 3. Example (fictional)
```text
groups/g7/tasks: 5 tasks → approved, approved, submitted, in_progress, open   ⇒ "40% approved tasks" (2 of 5)
task "Survey users" due yesterday, status in_progress                          ⇒ counted as late, LATE badge
groups/g7/milestones/m1 { title: "Requirements signed off", status: "pending" } ⇒ "0 of 1 milestones done"
groups/g7/remarks/r1 { week: "2026-W49", text: "Good start. Finish the seat map this week." }
```
- **Permission:** a student writing `status: "approved"` is refused by the rules (device test `P3FlowTest`, rules test "student cannot approve").
- **Validation:** "Request changes" with an empty remark → refused; submitting with no note and no file → "Add a short note or attach evidence".
- **Recovery:** evidence upload without internet now stops after 20 s with *"No internet connection for the file transfer. Turn on WiFi or mobile data and retry."*; nothing is written to Firestore, the retry reuses the same requestId.
- **Late rule:** late = deadline passed and not approved (`Task.isLate`). Task progress (approved/total) and milestone progress are shown separately.

## 4. Setup
Same local emulators as P2 (`auth,firestore,storage`). New rules are in `firestore.rules` (tasks, milestones, remarks) and `storage.rules` (`groups/{gid}/tasks/{tid}/…`).
`node tools/seed/seed-emulator.mjs --reset` wipes emulator data first (useful after running rules tests, which leave fixtures behind).
Phone notes found during testing: Infinix/XOS "PM/Clean" kills third-party apps with no visible screen after ~12 s (device tests keep a screen open); the Storage SDK needs the phone's WiFi/data **on** even when the backend is reached over USB; a phone with < ~1 GB free storage refuses installs and force-stops apps.

## 5. Repeatable exercise
Accounts from `tools/seed/seed-emulator.mjs`. Start from an approved group assigned to `supervisor1@example.edu` (P2 exercise).
1. Student → **Workspace** → donut says **No tasks yet**.
2. **New task** ×5 (assign yourself, any future deadline). Donut shows 0%.
3. Open three tasks → **Start work** → note "done" → **Submit for review**.
4. Supervisor → **Task Reviews** → bar chart shows the group at 0%, row says "3 to review" → open group → filter **To review**.
5. Approve two tasks; on the third → **Request changes** with an empty remark (refused) → type "Add screenshots" → save.
6. Student's workspace now reads **40% approved tasks**, "approved: 2 of 5", one task *Needs changes* with the remark.
7. Supervisor → **Add milestone** and **Add weekly remark**; student sees both.
8. Verify in Emulator UI → Firestore `groups/<gid>/tasks` statuses.

## 6. Viva questions (Roman Urdu answers)
1. **Charts library ki jagah khud kyun banaye? (why this design?)** Theme ke mutabiq 3D look, koi extra dependency nahi, aur OOP dikhane ke liye: abstract `ChartView` (Template Method) animation/accessibility sambhalta hai; `DonutChartView` aur `BarChartView` sirf apni shape draw karte hain.
2. **40% kaise nikalta hai?** `ProgressStats.approvedPercent()` = approved / total × 100, round; total 0 ho to "No tasks yet". Unit test `WorkspaceModelTest.twoApprovedOfFiveIsFortyPercent`.
3. **Failure case: student apna task approve kar de?** Rules mein member sirf open→in_progress→submitted kar sakta hai; approve sirf assigned supervisor. Device test mein `PERMISSION_DENIED` aaya.
4. **Charts live kaise hain?** Firestore snapshot listeners → LiveData → `ProgressStats` → `setData()`; doosre phone par change hote hi chart animate hota hai.
5. **Code kahan kholen?** `data/model/ProgressStats.java`, `ui/chart/ChartView.java`, `data/repository/FirestoreWorkspaceRepository.java` (`reviewTask`) aur `firestore.rules` (`match /tasks/{tid}`).

## 7. Evidence and limitations
| Check | Result |
|---|---|
| Rules tests (Firestore + Storage emulators) | PASS 26/26 (7 new P3) |
| `.\gradlew.bat testDebugUnitTest` | PASS 60/60 (`WorkspaceModelTest` 11) |
| `.\gradlew.bat lintDebug` | PASS, 0 issues (fixed DiffUtilEquals, StringFormatInvalid, 2 PluralsCandidate, DisableBaselineAlignment, Overdraw) |
| `P3FlowTest` on **Infinix X625C (Android 9)** | PASS (with and without WiFi) — 5 tasks, 2 approved ⇒ 40%, 1 late, self-approval refused, changes need remark, milestone + weekly remark |
| `P2FlowTest`, `LoginActivityTest` on the same phone | PASS when run individually (`adb shell am instrument …`) after WiFi on and screen unlocked |
| Full `connectedDebugAndroidTest` in one run on the phone | PASS 3/3 after freeing phone storage and keeping a screen in front (Infinix XOS cleaner kills apps without a visible screen) |
| Workspace / chart screenshots on the phone | Done — `docs/screenshots/workspace-donut.png, task-list.png, supervisor-groups-bars.png, pipeline-donut.png (retaken in the new UI on 2026-12-06)` |
| Evidence picked by hand through the file picker | **Pending** |

Limitations: tasks cannot be edited or reassigned after creation yet (delete while open, then recreate). No push notification on review (P4). Abandoned evidence uploads are not cleaned automatically (needs a hosted scheduled function).
