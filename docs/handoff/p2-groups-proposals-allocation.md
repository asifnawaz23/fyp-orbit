# Handoff — P2 Groups, proposals, revisions, committee review and supervisor allocation

## 1. Problem, users and what they see
One traceable record from group formation to an assigned supervisor.

| User | Screen | What they see / do |
|---|---|---|
| Student | Dashboard → **Group & Proposal** (`GroupActivity`) | Create a group (becomes leader) or join with a 6-character invite code. Copy/share the code. Proposal card shows live status, the latest committee remark and **Submit / Revise proposal** (leader only; other members see *Leader submits · name*). |
| Group leader | `ProposalFormActivity` | Title, domain (dropdown), description, objectives, technologies, optional PDF (≤ 10 MB). Submits revision *n*. |
| Everyone allowed | `ProposalDetailActivity` | Current revision, **Open PDF**, and the full history: every revision and every review, each review tied to its revision. |
| Committee | **Review Queue** (`ReviewQueueActivity`) | Live list of submitted proposals, oldest first. Open → Approve / Request changes / Reject with a remark. |
| Committee | **Allocation** (`AllocationActivity`) | Approved groups. Assign / Reassign shows supervisors with live load, e.g. `Dr. Usman Tariq · 2/3 (1 free)`. Full or unavailable supervisors cannot be chosen. |
| Supervisor | **Assigned Groups** (`SupervisedGroupsActivity`) | Live list of my groups → proposal detail. A reassigned group disappears at once. |
| Faculty / Supervisor | **Expertise** (`ExpertiseActivity`) | Expertise areas and "available for new groups". Role and cap cannot be changed here. |

## 2. One action traced end to end — committee requests changes on revision 1
| Step | Exact location |
|---|---|
| Widget | `changesButton` in `app/src/main/res/layout/activity_proposal_detail.xml` |
| Activity | `ProposalDetailActivity.confirm(ReviewOutcome.CHANGES_REQUESTED)` → dialog → `ProposalDetailViewModel.review()` (`ui/proposal/`) |
| Validation | `ProposalValidator.validateRemark(true, remark)` — remark required for changes/reject |
| Repository | `FirestoreProposalRepository.review()` — one Firestore **transaction**: read `proposals/{gid}`; refuse if `currentRevision` ≠ the revision on screen (stale) or status ≠ submitted; write `proposals/{gid}/reviews/{requestId}` and update the summary |
| Backend check | `firestore.rules` → `match /proposals/{pid}` committee branch + `match /reviews/{reviewId}`: only committee, only the current submitted revision, outcome must equal new status, remark required |
| Persisted | `reviews/{id} = {revision: 1, outcome: "changes_requested", remark, reviewerUid, createdAt}`; `proposals/{gid}.status = "changes_requested"` |
| Next account | Student's `GroupActivity` listener (`GroupViewModel.watchProposal`) receives the change live: remark box + **Revise proposal** appear without refreshing |

## 3. Example records (fictional, illustrative)
```text
groups/g7      { name: "Team Orbit", leaderUid: "alice", memberUids: ["alice","bob"], inviteCode: "K7P2XQ",
                 supervisorUid: null, stage: "forming", maxMembers: 4 }
proposals/g7   { status: "submitted", currentRevision: 1, title: "Smart Attendance", groupName: "Team Orbit" }
  revisions/1  { title, description, objectives, technologies: ["Java","Firebase"],
                 storagePath: "groups/g7/proposals/1/5f0c…pdf", authorName: "Ayesha Khan" }
→ committee "changes_requested", remark "Narrow the scope to one campus."
  reviews/r1   { revision: 1, outcome: "changes_requested", remark: "Narrow the scope…" }
→ student submits v2 (revisions/2 added, revisions/1 untouched) → committee approves
→ allocation: groups/g7.supervisorUid = "sup1", supervisorLoads/sup1 { cap: 3, groupIds: ["g7"], assignedCount: 1 }
```
- **Permission example:** a student writing `status: "approved"` on their own proposal is refused (rules test "student cannot approve own proposal").
- **Stale example:** a second committee member approving revision 1 after revision 2 arrived gets *"The group submitted revision 2 while you were reviewing…"* (rules test "stale decision is refused").
- **Capacity example:** two committee members race for Dr. Usman's last slot (2/3). One transaction wins; the other is told *"… already has 3/3 groups. The last slot was just taken"*. Rules also refuse any write that makes `assignedCount > cap` or lies about the count.
- **Recovery example:** PDF upload fails on bad internet → nothing is written to Firestore; the form keeps every field and the chosen PDF; **Retry** reuses the same `requestId` so at most one revision is ever created.

