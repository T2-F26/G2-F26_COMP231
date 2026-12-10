# Iteration 2 verification — 7 December 2026

Contributor: Mahammad Mammadov. Branch: `mahammad-iteration2-tasks`. Pull request: [#268](https://github.com/T2-F26/G2-F26_COMP231/pull/268).

This report records the build and tests run by Mahammad in Android Studio on Windows, the supplied emulator screenshots, and the limits of those checks. The tested code was commit `10fef5b95d3518dba83c0e1734e7b8c4fdbf7246`. Screenshots use separate sample records rather than personal medication data.

## Build and automated results

Mahammad ran these commands from the project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

| Check | Observed result | Evidence |
| --- | --- | --- |
| Debug build and unit-test command | `BUILD SUCCESSFUL` in 26 seconds; 44 Gradle tasks executed | [Build output](it2-evidence-build.webp) |
| Android instrumentation run | 12 tests completed on `Medium_Phone(AVD) - 17`; `BUILD SUCCESSFUL` in 49 seconds | [Android test output](it2-evidence-android-tests.webp) |
| Earlier host logic checks | 55 supply/notification/appointment assertions and 46 dose-history assertions passed, 101 assertions in total | Repeatable runner: `tools/check_iteration2_tasks.py` |

The 12 Android tests include 10 Iteration 2 storage/support checks and two existing baseline tests. They cover preference persistence, concurrent/repeated actions, response/timeout ordering, invalid-data preservation, support recreation/reopening, and loading support resources while thread network access is forbidden. The support tests currently check the unavailable fallbacks because real contact values are not configured.

The instrumentation screenshot also shows the separately installed Iteration 1 testbed on the emulator. The subsequent screenshots below show the two Iteration 2 debug activities launched from the `app` module.

## Assigned-task evidence

| Story and task issue | Verification observed today | Remaining work |
| --- | --- | --- |
| US-13, #195: retrieve saved supply and daily schedule | Sample supply `30.0 tablets` and daily times `08:00, 20:00` displayed. Mahammad confirmed they remained after reloading. Android saved-supply test passed. | Connect to and accept in the team's shared medication workflow. |
| US-13, #194: add estimated refill date field | The field displays `2026-12-22` in the sample screen. | Supply the team's production date calculation to the shared details screen. The debug sample calculation is limited to its fixture. |
| US-14, #202: low-supply notification message | A real emulator notification shows about five days of sample supply remaining and a refill message. After dismissing it, Mahammad reported that 8 days posted no new reminder while 5 days worked. | Team calculation/background-trigger integration and acceptance. |
| US-18, #208: save updated appointment schedule | Updated sample schedule displays `2026-12-11 14:30` after the guided save/reload check. Android save/preservation and invalid-update tests passed. | Shared appointment screen integration; the separate reminder-rescheduling task belongs to its assigned owner. |
| US-25, #231: display configured local support information/email | Support screen displays the correct unavailable messages for the currently empty local resource values. | **Blocked on team-confirmed support email/help text**, which Mahammad confirmed have not been agreed. |
| US-25, #232: support details after reopening/offline | Android support recreation/reopening and network-forbidden resource-loader tests passed with the current fallbacks. | **Pending:** configure confirmed contacts, then verify those actual values after reopening with emulator/phone networking disabled. This has not been claimed as an airplane-mode test. |
| US-26, #237: prevent duplicate records | Repeated Taken actions left one record. Repeated Not Taken actions added only one further record. Android concurrent-action checks passed. | Use the same history adapter for all team reminder actions and timeout writers; acceptance. |
| US-27, #241: save Not Taken with medication and times | One Not Taken row displays `Sample medication`, scheduled time `2026-12-07 10:07:02`, and response time `2026-12-07 10:07:08`. | Shared reminder-action integration and acceptance. |
| US-28, #247: save one Missed record without a response time | The sample delivery-time control made a fresh sample eligible; repeated checks left a single Missed row and three total records. Its details show scheduled time `2026-12-07 10:08:57` and no response time. Android deadline/disabled-tracking checks passed. | Team five-minute scheduler/tracking-setting integration and acceptance. The manual sample control does not demonstrate a real background timer running for five minutes. |
| US-30, #257: display selected record fields | Not Taken shows medication, scheduled time, status and response time; Missed shows medication, scheduled time and status with no invented response time. | Shared history-list/selected-record integration and acceptance. |
| US-30, #259: return navigation and unchanged saved values | Mahammad returned to history and reopened the same Not Taken record, then confirmed that scheduled time `10:07:02` and response time `10:07:08` stayed unchanged. The component does not write to the history store. | Shared navigation integration and acceptance. |

## Screenshots

### Saved supply, refill field and updated appointment

![Sample supply, daily times, estimated refill date and saved appointment](it2-evidence-supply-appointment.webp)

### Low-supply notification delivered

![Five-day low-supply notification in the Android notification panel](it2-evidence-notification.webp)

### Support screen before contact values are confirmed

![Support information and email use unavailable fallbacks](it2-evidence-support-unconfigured.webp)

### Repeated Taken actions

![One saved Taken record after repeated actions](it2-evidence-taken-once.webp)

### Not Taken storage and details

![Two saved records after recording Not Taken](it2-evidence-not-taken-list.webp)

![Not Taken details show actual scheduled and response times](it2-evidence-not-taken-details.webp)

### Missed storage and details

![Three saved records with one Missed row](it2-evidence-missed-list.webp)

![Missed details have no response time](it2-evidence-missed-details.webp)

## Review status

The Android build and test run are now verified on Mahammad's emulator; the earlier hosted Gradle-download restriction no longer describes the available Windows testbed. The code and test evidence are ready for component review. This is not acceptance of all complete user stories.

Team-confirmed support contacts and their offline acceptance, shared-screen/reminder integration, and Scrum master acceptance remain pending. The debug sample does not replace the team's refill calculation, background scheduler or tracking setting. The documented late-response correction rule also needs customer acceptance review.

No task issue or user story should be closed solely because these component checks passed. The Scrum master will perform acceptance tests and close the appropriate issues under the agreed workflow.
