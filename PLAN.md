# Moodling: specification

A local Android app. A year-long dot calendar: one dot = one day, its color = that day's mood, and every mood can have a description.

## Working rules
- Work on **only the requested phase**, then stop and report the result. The foreman will review it before the next phase.
- Do not add features or dependencies beyond this document. If one seems necessary, ask first.
- Do not commit or push. The foreman handles git.
- Report the commands you ran with their actual results, including failures.

## Technology
- Kotlin, Jetpack Compose (Material 3), Room (SQLite). A single `app` module.
- Package and applicationId: `com.moodling.app`. App name: `Moodling`.
- `compileSdk` 34, `targetSdk` 34, `minSdk` 26. JDK 21 to run Gradle.
- Choose stable versions of AGP, Kotlin, Compose BOM, and Room that are compatible with compileSdk 34.
- The SDK location is read from `local.properties` (not tracked by git). Platform android-34 and build-tools 34.0.0 are already installed.
- The Gradle Kotlin DSL, version catalog, and Gradle wrapper are kept in the project.
- Flow: UI -> ViewModel -> DAO -> SQLite. No DI framework and no multi-module setup.

## Privacy
- No `INTERNET` permission, login, analytics, or ads.
- `android:allowBackup="false"`, and data is excluded from both cloud backup and device transfer (`dataExtractionRules`).

## Data
Table `entries`:

| Column | Type | Notes |
|---|---|---|
| `date` | TEXT, primary key | Local ISO date `yyyy-MM-dd` |
| `mood` | INTEGER | Required, 1 to 6 |
| `description` | TEXT | Mood description, may be empty |
| `updatedAt` | INTEGER | Epoch milliseconds |

- One day = one mood + one description. Saving again on the same date updates that entry.
- Moods outside 1..6 and dates after today are rejected before reaching the database.

## Mood scale

| Scale | Label | Color |
|---|---|---|
| 1 | Very bad | `#8B1E1E` |
| 2 | Bad | `#D9572B` |
| 3 | Not great | `#E9A23B` |
| 4 | Okay | `#A9C46C` |
| 5 | Good | `#3F9C8F` |
| 6 | Very good | `#2F6FB5` |

There is only one palette. Numbers and labels are always shown in the sheet, so moods are not distinguished by color alone.

## Theme
Follows the phone's light/dark theme from launch via `isSystemInDarkTheme()`, including the window background when the app opens. The six mood colors are the same in both themes.

## Design direction
Character: honest, calm, personal, like a diary filled in one dot a day. This direction was put together using the unslop principles by @heydamir (CC BY 4.0).

- **Color belongs only to mood.** Background, text, buttons, and navigation are neutral. Do not use Material's default purple scheme or dynamic color. No gradients, glows, shadows, emoji, or card wrapping the calendar.

| Role | Light | Dark |
|---|---|---|
| Background | `#F7F7F5` | `#141415` |
| Primary text | `#1E1E1C` | `#EDEDEB` |
| Secondary text | `#62625D` | `#A3A39E` |
| Empty dot | `#DEDEDA` | `#2E2E30` |

- **Signature:** dots with a description have a small hole in the middle, like beads, in the background color. The same mark is used in Mood Stories. No other decoration.
- **Dots:** full circles of equal size. Future days are only a thin outline. Today gets a ring in the primary text color with a gap. In the dark theme, mood 1 dots get a thin light outline so their deep red stays visible.
- **Type:** the year number uses `FontFamily.Serif` 32sp; everything else uses the system font, 12sp and up, weight 400/500, tabular figures. No all caps.
- **Layout:** multiples of 4dp, 16dp edge margins. Page header: year on the left, previous/next year arrows on the right (48dp touch targets). Then month labels, the grid, and the legend. Date labels only need 1, 5, 10, 15, 20, 25, 30. Row height fills the screen with a 20dp minimum; on short screens the grid can scroll.
- **Legend:** six dots numbered 1 to 6, with "Very bad" at the left end and "Very good" at the right end.
- **Interface text:** short, no exclamation marks, no greetings.
- **Motion:** only a brief color transition when a dot changes. No looping animations.