## 4. How it is secured (backend = rules + transactions)
| Risk | Protection |
|---|---|
| Joining two groups / adding someone else | `users/{uid}.groupId` can be set once and only to a group that lists you; join must equal *old members + me* (`firestore.rules` groups update, join branch) |
| Guessing invite codes | `invites` can be read one code at a time, never listed; 31-character alphabet, 6 chars, `SecureRandom` (`core/InviteCodes.java`) |
| Group full | rule: `memberUids.size() <= maxMembers` (4) |
| Unrelated student reading a group, proposal, revision or PDF | `canSeeGroup()` in rules; Storage rules check membership/supervisor/committee via `firestore.get` |
| Editing history | revisions and reviews: `allow update, delete: if false` |
| Member who is not the leader submits | **Departmental decision (2026-12-09): only the leader submits and revises.** The button is disabled for other members; the repository refuses (`PERMISSION_DENIED`); `firestore.rules` (`isLeaderOf`) and `storage.rules` refuse the write and the PDF upload (rules test *P2 leader-only*) |
| Double submit / retry | transaction refuses unless status allows; same `requestId` → treated as already done |
| PDF swapped after submission | Storage write refused once `proposals/{gid}/revisions/{rev}` exists; only `application/pdf`, ≤ 10 MB |
| Over-assigning a supervisor | transaction + rules (`assignedCount == groupIds.size()`, `<= cap`, group must point at that supervisor) |
| Old supervisor after reassignment | access is computed from the *current* `groups/{gid}.supervisorUid`, so it ends immediately |
| PDF leaks | no public download links; files downloaded with the signed-in SDK into app cache, opened via `FileProvider` (read-only), deleted at sign-out |

## 5. Setup, local vs hosted
- Local (default): `fypOrbit.useEmulator=true`. Start emulators with storage:
  `npx --prefix tools/rules-tests firebase emulators:start --only auth,firestore,storage --project demo-fyp-orbit`
  then `node tools/seed/seed-emulator.mjs` (creates 10 fictional accounts and `supervisorLoads` for both supervisors with cap 3).
- USB phone: also `adb reverse tcp:9199 tcp:9199` for Storage.
- Hosted: Cloud Storage for a real project may require the Blaze plan — owner decides. Deploy rules with
  `npx --prefix tools/rules-tests firebase deploy --only firestore:rules,storage --project <id>`. Supervisor load documents must be created by an admin.
- Cap policy: `supervisorLoads/{uid}.cap` (default 3, set by admin). The app cannot change it.
- Recovery: "No active group uses this invite code" → check the code with the leader. "Group is full" → 4 members max. "Only groups with an approved proposal can be assigned" → approve first.

