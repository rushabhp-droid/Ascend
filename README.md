# Ascend — Offline-First Android Gym Workout Tracker

**Ascend** (`com.ascend.workout`) is a 100% offline-first Native Android gym workout tracker built with **Kotlin**, **Jetpack Compose (Material 3)**, **Room**, and **Kotlinx Serialization**. Designed around a dark-first Material You interface with an optional AMOLED Background, it pairs zero-friction set logging with an **AI Prompt → JSON Routine Importer** so you can generate custom splits with any external LLM without accounts, subscriptions, or network permissions.

Ascend 1.5.5 brings the home-screen Glance widget in line with the app's Light, Dark, or System appearance, including shared Material You and blue fallback palettes plus a pure-black AMOLED surface in dark mode. The compact card now shows WEEK, VOL, and WATER metrics with contextual Log, Start, Resume, or Share controls. Install the signed APK on Android 9 or newer to update an existing release installation. [Download Ascend 1.5.5](https://github.com/rushabhp-droid/Ascend/releases/download/v1.5.5/Ascend-1.5.5.apk) · [Changelog](CHANGELOG.md)

---

## Screenshots

Captured on an Android 17 emulator using the starter routines. Tap an image to view it at full resolution.

| Workout | Live workout | Progress |
| :---: | :---: | :---: |
| [![Workout home showing today's starter routine and training metrics](docs/screenshots/workout.webp)](docs/screenshots/workout.webp) | [![Push Day workout with one completed bench press set and an active rest timer](docs/screenshots/logger.webp)](docs/screenshots/logger.webp) | [![Progress after one workout with 200 kg of volume and one weekly chest set](docs/screenshots/progress.webp)](docs/screenshots/progress.webp) |

| Routine templates | AI Routine Builder | Exercise library |
| :---: | :---: | :---: |
| [![Push and Pull templates with exercises, set counts, and rep targets](docs/screenshots/routines.webp)](docs/screenshots/routines.webp) | [![Split configuration with goal, experience, training days, session duration, and equipment](docs/screenshots/ai-builder.webp)](docs/screenshots/ai-builder.webp) | [![Searchable exercise list with muscle group and equipment filters](docs/screenshots/exercises.webp)](docs/screenshots/exercises.webp) |

| Daily hydration | Water intake calculator | Reminders and entries |
| :---: | :---: | :---: |
| [![Body Log with 800 ml logged toward a 3.60 L goal](docs/screenshots/hydration.webp)](docs/screenshots/hydration.webp) | [![Calculator with a 90-minute training session and a 3.60 L goal](docs/screenshots/calculator.webp)](docs/screenshots/calculator.webp) | [![Hourly reminders from 08:00 to 22:00 and a 300 ml water entry](docs/screenshots/reminders.webp)](docs/screenshots/reminders.webp) |

## Key Features

### 1. Physique & Training Setup
- First-launch onboarding screen (skippable, and editable anytime from **Settings** or **Progress**).
- Captures current weight (`kg` / `lbs`), height (`cm` / `ft` + `in`), age, biological sex, primary goal, training experience, weekly frequency (`2–6 days`), available equipment, and injuries/focus notes.
- Automatically seeds your **Body Log** starting baseline, pre-fills the **AI Routine Builder**, and computes **Starting vs. Current Weight**, **BMI**, and **Estimated BMR** (Mifflin-St Jeor) in the Progress tab.

### 2. Live Workout Logger & Rest Timer
- Start an empty session or launch directly from any routine template.
- Log working sets and warm-up sets (`W` toggle) with weight, reps, and optional RPE, alongside tracking-type-aware previous-session hints (`Last: 80 kg × 8`, a prior hold duration, or a prior distance/time).
- **Exercise tracking types** adapt each set row: `WEIGHT_REPS` uses weight and reps, `TIMED` records hold seconds (with optional added load) and offers a one-tap hold timer, and `CARDIO` records distance in `km`/`mi` plus elapsed minutes. Distance is stored canonically in meters.
- Automatic multi-type **Personal Record (PR)** detection: bodyweight-aware Epley 1RM (`1RM`), most reps at a comparable load (`REP`), highest set volume (`VOL`), and peak duration/distance for timed and cardio movements. Historical flags are recalculated after set or session edits.
- In each exercise card’s action menu, **swap** to another exercise while keeping the exercise position, **move** the exercise up or down, add or edit persistent **cue notes**, open the plate calculator for weight-and-reps exercises, or remove the exercise. Swapping resets completion and PR flags and seeds the new movement from its own history.
- When finishing a session launched from a template, optionally **update the routine template with live exercise and set changes**. The sync rewrites exercise order, working-set counts, and superset groups while preserving existing target rep ranges, rest, and notes.
- Elapsed-realtime rest countdown timer (`SystemClock.elapsedRealtime()`) backed by an Android `ForegroundService` (`RestTimerService`) and `AlarmManager` completion trigger with lock-screen `-15s` / `+15s` / `Skip` actions, vibration, tone alert, and Android notifications.
- **Resume Active Workout** recovery banner on cold launch with automatic pending-edit flush on backgrounding, plus **1-tap Warm-Ups** and failure (`F`) set badges (`SetType.FAILURE`).

### 3. Routine Templates & AI Routine Builder
- Pre-seeded with 31 movements and a 3-day Push / Pull / Legs split.
- Full create, edit, reorder, duplicate, and delete support.
- **Copy Prompt → Paste JSON Workflow**:
  - Builds a tailored prompt embedding your physique profile, equipment, constraints, Ascend's local exercise catalog, optional **4-week training history** summary, and strict JSON schema.
  - Paste the JSON reply from ChatGPT, Claude, Gemini, or any local model; Ascend strips markdown fences, matches existing exercises with plural/alias normalization, flags custom movements and invalid bounds, lets you edit before saving, and imports atomically into Room. An optional exercise `trackingType` is accepted; matched exercises keep their saved type, while new movements fall back to `CARDIO` for cardio exercises, `TIMED` for plank/wall-sit/dead-hang names, or `WEIGHT_REPS` otherwise.

### 4. Exercise Library, Analytics & Body Log
- Searchable exercise catalog filterable by muscle group and equipment. Custom exercises can choose `WEIGHT_REPS`, `TIMED`, or `CARDIO` tracking and save **personal cue notes**; cue notes are editable from the library and directly during a workout, and appear on the exercise card. Weight-and-reps sets have **RPE-adjusted** and **bodyweight-aware** estimated 1RM progression charts with automatic historical PR recalculation on edit/delete.
- Lifetime workout KPIs, a **PR Breakdown** with `1RM/Peak`, `Rep PR`, and `Vol PR` badges, weekly volume trend, and **Weekly Hard Sets (Last 7 Days)** per muscle group.
- **Consistency & Streak:** a 12-week calendar heatmap shades each day by workout intensity, tracks active days, shows progress toward the weekly workout goal from your physique profile, and counts consecutive weeks that meet it.
- **Muscle Readiness & Mesocycle:** readiness percentages, recent hard sets, and hours since last trained are shown for recently trained muscle groups with `Ready` / `Recovering` / `Needs Rest` states. The mesocycle card tracks block week, 14-day average RPE, high-RPE sessions, deload suggestions, an active-deload toggle, and a **Start New Mesocycle Block** action. Deload mode lowers progressive-overload suggestions to about 75% load and 70% reps.
- Inspectable session history shows timed holds and cardio distance/time correctly, alongside a bodyweight/body-fat/circumference log.
- System, Light, and Dark themes. On Android 12+ (`API 31+`), a wallpaper-derived **Material You** color scheme is the default and tracks live wallpaper changes. A Material 3 Expressive tonal fallback is used when dynamic color is unavailable or disabled. Settings also offers an optional **AMOLED Background** toggle that applies a pure `#000000` dark canvas while preserving Material You accents.

### Revamped UI & navigation

- Bottom navigation keeps **Workout**, **Routines**, **Exercises**, and **Progress** one tap away. Routine editing opens in a dedicated full-screen editor with a 2×2 control grid and non-overflowing `CompactIntegerField` inputs.
- Workout home opens with a **Today Telemetry Strip** (weekly workouts and goal progress, today's hydration total with quick-log, and mesocycle block status) above a single Today card: before you train, it shows today's scheduled/rotation **TODAY** routine with **Start Workout** and **Start Empty Workout**; once you complete a workout (with ≥1 completed set), it shows only the **Completed Today** summary card (with **Share Picture**) and switches to the next day's workout after 12:00 AM. Below it, Muscle Readiness shows recent recovery and Weekly Momentum tracks your streak, working sets, and eight weeks of training volume. Browse all templates in **Routines**.
- Generate and share a themed `1080×1350` PNG **Workout Summary Picture** (`WorkoutShareCardRenderer` + `FileProvider`) from the post-workout summary dialog, Home's Completed Today card, and the **Progress → History** session detail sheet.
- During a workout, a compact two-line header, auto-collapsed completed exercises, a bottom-docked thumb quick-adjust bar (±weight/±reps or ±5s/±1min, complete/undo), and a separate docked `RestTimerBanner` keep logging controls reachable without covering set rows.
- Progress uses a 3-segment **Analytics | History | Body Log** switcher. The consistency heatmap adds month headers, an intensity legend, and tap-to-inspect day tooltips; deleting a completed session is non-destructive and surfaced through an **UNDO** snackbar.
- Hydration uses a tabbed sheet: **Log & Today** for quick/manual logging, and **Goal & Reminders** for the daily goal and reminder schedule.
- Accessible `TermInfoButton` `(i)` glossary dialogs explain advanced fitness and app terms throughout the UI.

### Phase 2 workout tools

- **Progressive Overload Advisor.** For weight-and-reps movements, Ascend uses prior completed sets, the target rep range and recorded RPE to suggest adding reps, increasing load or repeating a weight. Warm-ups are excluded, bodyweight movements progress by reps, timed/cardio movements are skipped, and deload mode suggests roughly 75% load with about 70% reps.
- **Plate Calculator & Warm-up Generator.** Choose a target and bar in kg or lb to see plates per side and the achievable load. Preview a ramp to the working weight and insert it into the exercise. Regenerating replaces pending warm-ups and keeps completed ones.
- **Supersets and drop sets.** Assign exercises the same numbered group in a template or live workout. Add a drop set with an editable starting load of 80% of the preceding positive load, rounded to the nearest 0.5 kg.
- **EMOM and circuit timers.** Set work duration and round count. EMOM repeats the work interval with no separate rest phase. Circuit mode supports a rest interval.

### Hydration tracking

- In **Progress → Body Log**, tap a cup to add water to today’s total. Open the tabbed **Water Calculator & Reminder Settings** sheet—**Log & Today** for quick/manual logging and entry deletion, **Goal & Reminders** for the calculator and reminder schedule. The Workout telemetry hydration card and water-drop icon open the same sheet.
- Enter your bodyweight, choose a session duration for training days, and adjust for warm conditions. Tap **Apply Goal** to save the estimate, or enter your own daily goal. The app displays liters and milliliters or US fluid ounces according to your unit preference.
- Enable **Hydration Reminders** to choose an interval and daytime window. With App Lock off, a reminder can log one cup directly. With App Lock on, reminders show a generic message.
- Water entries are stored on-device in milliliters and travel with your JSON backups.

### Health Connect and workout shortcuts

- In Settings, grant Health Connect access to exercise sessions and body weight. Manual sync sends up to 40 completed sessions and 50 weight entries through on-device IPC. It reads external weights from the past 30 days and counts external sessions from the past 14 days. Watch data comes through apps that write to Health Connect. Optional auto-sync exports newly finished workouts and newly logged weights.
- With App Lock off, the **home screen widget** and **Quick Settings tile** use the non-exported `WorkoutShortcut` activity alias: they open your active workout, open today's completed workout summary/share flow, or start today's scheduled/rotation workout (`RoutineSorter.selectTodayRoutine`), falling back to Workout if no routine exists. The public launcher ignores shortcut extras. Widget and tile commands are not accepted from arbitrary external callers.
- The Glance widget uses `AscendWidgetStateMapper` and observes the active session, routines, completed sessions, daily hydration, and weekly goal to render a minimal card pairing **Today's Workout** with contextual **Log**, **Start**, **Resume**, or **Share** controls and a 3-stat **WEEK / VOL / WATER** metrics strip. Ascend schedules an automatic midnight `AlarmManager` refresh when App Lock is off so the widget and tile roll over to the next day's workout after 12:00 AM, and refreshes after set, routine, water, profile, and backup changes.
- The widget follows Ascend’s **Light**, **Dark**, or **System** appearance setting through the same palette resolver as the app, covering Material You, the cool-blue fallback, and a pure-black AMOLED surface in dark mode. Changing appearance settings refreshes widgets already placed on the home screen.
- With App Lock on, both shortcuts show a generic prompt to open Ascend and hide workout and routine details; the widget switches off its Room collections. Changing App Lock requests updates for both. If Ascend is locked when you tap a shortcut, the command remains pending through recreation and runs only after unlock and onboarding are satisfied.

### App Lock & Backups

- With App Lock enabled, unlock with your backup PIN or fingerprint. Credentials and retry deadlines are encrypted with Android Keystore (`AES-256-GCM`) and excluded from Android backups. Five incorrect PIN submissions trigger a 30-second cooldown. `FLAG_SECURE` blocks app-switcher screenshots while App Lock is enabled or the app is locked, and the backup-PIN setup dialog uses `SecureFlagPolicy.SecureOn`.
- **Export & Restore JSON Backups:** Export a versioned JSON snapshot through the share sheet, or pick a backup file in Settings via Android's document picker to preview counts and **Merge** or **Replace All** atomically inside Room.
- Android cloud backup and device-to-device transfer exclude the workout database, app preferences, and encrypted lock secrets.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language** | Kotlin `2.4.21` (AGP built-in Kotlin) |
| **UI** | Jetpack Compose (Compose BOM `2026.08.00`), Material 3, Navigation Compose `2.10.2` |
| **Database** | Room `2.8.5` (KSP `2.3.14`, exported schemas in `app/schemas/`) |
| **Health Connect** | `androidx.health.connect:connect-client:1.1.0` |
| **Home screen widget** | `androidx.glance:glance-appwidget:1.2.0` and `androidx.glance:glance-material3:1.2.0` |
| **Serialization** | `kotlinx-serialization-json` `1.13.0` |
| **Build System** | AGP `9.5.3`, Gradle `9.9.3`, Java `17` bytecode (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`) |

---

## Architecture & Project Structure

Ascend follows a clean single-activity offline-first architecture with manual DI (`AppContainer`) and canonical metric storage (`kg`, `cm`, distance in meters, and water in milliliters) converted to/from `kg`/`lbs`, `cm`/`ft-in`, `km`/`mi`, and `ml`/`fl oz` at the ViewModel/UI boundary:

```text
app/src/main/
├── java/com/ascend/workout/
│   ├── AscendApplication.kt             # Initializes AppContainer & seeds starter catalog
│   ├── MainActivity.kt                  # Edge-to-edge FragmentActivity, AppLockScreen, FLAG_SECURE & shortcut dispatch
│   ├── di/AppContainer.kt               # Manual DI container (DB, Preferences, Repo, Timer, lock, Health Connect, hydration reminders)
│   ├── data/
│   │   ├── local/
│   │   │   ├── AscendDatabase.kt        # Room DB (7 entities, v4 schema export enabled)
│   │   │   ├── Converters.kt            # Enum type converters, including ExerciseTrackingType
│   │   │   ├── SeedData.kt              # 31 starter exercises + 3 PPL templates
│   │   │   ├── dao/Daos.kt              # ExerciseDao, RoutineDao, WorkoutDao, BodyMetricDao, WaterIntakeDao
│   │   │   └── entity/Entities.kt       # Room entities, tracking fields & @Relation wrappers
│   │   ├── preferences/UserPreferences.kt # SharedPreferences + StateFlows (settings, profile, mesocycle)
│   │   ├── repository/                  # AscendRepository facade + ExerciseAndRoutine, WorkoutSession, MetricsAndHydration & BackupRestore delegates
│   │   └── security/                    # AppLockManager and Keystore-backed LockSecretsStore
│   ├── domain/
│   │   ├── ai/AiRoutineCodec.kt         # Prompt builder & resilient AI JSON importer
│   │   ├── analytics/TrainingAnalytics.kt # Heatmap, streaks, readiness & mesocycle calculations
│   │   ├── export/DataExportCodec.kt    # Full JSON snapshot serializer/decoder
│   │   ├── model/Enums.kt               # MuscleGroup, Equipment, SetType, ExerciseTrackingType, etc.
│   │   ├── overload/OverloadAdvisor.kt  # Progression and deload suggestions
│   │   ├── security/PinHasher.kt        # PBKDF2 PIN hashing and verification
│   │   └── util/                        # WorkoutMath, WaterCalculator, PrRecalculator, RoutineSorter, plates, warm-ups
│   ├── health/HealthConnectSyncManager.kt # On-device session and weight sync
│   ├── hydration/                       # AlarmManager water reminders and quick-add receiver
│   ├── timer/WorkoutTimerManager.kt     # Elapsed-realtime countdowns, beep, vibration, alerts
│   ├── widget/
│   │   ├── AscendWorkoutWidget.kt       # Glance widget, midnight AlarmManager refresh & CompleteNextSetAction
│   │   └── AscendWidgetStateMapper.kt   # Pure widget snapshot mapper (active, completed-today, rotation, locked)
│   ├── tile/AscendQuickTileService.kt   # Quick Settings shortcuts through WorkoutShortcut
│   └── ui/
│       ├── navigation/AscendNavHost.kt  # NavHost, onboarding gate, bottom nav & pending shortcut handling
│       ├── share/WorkoutShareCardRenderer.kt # 1080×1350 PNG workout summary card & FileProvider sharing
│       ├── theme/                       # Theme.kt + WallpaperColorScheme.kt (Material You + Expressive fallback + AMOLED)
│       ├── components/                  # CommonComponents, WorkoutToolsSheets, HydrationSheets, HydrationLogTab & HydrationGoalRemindersTab
│       ├── viewmodel/                   # Workout/Routines/ProgressAndLibrary ViewModels + WorkoutTelemetryCalculators & ProgressCalculators
│       └── screens/                     # Workout/WorkoutHome/ActiveWorkout + ExerciseLogCard/SetRowItem/RestTimerBanner/ExercisePickerSheet, Routines/RoutineEditor, AiRoutine, Exercises, Progress + Analytics/History/BodyMetrics tabs, SettingsSheet/Sections/PinDialogs, PhysiqueSetup & AppLock
└── res/xml/file_paths.xml               # FileProvider path (`shared_cards/`) for PNG workout card sharing
```

All features live in the existing `app` module. The workout sheets in `ui/components/WorkoutToolsSheets.kt` use `domain/util/PlateCalculator.kt`, `domain/util/WarmupGenerator.kt`, and the interval modes in `timer/WorkoutTimerManager.kt`. Analytics live in `domain/analytics/TrainingAnalytics.kt`; progression logic lives in `domain/overload/OverloadAdvisor.kt`; historical PR flags come from `domain/util/PrRecalculator.kt`; hydration math lives in `domain/util/WaterCalculator.kt`. Android integration entry points are `health/HealthConnectSyncManager.kt`, `hydration/WaterReminderManager.kt`, `widget/AscendWorkoutWidget.kt`, and `tile/AscendQuickTileService.kt`.

### Room Database Schema

Room schema v4 contains all seven tables. `MIGRATION_1_2` adds nullable `supersetGroup` to routine exercises and workout sets, adds `setType` with default `WORKING`, and marks existing warm-ups as `WARMUP`. `MIGRATION_2_3` adds exercise `cueNotes` (default `""`) and `trackingType` (default `WEIGHT_REPS`), backfills cardio and known timed movements, and adds nullable set `durationSeconds`/`distanceMeters` plus default-false `isRepPr`/`isVolumePr`. `MIGRATION_3_4` creates `water_intake_logs`, indexed on `recordedAt`. Exported schemas `1`, `2`, `3`, and `4` live under `app/schemas/`. JSON backups stay at schema version 1 and include water entries. AI routine JSON stays at version 1 and accepts an optional exercise-level `supersetGroup` from 1 through 6 and an optional `trackingType`.

- `exercises` — Built-in & custom movements (`muscleGroup`, `equipment`, `instructions`, `cueNotes`, `trackingType`, `defaultRestSeconds`)
- `routine_templates` & `routine_exercises` — Ordered routine templates with target sets, rep ranges, rest durations, and superset groups
- `workout_sessions` & `workout_sets` — Active/completed sessions and sets with canonical `weightKg`, `reps`, `rpe`, `durationSeconds`, metric `distanceMeters`, `isWarmup`/`setType`, completion time, and `isPr`/`isRepPr`/`isVolumePr`
- `body_metrics` — Timestamped bodyweight, body fat %, and circumference entries (`waistCm`, `chestCm`, `armCm`, `thighCm`)
- `water_intake_logs` — Timestamped water entries with canonical `amountMl`, indexed by `recordedAt`

---

## AI Routine JSON Schema

When importing a plan via **AI Routine Builder**, external LLMs are prompted to return `schemaVersion: 1` JSON (single routine objects, JSON arrays, and markdown code fences are also accepted):

```json
{
  "schemaVersion": 1,
  "routines": [
    {
      "name": "Day 1 - Upper Body",
      "splitTag": "Upper/Lower",
      "description": "Strength & hypertrophy upper focus",
      "exercises": [
        {
          "name": "Barbell Bench Press",
          "muscleGroup": "CHEST",
          "equipment": "BARBELL",
          "trackingType": "WEIGHT_REPS",
          "sets": 4,
          "repMin": 6,
          "repMax": 8,
          "restSeconds": 120,
          "notes": "Keep 2 reps in reserve"
        }
      ]
    }
  ]
}
```

`trackingType` is optional and is not part of the generated prompt schema; accepted values are `WEIGHT_REPS`, `TIMED`/`ISOMETRIC`/`TIME`, and `CARDIO`/`DISTANCE`. Existing catalog matches keep their saved tracking type.

---

## Design System

Visual tokens and component guidelines are documented in [DESIGN.md](DESIGN.md):
- **Material You** wallpaper-derived color scheme by default on Android 12+ (`API 31+`, with automatic `WallpaperColors` derivation when an OEM preset locks system accents to monochrome greyscale), plus a cool-blue Material 3 Expressive tonal fallback (`#0F131A` canvas, `#191F29` / `#232B38` containers, `#8EC5FF` primary, `#B7C9DF` secondary, `#7FD49B` readiness/success, `#394354` hairline borders; light fallback `#F8FAFF` / `#155FA0`)
- Optional **AMOLED Background** toggle for dark mode (pure `#000000` canvas, `#0A0A0C` surface containers, `#272732` hairline borders) that preserves the active Material You accents
- Revamped UI: Today Telemetry Strip with a single TODAY routine, readiness and weekly momentum cards, compact active header with auto-collapsed exercises and a docked quick-adjust/rest bar, full-screen routine editor, 3-segment Progress with heatmap tooltips and session UNDO, and a tabbed Hydration sheet
- Accessible `TermInfoButton` `(i)` glossary dialogs and tabular figures (`tnum`) across all timers, weights, reps, and analytics

---

## Building & Running

### Android Studio
1. Open the repository root in **Android Studio** (`2026.2.2+` / AGP `9.5.3`, Gradle `9.9.3`, `compileSdk = 37`, `minSdk = 28`).
2. Select the `app` run configuration and deploy to a device or emulator.

### CLI Build Script
Use `./build-apk.sh` (auto-discovers JDK `17`–`25` and the Android SDK, uses local Gradle `9.9.0` if the wrapper archive isn't cached, runs unit tests, and outputs to `./dist/`):

```bash
./build-apk.sh                    # Runs testDebugUnitTest + assembleDebug -> dist/ascend-debug.apk
./build-apk.sh release            # Builds dist/ascend-release.apk for local installation
./build-apk.sh release --skip-tests
./build-apk.sh debug --install    # Builds debug APK and installs via adb
./build-apk.sh release --install  # Installs the minified release build via adb
```

The script signs local release APKs with this machine's debug key so they can update a debug installation signed on the same machine. GitHub release APKs use the project’s release signing key so Android can install updates over earlier published versions.

### Unit Tests and Lint
Unit tests live under `app/src/test/java/com/ascend/workout/` (`WorkoutMathTest`, `WaterCalculatorTest`, `RoutineSorterTest`, `PinHasherTest`, `AiRoutineCodecTest`, `OverloadAdvisorTest`, `PlateCalculatorAndWarmupTest`, `DataExportCodecTest`, `PrRecalculatorTest`, `TrainingAnalyticsTest`, `ThemeColorSchemeTest`, `ProgressCalculatorsTest`, `WorkoutTelemetryCalculatorsTest`, `AscendWidgetStateMapperTest`, and `WorkoutShareModelTest`), and instrumented Room migration tests for `v1 → v2`, `v2 → v3`, and `v3 → v4` live under `app/src/androidTest/java/com/ascend/workout/AscendMigrationTest.kt`:

```bash
./gradlew testDebugUnitTest lintDebug
```

For 1.5.5, all 95 JVM tests passed. The most recent lint run reported 0 errors and 2 existing GradleDependency notices. Device testing on Android 17 with an isolated minified test package confirmed forced Light and Dark, System switching, toggling Material You, and AMOLED black. Instrumented migration tests and live wallpaper switching were not run for this release.

---

## License

Licensed under the MIT License — see [LICENSE](LICENSE).
