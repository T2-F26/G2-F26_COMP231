# MedClock

**COMP231 — Team 2 | Fall 2026 | Centennial College**  
**Release:** 1.0 (v1.0.0) | **Platform:** Android 8.0 (API 26) or later

MedClock is an offline-first Android application that helps users organize their medications, daily dose schedules, medication supply, upcoming medical appointments and reminders. It provides a single place to manage these responsibilities without requiring an online account or a remote database.

[Download MedClock APK](https://github.com/T2-F26/G2-F26_COMP231/releases/download/v1.0.0/MedClock_v1.0.apk) · [Release information](https://github.com/T2-F26/G2-F26_COMP231/releases/tag/v1.0.0) · [Design documents](docs/design/) · [Project issues](https://github.com/T2-F26/G2-F26_COMP231/issues)

## Project objectives

- Help users organize medication schedules and healthcare appointments.
- Provide local reminders based on user-defined schedules.
- Estimate remaining medication supply and refill dates.
- Provide a simple interface for independent use or use with assistance.
- Keep medication and appointment records on the device.

MedClock is an organizational tool. It does not provide medical advice, recommend dosages, automatically order prescriptions or verify whether medication was actually taken.

## Project team

| Team member | Project role |
| --- | --- |
| Josefina Sellanes | Development team member |
| Mahammad Mammadov | Development team member |
| Shusant Tamang | Development team member; Scrum Master from November 30, 2026 |
| Hashi Mohamed | Development team member; initial Scrum Master |
| Sean Villamonte | Development team member |
| Tonmoy Ghose | Development team member |
| Mareena Rahimi | Development team member |

**Instructor:** Jake Nesovic  
**Department:** ICET, School of Engineering Technology and Applied Science, Centennial College

Individual task ownership, changes to responsibilities and contributions are documented in the TAC Technical Report and GitHub issues, pull requests and commit history.

## Intended users

- **Independent Medication User:** Manages personal medication records, schedules, supply, reminders and appointments.
- **Use with Support:** Uses the same application with help from a caregiver, family member or healthcare professional.

Both roles share the same application features. MedClock does not provide separate caregiver accounts or remote monitoring.

## Features

### Core features

| Feature | Description | User stories |
| --- | --- | --- |
| Medication management and reminders | Add, view, edit and delete medications; configure daily schedules and reminder times; enable or disable reminders. | US-01–10 |
| Medication supply and refill estimation | Record available supply and calculate estimated remaining supply and refill dates. | US-11–13 |
| Low-supply reminders | Warn users when the estimated remaining supply reaches seven days or less. | US-14 |
| Appointment management | Add, view, edit, reschedule and delete medical appointments. | US-15–20 |
| Appointment reminders | Receive reminders and configure their lead time or disable them. | US-21–23 |

### Non-core features

| Feature | Description | User stories |
| --- | --- | --- |
| Help and support | Access four bundled offline user guide videos and technical support contact information. | US-24–25 |
| Medication history | Record Taken and Not Taken responses; optionally track unanswered reminders as Missed; view saved history. | US-26–30 |

When tracking is enabled, an unanswered reminder can be recorded as Missed after the five-minute response period expires and the timeout is processed. A recorded status is not proof of medication adherence. Refill estimates are based on recorded supply and the medication schedule, not verified consumption.

## Agile development and release schedule

MedClock was developed using an Agile/Scrum approach. User stories were prioritized, estimated, divided into development tasks and tracked through GitHub issues, branches and pull requests.

| Milestone | Planned dates (2026) | Planned user stories | Story points |
| --- | --- | ---: | ---: |
| Iteration 1 | October 26 – November 22 | 17 | 65 |
| Iteration 2 | November 23 – December 10 | 13 | 41 |
| Release 1.0 demonstration | December 13 | 30 | 106 |

### Iteration 1 — Essential functionality

**October 26 – November 22, 2026**

- Medication records and daily dose schedules.
- Medication reminders and reminder settings.
- Medication supply recording.
- Appointment records and initial appointment reminders.
- Planned scope: US-01–12, US-15–17 and US-21–22.

The 17 planned stories were divided into 64 development tasks. Some integration work continued into Iteration 2; the Iteration 1 parent story issues were closed on November 24–25. An [Iteration 1 build](https://github.com/T2-F26/G2-F26_COMP231/releases/tag/v1.0-iteration1) was published on GitHub on December 9.

### Iteration 2 — Remaining functionality and integration

**November 23 – December 10, 2026**

- Refill date estimation and low-supply warnings.
- Remaining appointment management and reminder controls.
- Offline user guide and technical support.
- Medication dose responses and history.
- Integration, testing and documentation.
- Planned scope: US-13–14, US-18–20 and US-23–30.

The 13 planned stories were divided into 53 original development tasks. All 30 parent story issues and 117 original development task issues were closed by December 10 according to the project progress records. Issue closure is distinct from final acceptance testing.

### Release 1.0 — Final demonstration

- **December 12, 2026:** [v1.0.0 published on GitHub](https://github.com/T2-F26/G2-F26_COMP231/releases/tag/v1.0.0).
- **December 13, 2026:** Final Release 1.0 demonstration.
- Total planned scope: **30 user stories and 106 story points**.
- Final demonstration: **88 of 90 acceptance tests passed (97.78%)**; **28 of 30 user stories accepted**.

## Technology stack

| Technology | Purpose |
| --- | --- |
| Kotlin and Java | Android application logic |
| Jetpack Compose and Material 3 | User interface |
| Android Studio | Development and debugging |
| Gradle | Build and test automation |
| SharedPreferences and JSON | App-private local data storage |
| Android AlarmManager | Local reminder scheduling |
| Android NotificationManager | Reminder and warning delivery |
| Git and GitHub | Version control, collaboration and task tracking |
| Draw.io / Visual Paradigm Online | Architecture and design diagrams |

## System architecture

MedClock runs on a single Android device. The application groups medication, supply, appointment, history and support features behind a shared user interface. Android provides local alarm scheduling and notifications. Medication records, appointment records, history and settings are stored locally using SharedPreferences and JSON.

The application does not require a MedClock server, cloud database or internet connection for its main features. Technical support email is optional and uses an installed external email application.

### Architecture and design documents

Editable diagrams are available in [`docs/design/`](docs/design/). Open the `.drawio` files using [diagrams.net](https://app.diagrams.net/).

| Document | Editable source |
| --- | --- |
| Architecture — Release 1.0 | [Architecture](docs/design/MedClock_Architecture_Release_1.0.drawio) |
| A.1 — Use Case | [Use Case](docs/design/MedClock_Use_Case.drawio) |
| A.2 — Activity | [Activity](docs/design/MedClock_Activity_Diagram.drawio) |
| A.3 — Class | [Class](docs/design/MedClock_Class_Diagram.drawio) |
| A.4 — Object | [Object](docs/design/MedClock_Object_Diagram.drawio) |
| A.5 — Entity Relationship | [ERD](docs/design/MedClock_ERD.drawio) |
| A.6 — Package | [Package](docs/design/MedClock_Package_Diagram.drawio) |
| A.7 — Component | [Component](docs/design/MedClock_Component_Diagram.drawio) |
| A.8 — Sequence | [Sequence](docs/design/MedClock_Sequence_Diagram.drawio) |
| A.9 — Deployment | [Deployment](docs/design/MedClock_Deployment_Diagram.drawio) |

The original paper prototypes and early architecture are documented in the TAC Report. The editable diagram set was formalized for final technical documentation and committed on December 14, 2026; it should not be treated as evidence that those files existed in earlier iterations. The ERD represents logical data relationships rather than physical SQL tables.

## Installation

### Install the release APK

1. Open the [official MedClock release](https://github.com/T2-F26/G2-F26_COMP231/releases/tag/v1.0.0).
2. Download `MedClock_v1.0.apk` to a compatible Android device.
3. Open the APK and follow Android's installation prompts. If needed, allow installation from the trusted app used to open the APK.
4. Open MedClock. Allow notifications and alarm access when required for reminders.
5. Add a medication or appointment and configure its reminder settings.

Android notification permissions, alarm access and device settings can affect reminder delivery. The application should not be relied on as the only means of managing essential medication schedules.

### Build from source

Requirements: Android Studio, the Android SDK and a compatible JDK for the repository's Gradle configuration. The project uses minimum SDK 26 and target SDK 37.

Clone and open the repository in Android Studio:

```bash
git clone https://github.com/T2-F26/G2-F26_COMP231.git
cd G2-F26_COMP231
```

On Windows, run from the project root:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Connected tests require an Android emulator or physical device. Building a signed release APK requires a signing configuration; no signing keys are included.

## Repository structure

```text
G2-F26_COMP231/
├── app/
│   └── src/
│       ├── main/          # Production code and resources
│       ├── test/          # Local unit tests
│       ├── androidTest/   # Device and UI tests
│       ├── debug/         # Debug-only diagnostics
│       └── testDebug/     # Debug-only verification
├── docs/
│   ├── design/            # Editable architecture and design diagrams
│   └── ...                # Iteration notes and verification evidence
├── gradle/                # Gradle wrapper configuration
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

Production source packages under `com.example.medclock` include `screens`, `data`, `schedule`, `reminders`, `supply`, `appointments`, `history`, `support` and `ui.theme`. Four offline guide videos are bundled in `app/src/main/res/raw`.

## Testing and verification

Testing includes local unit tests, Android instrumentation/UI tests, integration testing and acceptance tests defined for the user stories.

| Final demonstration result | Recorded outcome |
| --- | ---: |
| Acceptance tests | 90 |
| Passed | 88 |
| Failed | 2 |
| Pass rate | 97.78% |
| Accepted user stories | 28 / 30 |

The two incomplete acceptance items concerned disabling an appointment reminder (US-23) and displaying an empty medication history (US-29). These are the results of the December 13 demonstration, not a claim about a later retest. Later code cleanup does not change these recorded results without separate verification.

Development verification records:

- [Iteration 2 remaining tasks](docs/iteration2-remaining-tasks.md)
- [Refill, low-supply and appointment work](docs/iteration2-us13-us14-us18.md)
- [December 7 verification](docs/iteration2-verification-2026-12-07.md)
- [Iteration 2 takeover and integration notes](docs/mahammad-iteration2-takeover.md)

### Development screenshots

The following screenshots are existing Iteration 2 verification evidence; they are not necessarily identical to the final release interface.

| Supply and appointment verification | Medication reminder verification |
| --- | --- |
| ![Supply and appointment evidence](docs/it2-evidence-supply-appointment.webp) | ![Reminder evidence](docs/it2-evidence-notification.webp) |

| Taken response details | Missed response details |
| --- | --- |
| ![Taken response evidence](docs/it2-evidence-taken-once.webp) | ![Missed response evidence](docs/it2-evidence-missed-details.webp) |

## Help and support

Open **Settings → Support** in MedClock to access the bundled user guide and technical support information. Guide videos are available without internet access. Sending an email normally requires an installed email application and internet access.

## Privacy and project limitations

- User records are stored in app-private local storage. MedClock does not use a remote account or cloud synchronization.
- Android backup is disabled in the application manifest. Removing the application or clearing its data may remove locally stored records.
- Medication reminders and history are organizational aids, not medical advice or proof of adherence.
- Supply and refill dates are estimates.
- Legacy storage and alarm identifiers are intentionally retained for compatibility with earlier installations. Do not rename them without a tested migration.
- The project excludes web access, smartwatch synchronization, live medical consultations and direct integration with hospitals or pharmacies.

## Acknowledgements

MedClock was developed as a Team 2 academic software engineering project for COMP231 at Centennial College during Fall 2026. Project planning, design decisions, task assignments, acceptance testing and individual contributions are documented in the TAC Technical Report and repository history.
