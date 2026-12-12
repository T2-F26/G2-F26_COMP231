# US-25 checks and US-26 to US-28 history tasks

| Assigned task | Implementation and verification |
| --- | --- |
| US-25: check the support details after reopening and without network access | Android recreation/reopening and network-forbidden loader tests passed on Mahammad's emulator on 7 December 2026, using the current unavailable fallbacks. Confirmed-contact offline/airplane-mode acceptance is still pending. |
| US-26: prevent duplicate dose records | One serialized preference writer and a shared JSON updater identify a dose by both its stable ID and the medication/scheduled-time pair. Repeated actions keep one record and its first explicit response. Host checks, Android concurrency tests and repeated-action sample checks passed. |
| US-27: save Not Taken with the medication and times | The same writer stores the actual response timestamp and Not Taken status. Repeated/conflicting explicit actions preserve the first explicit response. Host logic checks pass. |
| US-28: save one unanswered reminder as Missed | The save guard requires tracking to be enabled and at least five minutes since the supplied delivery time. Missed has a null response time and cannot overwrite an explicit response. Host logic checks pass. |

## History contract

Use `LocalDoseHistoryStore(existingPreferences, "doseHistory")` for every reminder action and timeout that writes this history. The read/check/write operation synchronizes on the shared preferences object, including across store instances in the same app process. Other writers must use this adapter too; it does not provide a multi-process database transaction.

Each row contains `doseId`, `medicationId`, `medicationName`, `scheduledTime`, `status` and `responseTime`. Times are epoch milliseconds for a specific dated dose occurrence, not just a time of day. Status is `Taken`, `Not Taken` or `Missed`. The response time is null for Missed.

- `recordTaken` and `recordNotTaken` accept the actual response time, defaulting to the callback's current time.
- `recordMissed` accepts the reminder's actual delivery time and the current tracking flag. The team timeout scheduler must call it; this change does not install another background scheduler or change the team's tracking setting.
- The first explicit response wins. An explicit response may correct an automatic Missed row, including a late response; its actual timestamp is retained. A later timeout cannot undo that response. This rule makes the final response independent of timeout/write ordering and should be included in customer acceptance review.
- Repeated actions return success without appending or rewriting an existing explicit response. A dose-ID conflict, invalid input, corrupt storage, or ambiguous existing duplicates are rejected without replacing the history.
- Disabling automatic tracking stops new Missed writes and keeps existing history readable.

## Debug testbed

Run `com.example.medclock.iteration2.RemainingTasksTestbedActivity` as the specified activity in the `app` debug run configuration. It uses the existing separate `mahammad_iteration2_testbed` sample preferences.

1. The initial support page uses the app's configured local resources and existing unavailable messages. The real contact fields remain unconfirmed; no address was invented.
2. Open the dose history testbed and create a new sample dose. Repeated Taken or Not Taken actions should leave one row and preserve the first response time.
3. Create a fresh sample dose. Check its unanswered reminder before five minutes: no row should be saved. Use the explicitly labelled sample-delivery control to move only the sample delivery timestamp five minutes into the past, then check again: one Missed row should appear without a response time.
4. Disable tracking and create/check a new eligible sample: no new Missed row should appear. Previous rows should remain visible.
5. Give an explicit response to an automatic Missed row: one row should remain, with the explicit status and actual response time. Further timeouts should preserve it.
6. Open a history record and use the screen or device Back action. Viewing and returning should leave its stored values unchanged.
7. For final US-25 acceptance, close/reopen the support screen with emulator/phone networking disabled and verify the confirmed contact details are unchanged. The automated thread-network restriction is a loader check, not a claim that this manual device test has run.

## Checks and remaining acceptance

Executed: 46 dose-history logic checks and the previous 55 supply/notification/appointment checks, 101 in total. Run them with `python3 tools/check_iteration2_tasks.py`.

On 7 December 2026, Mahammad ran the Android build/unit-test command successfully and completed 12 instrumentation tests on the Medium Phone Android 17 emulator. Cases include repeated Not Taken and store reopening, concurrent Taken actions, an explicit response racing a timeout, timeout boundaries/disabled tracking, corrupt-history preservation, support UI recreation/reopening and network-restricted resource loading. See the [dated verification report and screenshots](iteration2-verification-2026-12-07.md).

Repeat Android unit and device tests with `./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest`. The hosted Gradle download remains restricted, but the project built and the tests ran normally on Mahammad's Windows laptop; the successful emulator run is documented in the dated report. Shared-screen, reminder callback, tracking-setting and timeout-scheduler integration still require the team app.

US-25 is a verification task and must remain pending until its Android checks and confirmed-contact offline acceptance have actually passed. History implementation checks passing does not close the full user stories or substitute for Scrum master acceptance.
