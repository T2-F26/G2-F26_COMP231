# US-13, US-14 and US-18: Mahammad's assigned tasks

This change implements the assigned supply/schedule retrieval, low-supply notification message, and appointment schedule saving functions. Android build, storage tests and sample-screen checks were verified on Mahammad's emulator on 7 December 2026. Shared-screen integration and final acceptance remain pending. See the [dated verification report and screenshots](iteration2-verification-2026-12-07.md).

| Story | Implementation |
| --- | --- |
| US-13 | `MedicationSupplySchedule.read` retrieves the selected medication's saved supply, unit, dosage, daily times and stock timestamp. `LocalMedicationSupplyScheduleSource` reads local preferences. Missing or invalid values remain unavailable. |
| US-14 | `LowSupplyMessage` builds the medication-specific message for an eligible estimate of seven full days or less. `LowSupplyNotifier` checks notification access, creates a channel and posts a notification with a tap action. Reposting for the same medication updates its notification. |
| US-18 | `AppointmentScheduleUpdate` validates a new date/time and changes only the selected appointment's schedule in saved JSON. `LocalAppointmentScheduleStore.save` commits the change and reports success or failure. Other fields and appointments are preserved. |

## Connect to the team's app

- Supply: the default source uses the `medclock_demo_medications` preferences and `medications` key from Mareena's existing store (`c5b2b749a14278c827d3aaba698c97a940e18124`). It can also receive the team's `SharedPreferences` instance explicitly. The saved keys are `id`, `name`, `supplyQuantity`, `supplyUnit`, `dosage`, `doseTimes` and `stockUpdatedAtMillis`.
- Refill field: pass the shared date calculation result to `EstimatedRefillDateField`. The testbed includes a reference calculation only for its known sample dosage/supply units; it does not replace the team's production calculation.
- Notifications: call `LowSupplyNotifier.show(medicationId, medicationName, estimatedDays)` when the team's low-supply calculation supplies a valid estimate. This task does not schedule background supply checks. Android 13+ notification permission must be granted first; the testbed requests it when its notification button is pressed.
- Appointments: construct `LocalAppointmentScheduleStore(existingAppointmentPreferences)` and call `save` from the shared Save action. Refresh the appointment view only on success. The JSON uses the existing `appointments` key and each record's `id`, `date` and `time`. The team's appointment reminder rescheduling remains a separate task.

## Run the debug testbed

1. Open the project in Android Studio and choose the `app` debug variant.
2. In the app run configuration, choose **Specified Activity** and select `com.example.medclock.iteration2.Iteration2TestbedActivity`.
3. Run on an emulator or phone. Press **Load sample records**. These records use the separate `mahammad_iteration2_testbed` preferences.
4. US-13: check supply `30.0 tablets`, daily times `08:00, 20:00` and the sample estimated refill date. Reload the saved records.
5. US-14: use the test estimate `5`, press **Post test notification**, grant permission if requested, and inspect the notification drawer. Try `8`; no low-supply notification should be posted for that estimate. Try denied permission as well.
6. US-18: edit the date/time and press **Save changes**. Check the displayed saved values, reload, then close/reopen the testbed. Try `2026-02-30` or `24:00`; the saved schedule should remain unchanged. Edit again and press **Cancel changes** to discard the draft.

The debug activity is not part of release builds. The shared launcher screen is unchanged.

## Verification

- Executed: **55 logic checks passed** for the three production Java helpers using the pinned JSON-java `20250517` dependency. These cover normal and missing data, invalid/duplicate schedules, notification threshold boundaries, date/time validation and preservation of other appointment data.
- Executed: resource XML and whitespace checks.
- Executed on Mahammad's Windows laptop on 7 December 2026: successful debug build/unit-test command and 12 completed Android instrumentation tests, including `Iteration2StorageTest` for preference reads/writes and rejected updates.
- Verified in the sample testbed: saved supply and daily times, displayed refill date, delivered five-day low-supply notification, reported suppression above seven days, and saving/reloading an updated appointment. The screenshots and scope limits are in the dated report. Shared-screen integration and final acceptance remain pending.

Run the host logic checks with a JDK and Python:

```bash
python3 tools/check_iteration2_tasks.py
```

The script downloads the test JSON implementation at commit `24fafcffebf2f217fe7aa2d60438019893a0a509`, compiles the actual production Java helpers, and executes the checks. The JSON implementation is a test dependency; Android supplies `org.json` for the app itself.

With the Android SDK and Gradle available, run:

```bash
./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest
```

Android notification implementation references: [Create a notification](https://developer.android.com/develop/ui/compose/notifications/create-notification), [notification permission](https://developer.android.com/develop/ui/compose/notifications/notification-permission).
