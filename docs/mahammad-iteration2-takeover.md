# Mahammad's Iteration 2 takeover tasks

Date: 10 December 2026. Base: `iteration2-integration` at `7ccc61ed939db6dc58a1b8cb78185bc5628666b9`.

This change addresses the eight tasks taken over from Hashi. Issue #204 is the US-18 parent story; its first implementation task is #205. Existing integrated work is retained and credited below. Earlier PR #268 remains a separate contribution and test record; its old emulator results are not presented as a test run of this branch.

## Task mapping

| User story | Issue | Work in the shared application |
| --- | --- | --- |
| US-18 | #204 / task #205 | Added Reschedule Appointment to each saved appointment's details. It reloads the saved record and opens Josefina's existing form with that appointment's date/time. Cancel and device Back return without saving. Save validates again, preserves the latest doctor/location/notes, updates the selected appointment and uses the existing reminder scheduler. |
| US-19 | #211 | The integration base already supplies Edit Appointment on the selected details screen, freshly loaded doctor/location/notes and Cancel. Retained this implementation and its `AppointmentMaintenanceTest` coverage; added a stable entry selector alongside the new schedule entry. |
| US-20 | #218 | The integration base already supplies the delete confirmation dialog, explicit Cancel and dismiss handling. Retained its existing implementation and isolated cancel/delete tests. No deletion occurs merely by opening or dismissing the dialog. |
| US-23 | #223 | Connected the existing reminder toggle to persisted per-appointment enablement. Turning Off cancels the pending alarm and visible notification. Scheduling/restoration and the alarm receiver all respect Off, including a broadcast already queued for delivery. Other appointments and their lead times remain unchanged. |
| US-24 | #227 | Reused the existing configured-link validation, Android ACTION_VIEW launch and visible success/failure feedback. Added protection against runtime launch/network-access failures so they become the existing clear failure message instead of crashing the screen. |
| US-26 | #235 | Added Taken and the existing Not Taken response path to actual medication notifications. Actions share the existing response receiver/history controller. A stable dated dose instant travels with the alarm; notification dismissal, duplicate suppression and tracking registration use that same occurrence. |
| US-28 | #245 | Reused the persisted optional tracking setting and controller, including clearing pending timeouts when disabled. Made the full labelled settings row an accessible switch and added UI persistence/history-preservation checks. Startup/boot use the existing timeout restoration path. |
| US-30 | #256 | Reused the existing selected-record details screen/list and device Back handling. Added stable entry/detail/back selectors and an isolated test selecting different saved records, returning, and checking byte-for-byte unchanged history. |

## Shared contracts

- Appointment enablement lives in the existing migrated `appointment_alarm_registry` preferences under `enabled:<appointmentId>`, defaulting to On for older appointments. `AppointmentReminderScheduler.isReminderEnabled` and `setReminderEnabled` are the shared accessors. Disabling saves Off before cancelling so a queued receiver can reject delivery; enabling from the UI explicitly schedules the current appointment. This supplies the storage connection needed by the existing toggle without replacing appointment data or reminder lead-time storage.
- Daily medication alerts retain their existing clock-to-dose mapping: the dose belongs to the scheduled alarm's calendar date. `scheduled_dose_millis` preserves that dated instant through delivery delays. Legacy alarms without the extra use the most recent occurrence of their configured reminder clock; newly scheduled alarms always carry the explicit instant. Reminder-time changes, disabled medications, repeated deliveries and already-answered occurrences are rejected by the existing guards/controller.
- Notification identity is the controller's occurrence ID with notification number `1`, so responding dismisses the actual notification. Tracking begins only after Android accepts an enabled-channel notification. POST_NOTIFICATIONS, global notification enablement and channel enablement are checked first.
- Existing response/deadline semantics in the integration branch are preserved. These changes do not replace the team's response precedence policy or history schema.
- The guide video resource `medclock_guide_video_url` is still empty in the integration base. The unavailable path works; actual video opening requires the team's approved HTTPS URL. No video URL or support email has been invented.

## Verification executed

The production Kotlin logic and its actual JUnit tests compile and run with the project's Kotlin version, independently of the Android SDK:

```bash
python3 tools/check_takeover_logic.py
```

