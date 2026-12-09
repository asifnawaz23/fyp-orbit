# Handoff: P5 Archive, filters, topic trends, similarity, recommendations, idea lab and advisory matching

## 1. Problem, users and what they see
Before P5, past projects were lost after each defense. Nobody could quickly tell whether a new proposal copied an old one, or which supervisor fitted it. P5 keeps an archive and adds **explained** suggestions. Every card says *where* the result came from and *why*. All analysis runs on the phone with transparent rules (TF-IDF and keyword lexicons). **This build uses no AI model or AI provider**, and nothing is sent to a third party.

| User | Screen | What they see / do |
|---|---|---|
| Everyone active | Dashboard → **Project Archive** (`ArchiveActivity`) | Search, plus filter chips for Year, Domain, Supervisor, Language and Technology ("SHOWING 2 OF 16"). Tap a project for its record, a domain check and related projects (`ArchiveDetailActivity`). |
| Coordinator | Archive → **Archive an approved project** | Pick an approved proposal that is not archived yet. It is copied once; a retry says "Already in the archive". |
| Coordinator / committee | **Topic Trends** (`TrendsActivity`) | Bar chart of domains (count and change from the previous year), "Rising: …", and a per-year list. Archived projects and this year's live proposals are both counted. |
| Committee / coordinator | **Similarity Check** → proposal, or proposal screen → **Similarity and supervisor insights** (`ProposalInsightsActivity`) | Summary (original sentences), domain check, top 3 similar archived projects with % and shared terms, recommended supervisors with their score breakdown. |
| Committee | **Advisory Matching** (`MatchingActivity`) | Gale–Shapley suggestion for every approved group without a supervisor, a "stable: yes" proof and unmatched groups. Nothing is assigned here; an **Open Allocation** button leads to the real assignment. |
| Student | **Idea Lab** (`IdeasActivity`) | Skills pre-filled from the profile. The student's idea is checked against the archive (near match / related / unrelated), shown with supervisors who guided similar work, past projects using their skills, and starter ideas that are never near copies of the archive. |

## 2. One action traced: the coordinator archives an approved project
| Step | Exact location |
|---|---|
| Widget | `archiveButton` in `app/src/main/res/layout/header_archive.xml` |
| Activity | `ui/insight/ArchiveActivity.pickProjectToArchive()` reads approved proposals once, removes those already archived, shows a dialog, then calls `archive()`. An `archiving` flag stops double taps. |
| Repository | `FirestoreArchiveRepository.archiveApprovedProject()` runs one transaction: it reads `archive/{gid}` (returns false if it exists), the proposal (must be `approved`), the latest revision and the group, then writes one record. The summary comes from `ExtractiveSummarizer`; the language/tool split comes from `TechCatalog`. |
| Backend check | `firestore.rules` → `match /archive/{aid}`: coordinator only, `aid == sourceGroupId`, `get(proposals/aid).status == 'approved'`, field whitelist and sizes, `archivedBy == uid`, `archivedAt == request.time`, and no update or delete. |
| Persisted | `archive/{gid} { title, year, domain, summary, description, technologies, languages, supervisorUid, supervisorName, groupName, sourceGroupId, archivedBy, archivedAt }` |
| Next screen | Every open Archive list updates live through `observeArchive`. A student filtering Year 2026 sees it. |

Analysis trace (committee): `insightsButton` (`activity_proposal_detail.xml`) → `ProposalInsightsActivity.maybeAnalyse()` waits for proposal, revision, archive and supervisors → `InsightScreenActivity.compute()` runs `SimilarityChecker`, `DomainClassifier`, `ExtractiveSummarizer` and `SupervisorRecommender` on the AppExecutors pool → cards are drawn on the UI thread.

## 3. Example (fictional)
```text
proposal "Smart Bus Tracker": "Students miss university buses because timings change without notice."
  → Near match 61% with archive/arc-2022-bus "Smart Bus Tracker for Campus Shuttles" · shares bus, location, live, smart, timing · 2022 · Dr. Usman Tariq
  → Unrelated 11% with "Blood Donor Finder"
  → Best fit Dr. Usman Tariq 92% = expertise: Mobile Applications · guided 2 past Mobile Applications projects · 3 of 3 slots free
idea "Home Recipe Planner …" → highest score 7% → Unrelated
archive/g7 created once → second archiveApprovedProject(g7) returns false (still one record)
```
- **Permission:** a student, the committee, or the coordinator for an *unapproved* group cannot create archive records; nobody can edit or delete one; pending staff cannot read the archive (rules tests P5 ×2).
- **Validation:** the record must have a 5–120 character title, an integer year between 2000 and 2100, and a description of at least 30 characters. An extra field (e.g. `grade`) is refused.
- **Recovery / outage:** if the archive or the supervisor list fails to load, the insight card says "Archive unavailable: similarity skipped… the decision buttons do not depend on this check", and the other cards still show. Review buttons are on a different screen (`ProposalDetailActivity`), so manual review always works. If the analysis throws, the screen says "Analysis failed on this phone. Manual review is not affected."
- **Concurrency:** `compute()` uses an `AtomicInteger` generation counter, so when a live listener fires twice, an older result never overwrites a newer one.

