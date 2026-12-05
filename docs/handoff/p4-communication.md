# Handoff: P4 Group chat, announcements, meetings, audio/video, reminders and QR attendance

## 1. Problem, users and what they see
Groups and supervisors talked on outside apps, so meeting history and attendance were lost. P4 keeps the conversation, meetings and attendance with the project.

| User | Screen | What they see / do |
|---|---|---|
| Student / supervisor | Workspace → **Chat** (`ChatActivity`) | Message bubbles for the group only, a "Sending 2…" pending counter and "No connection. Retrying in 2 s (attempt 1)" when there is no internet |
| Supervisor | Workspace → **Meetings** (`MeetingsActivity`) | **Schedule meeting**: title, agenda, date, time, 15–120 min. List of upcoming meetings first, then history. |
| Everyone in the group | `MeetingDetailActivity` | Live countdown, **Join call** (Jitsi room `https://meet.jit.si/FypOrbit-{roomId}`), **Remind me** (an alarm 15 min before the start) |
| Supervisor | Meeting detail | **Show attendance QR**: a new code every 30 s, each valid for 45 s, and a live attendance list. **End meeting** saves a summary. |
| Student | Meeting detail | **Scan attendance QR** (camera). "Checked in" appears; a second scan says "You are already checked in.". |
| Coordinator / committee | **Announcements** | Post to All, Students or Staff. Students only see All and Students. |

## 2. One action traced: a student scans the attendance QR
| Step | Exact location |
|---|---|
| Widget | `scanButton` in `app/src/main/res/layout/activity_meeting_detail.xml` |
| Activity | `MeetingDetailActivity` → ZXing `ScanContract` → `onScanned(text)` → `QrPayload.parse(text)` (strict format `fyporbit:att:{gid}:{mid}:{token}`) |
| Thread-safety on the phone | `AttendanceRegister.tryMark(mid, uid)` is `synchronized`, so a double tap only sends once |
| Repository | `FirestoreCommunicationRepository.checkIn()`: a transaction returns `false` if `attendance/{uid}` already exists, otherwise creates it |
| Backend check | `firestore.rules` → `match /attendance/{studentId}`: the student writes only their own record, must be a group member, the meeting must be live, the token must equal `meeting.qrToken`, `request.time < qrExpiresAt`, and there is no `update` |
| Persisted | `groups/{gid}/meetings/{mid}/attendance/{uid} { name, checkedInAt }` |
| Next screen | The supervisor's `attendanceList` updates live through the snapshot listener ("3 checked in") |

Chat trace: `sendButton` (`activity_chat.xml`) → `ChatActivity.send()` → `ChatViewModel.send()` → `ChatOutbox.enqueue()` (producer) → consumer thread → `FirestoreCommunicationRepository.sendMessageBlocking()` (create-if-absent by `clientId`) → `groups/{gid}/messages/{clientId}` → the other member's listener shows the bubble.

## 3. Example (fictional)
```text
meetings/m1 { title: "Weekly sync", status: "live", qrToken: "Xk3...20 chars", qrExpiresAt: now+45s, roomId: "abcdefgh12345678" }
scan 1 → attendance/stu1 created            → "Checked in"
scan 2 → transaction sees record → false   → "You are already checked in." (still 1 record)
token "WRONG-token-zzzzzzzz"               → PERMISSION_DENIED
announcements/a1 { audience: "staff" }     → hidden from students (the query filters with whereIn [all, students])
```
- **Recovery:** if the code has expired, the message says "This QR code has expired or is not for your group. Scan the current code." If a chat send fails, the outbox sleeps with back-off and retries the same `clientId`, so there are no duplicates.
- **Validation:** a meeting in the past gives "The meeting time is in the past". A title under 3 characters is refused. A chat message must be 1–1000 characters.