## 6. Repeatable exercise (three accounts, no agent needed)
Accounts from `tools/seed/seed-emulator.mjs` (password = `DEV_PASSWORD` in that file).
1. Sign in `student.a@example.edu` → **Group & Proposal** → name `Team Orbit` → **Create group**. Note the invite code.
2. Sign out. Sign in `student.b@example.edu` → **Group & Proposal** → enter the code → **Join group**. Members shows 2 of 4.
3. **Submit proposal** → fill fields (domain *Mobile Applications*, technologies `Java, Firebase`) → attach any small PDF → **Submit revision 1**. Card shows *Waiting for review*; button disabled.
4. Sign out. Sign in `committee@example.edu` → **Review Queue** → open Team Orbit → remark `Narrow the scope to one campus.` → **Request changes** → confirm.
5. Sign in `student.a@example.edu` → card shows *Changes requested* with the remark → **Revise proposal** (fields pre-filled) → change the title → **Submit revision 2**.
6. Committee → Review Queue (shows *Resubmitted*) → **Approve**. **Revision history** shows: Approved r2, Revision 2, Changes requested r1, Revision 1.
7. Committee → **Allocation** → Team Orbit → **Assign** → choose `Dr. Usman Tariq · 0/3`. Status *Assigned*.
8. Sign in `supervisor1@example.edu` → **Assigned Groups** → Team Orbit → proposal and PDF open.
9. Verify in Emulator UI http://127.0.0.1:4000 → Firestore: `proposals/<gid>/revisions/1` and `/2`, `reviews/…` with `revision` 1 and 2, `supervisorLoads/<sup1>.assignedCount = 1`.

## 7. Viva questions (Roman Urdu answers)
1. **Why this design — capacity check sirf app mein kyun nahi? (why this design?)** App ka check bypass ho sakta hai. Asal check Firestore transaction aur `firestore.rules` mein hai: `assignedCount <= cap` aur group ka `supervisorUid` load ke saath match karna lazmi hai.
2. **Do committee members ek hi waqt aakhri slot assign karein to?** Transaction dono ko same document par chalati hai; ek commit hota hai, doosra dobara parhta hai, slot full dekhta hai aur "already 3/3" error deta hai. Rules test "race for the LAST slot: exactly one wins".
3. **Failure case: PDF upload beech mein fail ho jaye?** Pehle file upload hoti hai; fail ho to Firestore mein kuch nahi likha jata, is liye koi revision missing PDF ko point nahi karti. Retry same `requestId` use karta hai.
4. **Purani revision kyun nahi badal sakte?** `revisions/{n}` aur `reviews` par rules mein `update, delete: if false`. Har review apni revision number ke saath save hota hai.
5. **Code kahan kholen?** `app/src/main/java/com/fyporbit/app/data/repository/FirestoreAllocationRepository.java` (`assign`), `FirestoreProposalRepository.java` (`commitRevision`, `review`) aur `firestore.rules`.

## 8. Evidence and limitations
See PROGRESS.md for dated results. Summary at time of writing:
| Check | Result |
|---|---|
| `.\gradlew.bat assembleDebug` | PASS |
| `.\gradlew.bat testDebugUnitTest` | PASS 49/49 (incl. `ProposalModelTest` 12, `ProposalValidatorTest` 9) |
| `.\gradlew.bat lintDebug` | PASS, 0 issues |
| Rules tests (`cd tools/rules-tests; npm test`, Firestore + Storage emulators) | PASS 19/19 incl. join, isolation, v1→v2 flow, stale review, cap, last-slot race, reassignment, PDF rules |
| `.\gradlew.bat connectedDebugAndroidTest` (Pixel_7 AVD, Android 16) | PASS 2/2 incl. `P2FlowTest.studentCommitteeSupervisorFlow` on the real Java repositories |
| Manual walk-through on AVD | PASS — create group, validation, v1, request changes, remark + Revise pre-filled, v2, approve, allocation dialog with live loads, assign, supervisor sees group |
| Bug found + fixed | Error banner right after creating a group (listener read an unconfirmed local write). Fixed in `FirestoreGroupRepository.observeMyGroup`; re-verified |
| PDF picked with the phone's file picker | **Pending** (upload path covered by `P2FlowTest`) |
| Physical Pixel 7 | **Pending** |
| Hosted Firebase / Storage billing | **Pending** (owner decision) |

Limitations: a student cannot leave a group or the leader regenerate the invite yet. Abandoned staged PDFs (upload succeeded, submit failed and never retried) are not cleaned automatically — needs a scheduled Cloud Function (hosted, Blaze). Optional Gale–Shapley matching is not built (advisory extension). Push notifications for decisions arrive with P4.