## Screens (all text in English, in `strings.xml`)
1. **Calendar (main):** 12 month columns x 31 date rows, with the whole year visible at once. Empty days are gray, nonexistent dates are left blank, today gets a ring, future days are dimmed and locked. Dots with a description get a small mark. The year can be changed.
2. **Day sheet (bottom sheet):** full date, 6 mood options, a multi-line field "What made you feel this way?", save, delete with confirmation, and arrows to the previous/next day. Mood is required; the description is optional with no length limit. Unsaved text must not be silently lost when changing days, closing the sheet, or rotating the screen.
3. **Mood Stories:** a list of entries with a description, newest first, with mood color, date, and content. Tap to open the same sheet.

## Phases

### Phase 1: project setup
A project skeleton following the Technology and Privacy sections, an Android `.gitignore`, and one Compose Activity showing the text "Moodling". No database or features yet; Room is added in phase 2.

Passes if:
- `.\gradlew.bat assembleDebug` and `.\gradlew.bat lintDebug` succeed.
- The APK exists in `app/build/outputs/apk/debug/`.
- The merged manifest does not contain the `INTERNET` permission.

### Phase 2: database and validation
Entity, DAO, database, and validation. Passes if the tests for saving, editing, deleting, moods outside 1..6, and future dates all succeed.

### Phase 3: calendar
The Calendar screen from database data. Passes if the tests for leap years, nonexistent dates, and the today marker succeed.

### Phase 4: mood and description sheet
The complete sheet. Passes if data is still there after the app is force closed and unsaved text is protected.

### Phase 5: calendar by month
Replaces the 12 x 31 grid from phase 3. This section overrides the old grid description in "Screens" and "Design direction"; the rules for color, story holes, the today ring, and future days stay the same.

- **Year view:** 12 month blocks, 3 columns x 4 rows. Each block has a short month name (Jan, Feb, Mar, Apr, May, Jun, Jul, Aug, Sep, Oct, Nov, Dec) above a 7-column grid. Columns are weekdays starting on Sunday, so the 1st shifts according to its weekday. The whole year is visible at once without scrolling on a 393x851dp screen.
- **Month view:** tapping a block opens that month with large date-numbered dots, weekday labels (Sun to Sat), and previous/next month arrows. Tapping a dot opens the day sheet. The back button leads to the year view.
- In the year view, the touch target is the month block, not the dot, because the dots are too small for fingers.
- Months after the current month cannot be opened. The view and selected month survive screen rotation.

Passes if the tests for the position of the 1st, 6-week months, leap and non-leap February, and the December to January transition succeed, and both views have been checked on a phone.

### Phase 6: goal calendar
The user creates a named goal with a start date and target date, then sees every day leading to the target as a mood-colored dot.

- **Table `goals`:** `id` (automatic key), `name` (required, not empty), `startDate` and `targetDate` (TEXT ISO; target after start). Room moves to version 2 with a tested 1 to 2 migration; the `entries` table does not change and must not be lost.
- **Moods are not copied.** Goal dots read the same `entries` as the calendar, so filling in a mood in one place shows up in the other right away.
- **Goal list:** name, days left, and percent. There can be more than one goal. Add, edit, and delete with confirmation; deleting a goal does not delete moods.
- **Goal screen:** name, one dot per day from start to target (both included), then "Days left: 64 · 28%". The rules for color, story holes, the today ring, and future days are the same as in the calendar. Tapping today or a past day opens the day sheet.
- **Calculation:** days left = target minus today, at least 0. Percent = days elapsed divided by the number of days from start to target, rounded down, clamped to 0 to 100. Before the start date it shows "Not started"; after the target it shows "Completed".

Passes if the tests for calculation (start day, middle, target, before, after, across years, leap year), validation, and migration succeed, and it has been checked on a phone.

### Phase 7: finishing
Mood Stories, a final dark mode check on all screens, TalkBack labels, JSON export/import (moods and goals) through the system file picker (import is fully validated before writing, and asks for confirmation before overwriting), and the README. Passes if the full flow works on an emulator or phone.

## Out of scope
Reminder notifications, statistics charts, photos, widgets, lock screen wallpaper, PIN lock, palette switching, and multiple entries per day.