## 4. Setup
- The archive fixtures are in `tools/seed/archive-fixtures.json` (15 **fictional** projects, 2022–2025). `node tools/seed/seed-emulator.mjs` writes them to `archive/` and resolves seeded supervisors' uids. The same file is read by the unit tests, so thresholds are checked on the same data.
- The rules tests wipe the emulator, so run `node tools/seed/seed-emulator.mjs --reset` before device testing.
- **AI provider:** none in this build, so there is no API key in the app. If the department later wants an LLM summary or idea generator, it must run in a trusted backend (e.g. a Cloud Function holding the key) and its cards must be labelled `InsightSource.AI_PROVIDER` with the real response. The on-device cards remain as the fallback. This is a departmental decision (owner: coordinator) and is **Pending**.

## 5. Repeatable exercise
Accounts come from the seed (password in `DEV_PASSWORD`). Run `seed-emulator.mjs --reset` first.
1. `student.a@example.edu` → **Idea Lab**. Skills show "Java, Android", and "4 projects use your skills" appears.
2. Type: *Students miss university buses because shuttle timings change. An Android app shows live GPS location of each shuttle on a map.* → **Check and suggest**. Expect **Near match** with "Smart Bus Tracker for Campus Shuttles" (2022) and Dr. Usman Tariq under "Supervisors who guided similar work".
3. Clear the idea and type a recipe planner idea. Expect "Looks new: no close archived project".
4. Submit a proposal with the bus text (P2 exercise). `committee@example.edu` → **Similarity Check** → open it. Expect a near match card and "Best fit: Dr. Usman Tariq".
5. Approve it. `coordinator@example.edu` → **Archive** → **Archive an approved project** → pick it. Expect a snackbar "Archived: …". Repeat: the dialog no longer lists it.
6. Filter **Year: 2026**. The new project is shown. **Topic Trends** shows 2026 in the year list.
7. `committee@example.edu` → **Advisory Matching**. Each approved group without a supervisor gets a suggested pair, and the first card says "Stable result: yes".
8. Verify in the Emulator UI → Firestore `archive/<groupId>`.

## 6. Viva questions (Roman Urdu)
1. **AI model ki jagah TF-IDF aur keyword rules kyun? (why this design?)** Har result explainable aur reproducible hai: card batata hai kaunse words match hue aur score kya hai. Koi secret key phone mein nahi, internet ki zaroorat nahi, aur unit tests same fixtures par 81% near copy vs 7% unrelated saabit karte hain.
2. **Similarity kaise nikalti hai?** `TfIdfIndex`: har word ka weight = frequency × rarity (idf), phir dono vectors ka cosine. 40% ya zyada = near match, 15% = related. Code: `core/insight/TfIdfIndex.java`, `SimilarityChecker.java`.
3. **Failure case: archive load na ho (outage)?** Similarity card "Archive unavailable" dikhata hai, baqi cards chalte hain, aur approve/reject buttons alag screen par hain, is liye manual review ruk nahi sakta.
4. **Gale–Shapley sirf advisory kyun?** Assignment capacity ke saath transaction aur rules mein enforce hota hai (P2). Matching sirf suggestion deta hai, aur `isStable()` check karta hai ke koi group aur supervisor dono ek doosre ko zyada pasand na karte hon.
5. **Code kahan dekhein?** `ui/insight/InsightScreenActivity.java` (`compute`, AtomicInteger), `core/insight/StableMatcher.java`, `data/repository/FirestoreArchiveRepository.java` (`archiveApprovedProject`), `firestore.rules` (`match /archive/{aid}`).

## 7. Evidence and limitations
| Check | Command / device | Result |
|---|---|---|
| Unit | `.\gradlew.bat testDebugUnitTest` | 96/96 PASS. New `InsightEngineTest` 17: near copy 81% vs unrelated 7%, self-exclusion, empty archive, classifier 14/15 fixtures, summary order, trends and rising domain, supervisor ranking never recommends a full supervisor, skill matches, ideas < 40% similar and deterministic, Gale–Shapley capacity + stability + blocking-pair detection, filters, language split |
| Rules | `node --test firestore.rules.test.mjs` | 38/38 PASS (P5 ×2) |
| Lint / build | `lintDebug`, `assembleDebug` | No issues; BUILD SUCCESSFUL |
| Device | `connectedDebugAndroidTest` on Infinix X625C (Android 9) | **5/5 PASS**, 0 skipped. `P5FlowTest`: near copy flagged against the seeded archive, unapproved archive refused, archive once (retry returns false), student filters by year + text |
| Manual (phone) | Checked by hand on the phone (old-UI screenshots removed 2026-12-09) | Idea Lab near match + ideas, Archive domain filter, Topic Trends, Proposal insights (similarity + supervisors) |
| **Pending** | | Advisory Matching screen by hand with several waiting groups; hosted AI provider (departmental decision); large-archive performance (> 500 projects; filtering is on the phone) |

Limitations: the classifier is a keyword lexicon (it filed "Campus Wi-Fi Coverage Analyzer" under Mobile instead of Networking). Ideas come from a fixed local catalogue of 12 templates. Matching for groups uses the proposal title and domain, not the full description.
Next action: P6 (defense scheduling, rubric grades, workload, PDF export).
