# Moodling

A local Android app for recording your daily mood as a year-long dot calendar. One dot represents one day, its color shows the mood on a scale of 1 to 6, and each day can have a short or long description.

## Screenshots

<img src="docs/kalender.png" alt="Year calendar" width="200">
<img src="docs/bulan.png" alt="Month view" width="200">
<img src="docs/goal.png" alt="Goal calendar" width="200">
<img src="docs/cerita.png" alt="Mood stories" width="200">

## Main features

- **Year and month calendar:** the year view has 12 month blocks (3 columns x 4 rows) with weeks starting on Sunday. Tap a month block to open the month view, with date-numbered dots, a today marker, and navigation across years.
- **Day sheet:** tap today or a past day to pick a mood (1 Very bad to 6 Very good), write a description of any length, move between days, or delete with confirmation. Unsaved drafts are protected by a confirmation dialog and survive screen rotation or the system killing the process.
- **Goal calendar:** create a goal with a name, start date, and target date. Goal dots read the same mood data as the main calendar, so a change in one place shows up in the other right away. Deleting a goal does not delete mood data.
- **Mood stories:** a list of entries that have a description, newest first, grouped by month. Tap an entry to open the same day sheet.
- **Local JSON backup:** export and import all moods and goals through the system file picker. Import validates the whole file before writing to the database, shows the number of new entries, entries to be overwritten, and new goals, and keeps entries that are not in the file.
- **Light and dark themes:** follow the system setting from launch, including the window background, with six consistent mood colors and a thin outline on colors whose contrast against the background is below 3:1.

## Architecture overview

- A single Android module (`app`) with Kotlin, Jetpack Compose (Material 3), and Room (SQLite).
- Data flow: `UI -> ViewModel -> Repository -> DAO -> SQLite`, without a DI framework.
- Main packages:
  - `com.moodling.app.data`: the `MoodEntry` entity, `MoodEntryDao`, `MoodEntryValidator`, `MoodRepository`, and `MoodlingDatabase` (version 2 with a `1 -> 2` migration and schemas exported to `app/schemas/`).
  - `com.moodling.app.calendar`: pure calendar logic (`MonthCalendarGrid`), `CalendarViewModel`, `CalendarScreen`, and `DayEditorSheet`.
  - `com.moodling.app.goal`: `GoalEntity`, `GoalDao`, `GoalValidator`, `GoalProgress`, `GoalDateConverter`, `GoalViewModel`, the list/detail screens, and the goal form.
  - `com.moodling.app.story`: story grouping by month and `StoryScreen`.
  - `com.moodling.app.backup`: `BackupCodec` (Android's built-in `org.json`), `BackupRepository` (Room transactions), `BackupViewModel`, and `BackupSheet`.
  - `com.moodling.app.ui.theme`: the neutral palette, six mood colors, text contrast calculation, and contrast outlines for mood marks.

## Privacy

- No `INTERNET` permission, no accounts or login, no analytics, and no ads.
- All data is stored only in the app's local storage.
- `android:allowBackup="false"` and `dataExtractionRules` exclude data from both cloud backup and device transfer.
- Exported JSON files are not encrypted and can be read by anyone who has them.

## Building and running tests

Prerequisites: JDK 21 and the Android SDK with platform `android-34` and `build-tools 34.0.0`. The SDK location is set in `local.properties` (not tracked by git).

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

- The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.
- The lint report is created at `app/build/reports/lint-results-debug.html`.
- JVM unit tests use Robolectric (SDK 34), an in-memory Room database, and a SQLite migration test from version 1 to 2.

## Releases

GitHub Actions runs the tests, debug build, and lint on every push; the debug APK is attached to the run as an artifact. Pushing a `v*` tag also builds a signed APK and publishes it to GitHub Releases:

```sh
git tag v1.0.0
git push origin v1.0.0
```

One-time setup: create a signing key and store it as repository secrets.

```sh
keytool -genkeypair -keystore moodling.jks -storetype PKCS12 -alias moodling -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Moodling"
base64 -w0 moodling.jks | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PASSWORD
```

Keep a backup of `moodling.jks` and its password outside git. Without them, new versions cannot be installed over an existing install.

## Current limitations

- No daily reminders or notifications.
- No statistics charts, photos, home screen widget, PIN lock, or alternative color palettes.
- Each day stores only one mood and one description.
- Draft text longer than 50,000 characters is not saved directly to `SavedStateHandle`, to avoid the Android transaction limit; when the process is restored, the text is reloaded from the database.
- Goals can span at most 3,660 days, and import files can be at most 20 MB. Descriptions longer than 500,000 characters are rejected on import.
- Exported JSON files do not support password encryption yet.
