# MedClock

MedClock is an offline-first Android application for medication schedules, estimated supply, appointments, reminders and dose-response history.

## Build and verify

Open this folder in Android Studio and install the Android SDK and Gradle/JDK versions required by the existing project configuration. On Windows, from the project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Connected tests require an emulator or Android device. The release APK requires your own signing setup; no signing keys are included.

## Source organization

- `app/src/main`: production code and resources; four bundled User Guide videos in `res/raw`.
- `app/src/test`: local unit tests.
- `app/src/androidTest`: device and UI tests.
- `app/src/debug`, `app/src/testDebug`: diagnostic components and debug-only verification.

Support is accessed through Settings > Support. All four User Guide videos are bundled and require no network. Sending support email uses an external email application and normally needs internet. Medication supply is an estimate, not confirmation that medication was taken.

Legacy storage and alarm identifiers are intentionally retained for compatibility with earlier installations. Do not rename them without a tested migration. Historical development evidence and contributor attribution remain in the original project archive and Git history; they are not part of this cleaned source package.