## 4. Setup
- Local emulators, the same as P2/P3. Phone over USB: `adb reverse tcp:8080 tcp:8080` (and 9099, 9199), then `.\gradlew.bat installDebug -PfypOrbit.emulatorHost=127.0.0.1`.
- Libraries: `com.google.zxing:core:3.5.3` and `com.journeyapps:zxing-android-embedded:4.3.0`. Camera permission is requested at runtime; the camera is not a required hardware feature.
- Calls: Jitsi opens in the browser or the Jitsi app, so no SDK key is needed. Reminders use `AlarmManager` and `MeetingReminders$Receiver`; Android 13+ asks for notification permission.
- **Push notifications (FCM)** need hosted Firebase and a trusted server (Cloud Functions). They are not active in emulator mode; see the limitations below.

## 5. Repeatable exercise
Starting point: a group assigned to `supervisor1@example.edu` (P2 exercise). Two phones, or one phone plus switching accounts.
1. Student → Workspace → **Chat** → send "Salam sir". Supervisor → same group → **Chat** shows it.
2. Supervisor → Workspace → **Meetings** → **Schedule meeting** → "Weekly sync", today, 5 min from now, 30 minutes → Save.
3. Both open the meeting: the countdown runs. Tap **Remind me**.
4. Supervisor → **Show attendance QR**. The code changes every 30 s.
5. Student (second phone) → **Scan attendance QR** → point it at the code → "Checked in". Scan again → "You are already checked in."
6. The supervisor sees "1 checked in". **End meeting** → summary "ER diagram reviewed" → Save. The meeting moves to history with "summary saved".
7. Coordinator → **Announcements** → post to Staff. The student does not see it; supervisor1 does.
8. Verify in the Emulator UI: `groups/<gid>/meetings/<mid>/attendance` contains one document.

## 6. Viva questions (Roman Urdu)
1. **QR har 30 second baad kyun badalta hai? (why this design?)** Taake koi student QR ki photo WhatsApp par bhej kar ghar se attendance na laga sake. Token 45 s ke baad expire hota hai aur rules server time se check karte hain.
2. **Do baar scan karne par do records kyun nahi bante?** Phone par `synchronized tryMark`, server par transaction, aur rules mein `update` allowed nahi. Teen layers hain.
3. **Failure case: chat bhejte waqt internet band ho?** `ChatOutbox` ka consumer thread back-off ke saath sleep karke wahi message dobara bhejta hai; message ka id `clientId` hai, is liye duplicate nahi banta.
4. **Student staff announcement kyun nahi dekh sakta?** Rules sirf allowed audience padhne dete hain, aur query `whereIn audience [all, students]` lagati hai, kyunke rules filter nahi hote.
5. **Code kahan dekhein?** `ui/meetings/MeetingDetailActivity.java` (`onScanned`, `toggleQr`), `core/concurrent/ChatOutbox.java`, `firestore.rules` (`match /attendance/{studentId}`).

## 7. Evidence and limitations
| Check | Command / device | Result |
|---|---|---|
| Rules | `node --test firestore.rules.test.mjs` | 36/36 PASS (P4 ×5: chat member-only + immutable, meeting supervisor-only, attendance token/expiry/once, announcements audience) |
| Unit | `.\gradlew.bat testDebugUnitTest` | 79/79 PASS (`ConcurrencyLabTest` 12, `P4AndStaffModelTest` 6) |
| Lint | `.\gradlew.bat lintDebug` | 0 issues |
| Device | `connectedDebugAndroidTest` on Infinix X625C (Android 9) | Full suite 4/4 PASS (2026-12-06). `P4FlowTest`: staff approval, chat through the outbox (duplicate retry gives 2 messages), meeting + QR, wrong token denied, repeat check-in gives 1 record, staff announcement hidden from the student |
| **Pending** | by hand | Two-device Jitsi call; scanning a QR with the real camera; FCM push (needs hosted Firebase + Cloud Functions); reminder alarm firing on Android 13+ |

Limitations: there is no RTDB yet (Firestore listeners are fast enough for group chat); chat has no file attachments; FCM push is designed for a Cloud Function trigger on `messages`/`announcements` and is not implemented in the client.
Next action: P5 (archive, filters, AI assistance).