Result on 10 December 2026: **OK (25 tests)**. This includes four guide-link tests, four dated-dose tests, eleven existing reschedule-validation tests and six existing deadline tests. Compiler/JUnit dependencies come from Maven Central, are pinned in `tools/takeover-test-dependencies.json`, and are checked against SHA-256 before execution. Python syntax and `git diff --check` also passed.

## Android testbed results — passed

The hosted Android build attempt stopped while downloading the Gradle distribution with `java.net.SocketException: Network is unreachable`; this environment has no emulator/Android SDK. Mahammad subsequently reported a successful debug build, unit-test run and Android-test APK compilation on his Windows laptop.

After correcting the test's date/time label expectations, Mahammad reran the connected suite on Medium Phone Android 17 (API 37). **All 50 Android tests completed successfully: BUILD SUCCESSFUL in 2 minutes 58 seconds.** The supplied screenshot shows the completed run and zero failures.

![Successful 50-test Android run on the updated takeover branch](it2-takeover-50-android-tests.webp)

The first run had passed 49 of 50 tests. Its single failure was in `AppointmentTakeoverTest.rescheduleLoadsSelectedSavedScheduleAndCancelKeepsIt`: the screen correctly rendered `Date: 2026-12-14`, while the test expected only `2026-12-14`. The test now checks the complete `Date: ...` and `Time: ...` button labels, including after Cancel/reopening. This retains the exact saved-value check; the correction changed no application behavior. The successful rerun verifies the corrected assertions.

New device checks:

- `AppointmentTakeoverTest`: load the selected saved schedule, cancel/reopen without mutation; disable one scheduled appointment, reopen/restore without rearming it, preserve another appointment, then re-enable.
- `TakenNotificationActionTest`: deliver a uniquely seeded medication reminder, inspect its Taken action, execute the actual PendingIntent twice, retain one dated Taken response, and dismiss the matching notification. Cleanup removes only that fixture and its alarms/history row.
- `HistoryTakeoverUiTest`: select different saved records and return without changing stored JSON; toggle optional tracking and confirm persistence while retaining existing history.

The successful connected run exercised the existing `AppointmentMaintenanceTest`, `GuideFeedbackTest`, `GuideNavigationTest`, `HistoryTakeoverTest`, `HistoryDisplayTest` and `DoseResponseControllerTest`, alongside all five new device checks.

On the Windows Android Studio testbed:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

Launch the `app` configuration with **Default Activity** (`com.example.medclock.MainActivity`). The old PR's debug sample activities are not part of this integration-based branch.

## Manual acceptance checks

1. Create two future appointments. Open one, choose Reschedule Appointment, check its saved date/time, Cancel and reopen. Change its schedule and Save; verify updated details and reminder timing, preserving the other appointment. An Off reminder must stay Off when rescheduled.
2. Open Edit Appointment, check the saved doctor/location/notes, change a draft and Cancel. Verify the saved appointment is unchanged.
3. Open Delete Appointment and Cancel or dismiss the confirmation. Confirm the record/reminder remain. Confirm deletion only when explicitly selected; preserve the other appointment.
4. Turn a scheduled appointment reminder Off. Verify no pending reminder/visible alert, and that reopening/restarting does not restore it. Turn it On and verify the current schedule can be armed again.
5. Supply the approved guide URL in the resource. Open it while online, return to the app, then verify offline/no-handler failure feedback. Check the unconfigured-link message separately.
6. Schedule a near-future medication alert and grant notification access. When the real alert arrives, use Taken and check the saved medication, dated scheduled time and actual response time in History. Verify the alert disappears and duplicate actions do not add another record.
7. Turn tracking Off before a fresh alert: leaving that alert unanswered must not create a new automatic Missed row, while earlier history remains. With tracking On, verify an unanswered new alert is eligible after five minutes from its actual delivery. Android may delay background alarms; opening History reconciles due tracked occurrences.
8. Open different saved history records, verify the selected medication/status/times, return using the button and device Back, and reopen. Viewing must leave the saved data unchanged. Missed must have no fabricated response time.

## Status

Implementation, 25 standalone Kotlin/JUnit tests, the Windows Android build and the successful 50-test Android run are documented for review. The eight takeover task implementations are ready for Scrum master review and acceptance. Actual opening of the team's approved guide video still needs its configured URL and a final check; the URL is currently empty and automated guide checks use test values. Task issues and parent stories remain open for the Scrum master's acceptance workflow.
