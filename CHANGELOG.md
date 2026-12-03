# Changelog

All notable changes to **Ascend** (`com.ascend.workout`) are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Planned

- Direct smartwatch sync.

## [1.5.5] - 2026-12-03

### Changed

- Make the Glance home-screen widget follow Ascend's Light, Dark, or System appearance setting with shared Material You and blue fallback palettes, including a pure-black AMOLED surface in dark mode. Already placed widgets refresh after an appearance change.
- Show WEEK, VOL, and WATER metrics on the compact widget card with contextual Log, Start, Resume, or Share controls. App Lock continues to hide private widget details, and widget state still updates from on-device workout and hydration data.

## [1.5.4] - 2026-12-03

### Added

- Generate and share a themed `1080×1350` PNG summary card of any completed workout (`WorkoutShareCardRenderer` + `FileProvider`) from the post-workout summary dialog, Home's Completed Today card, and Progress → History session detail sheet.

### Changed

- Display a single Today workout card on the dashboard: once you complete a workout (with at least one completed set), show only that Completed Today card and switch to the next scheduled/rotation workout after 12:00 AM.
- Update the Glance home-screen widget and Quick Settings tile to track today's active, completed-today (with a Share shortcut), or next rotation workout accurately, with automatic midnight alarm refreshes when App Lock is off.
- Add unit test coverage for `RoutineSorter.selectTodayRoutine`, `AscendWidgetStateMapper`, and `buildShareSummaryModel`.

## [1.5.3] - 2026-12-03

### Changed

- Split the repository facade into focused exercise/routine, workout session, metrics/hydration, and backup/restore delegates, and modularize the ViewModels that consume them.
- Break up the workout, progress, and hydration UI into smaller screen and component files, including dedicated hydration log/reminder tabs and settings sections.
- Extract telemetry, analytics, body-stat, history-summary, and routine-structure calculations into testable helpers with JVM regression coverage.

## [1.5.2] - 2026-12-03

### Changed

- Bound AI JSON paste (`512_000` chars) and backup JSON import (`10 MB` stream cap and `10_000_000` chars) before JSON AST parsing.
- Move App Lock PIN hashing/verification off the UI main thread onto `Dispatchers.Default` with submit guards and cooldown checks across Settings dialogs.
- Hoist the active-session recovery timestamp formatter to `DateTimeFormatter`, compute `TrendLineChart` min/max bounds in one pass, and remove unused imports and a redundant ViewModel wrapper.

### Fixed

- Enforce `SecureFlagPolicy.SecureOn` on the Change Backup PIN and Disable App Lock PIN dialogs, matching setup protection.
- Scope `RestTimerService`'s notification tap intent to Ascend's package explicitly.
- Clip clickable exercise library cards cleanly to their rounded corners.

## [1.5.1] - 2026-12-03

### Changed

- Replace the purple Material 3 Expressive fallback palette and launch window backgrounds with a cool-blue palette (`#8EC5FF` dark primary, `#155FA0` light primary).
- Refresh wallpaper color checks across both `ON_START` and `ON_RESUME`.

### Fixed

- Derive a Material You tonal `ColorScheme` directly from `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` whenever the OS dynamic overlay returns an achromatic/monochrome preset (such as Nothing OS's preset theme), so Ascend's accent and surface tones still update with wallpaper changes.

## [1.5.0] - 2026-12-03

### Added

- Apply a Material You wallpaper-derived color scheme by default on Android 12+, with an expressive dark fallback and an opt-in AMOLED dark overlay that preserves the active accents.
- Focus the workout home on a Today telemetry strip, a single TODAY routine hero with **Start Workout** and **Start Empty Workout**, muscle readiness, an eight-week volume trend, and a bottom-docked quick-adjust/rest bar with a compact active header.
- Show today's hydration in the workout telemetry strip with a one-tap quick-log chip that opens the tabbed calculator and reminder sheet.
- Use a full-screen routine editor with a 2×2 control grid, a three-segment Progress view with heatmap tooltips and session UNDO, and a tabbed hydration sheet with in-context glossary help.

### Changed

- Reduce background work by sharing cold dashboard flows, streaming daily hydration totals from Room, aggregating PR and analytics data in single passes, and caching routine sort keys.
- Keep Settings state tied to the active ViewModel and collect picker/dialog state only while its surface is open to reduce recomposition from optional supplied state paths.
- Polish the empty TODAY and readiness states with muted helper text, clearer spacing, and a full-width Start Empty Workout action.

### Fixed

- Compare rep records against every qualifying earlier-session load, with regression coverage for mixed-load histories.
- Re-read stored sets before applying edits and completion so queued quick-adjust values persist consistently.
- Keep focused-set highlighting scoped to its exercise card and clip rounded history and completed-exercise cards consistently.
- Remove WorkManager's unused network connectivity permission and clean up unused imports and declarations.

## [1.4.1] - 2026-12-02

### Changed

- Move exercise grouping, workout totals, and session history summaries off the Compose UI thread. Set edits now refresh overload suggestions only when their inputs change.
- Avoid rebuilding the dynamic color palette when returning to the app with the same wallpaper colors.
- Bundle an Android baseline profile so the runtime can precompile startup, workout logging, and progress screen code.

## [1.4.0] - 2026-12-02

### Added

- Track daily water intake from Progress → Body Log. Use preset cups or enter a custom drink in milliliters or US fluid ounces.
- Set a daily goal with the expanded hydration calculator and schedule optional reminders during your preferred hours.
- Include water entries in JSON backups. Room migration 3 → 4 adds the local water log when upgrading an existing installation.

## [1.3.1] - 2026-12-01

### Changed

- Target Android 17 (API 37) and retain support for Android 9 (API 28). Update Gradle and the Kotlin and AndroidX dependencies.

### Fixed

- Supply monochrome launcher icons for themed home screens.
- Declare the widget’s 3×2 grid size in Android 12+ resources and preserve its minimum dimensions on older launchers.
- Use Kotlin preference editors and preserve synchronous writes for PIN retry state.

## [1.3.0] - 2026-12-01

### Added

- In-session exercise management: swap an exercise at its current position, move exercises up/down, add or edit persistent cue notes from the workout or library, and optionally sync live exercise/set structure back to the source routine template when finishing.
- `ExerciseTrackingType` support for `WEIGHT_REPS`, `TIMED` (isometric holds with a one-tap hold timer), and `CARDIO` (distance in `km`/`mi` plus duration), including tracking-type-aware set rows, history hints, and widget/AI/backup handling.
- Room schema v3 with `MIGRATION_2_3`: exercise `cueNotes`/`trackingType`; set `durationSeconds`, `distanceMeters`, `isRepPr`, and `isVolumePr`; exported schema 3 and a `v2 → v3` migration test.
- Multi-type PR tracking and recalculation for 1RM/peak, rep, volume, timed-hold, and cardio-distance records, with a PR breakdown in Progress.
- Training analytics: 12-week consistency calendar heatmap, weekly workout goal/streak from the profile frequency, muscle recovery readiness badges/bars, and mesocycle block week, deload guidance, active-deload toggle, and block reset.
- Interactive Glance widget action (`CompleteNextSetAction`) that completes the next pending set, starts its rest timer, and refreshes widget/tile state; the widget now collects live Room changes.
- `TrainingAnalyticsTest`, distance conversion tests, deload advisor tests, timed/multi-PR tests, and expanded backup/migration coverage.

### Changed

- Progressive Overload Advisor skips timed/cardio movements and suggests roughly 75% load and 70% reps while deload mode is active.
- AI routine import remains `schemaVersion: 1` and additionally accepts an optional exercise `trackingType`; matched exercises retain their saved tracking type and new movements are inferred when omitted.
- JSON backups remain schema version 1 and now round-trip cue notes, tracking types, timed/cardio fields, and all PR flags with backward-compatible defaults.

### Security

- Widget and tile commands target a non-exported `WorkoutShortcut` activity alias; the public launcher ignores shortcut extras, and the widget receiver is no longer exported.
- `FLAG_SECURE` is applied whenever App Lock is enabled or the app is locked, and the backup-PIN setup dialog uses `SecureFlagPolicy.SecureOn`.
- Shortcut commands are only consumed through the protected alias, stay pending while locked, and check onboarding before starting a routine after unlock.

### Fixed

- Reduced Compose work by keeping stable list keys/content types, holding lightweight exercise IDs instead of stale entities, collecting settings/stats only in the open inspection sheet, and preserving unlocked composition state behind App Lock with `rememberSaveableStateHolder`.
- Widget state now observes Room flows instead of rendering a captured one-shot snapshot; enabling App Lock cancels those subscriptions and switches to generic locked content.
- Resolved targeted Android/Compose lint findings: moved `modifier` ahead of other optional parameters in shared composables, used `mutableDoubleStateOf` for the plate calculator’s bar weight, and moved the widget placeholder label to `@string/widget_placeholder_subtitle`.

## [1.2.0] - 2026-12-01

### Added
- Full JSON backup import/restore (`OpenDocument`) with schema validation, counts preview, and transactional **Merge** / **Replace All** options.
- Background `RestTimerService` foreground service and `AlarmManager` completion trigger with `-15s`, `+15s`, and `Skip` lock-screen notification actions.
- RPE-adjusted 1RM calculation, high-rep Epley distortion cap (15 reps), bodyweight-aware 1RM/PR tracking, and automatic historical PR recalculation on set/session edits or deletions.
- Keystore-backed `AES-256-GCM` encrypted storage for App Lock PIN secrets (`LockSecretsStore`) and `FLAG_SECURE` window protection while locked.
- Rolling 7-day hard-set breakdown per `MuscleGroup` in Progress analytics, **Resume Active Workout** recovery banner, 1-tap **Warm-Ups** shortcut, `FAILURE` set type, and 4-week history toggle in AI Routine Builder.
- Expanded unit test coverage (`DataExportCodecTest`, `PrRecalculatorTest`), Room `MigrationTestHelper` suite (`AscendMigrationTest`), MIT `LICENSE`, and GitHub Actions CI workflow (`.github/workflows/android.yml`).

### Fixed
- Snapped kg/lbs round-trip display formatting to standard increments (`0.25 kg` / `0.5 lb`) to avoid floating-point drift.
- Enabled Material You dynamic color by default on Android 12+ and refreshed dynamic palettes on configuration/wallpaper color changes.
- Expanded lenient AI routine enum aliases and singular/plural exercise matching.
- Replaced hardcoded maintainer workspace paths in `README.md`.
- Active workout title now uses the full card width and wraps to two lines instead of clipping long session names beside the timer controls.
- Set completion control now exposes its checkbox role, checked state, mark-complete/incomplete action labels, and a per-set description to accessibility services.
- Progress analytics and workout history set counts now use plural-aware strings, so single sets read as `1 set` instead of `1 sets`.

## [1.1.0] - 2026-12-01

### Added

- Progressive overload suggestions, a plate calculator and warm-up set generation in the workout logger.
- Superset groups, drop sets, and EMOM and circuit timers.
- On-device Health Connect sync for workout sessions and body weight.
- A home screen widget and Quick Settings tile for opening workouts.
- Room schema v2 and a migration that preserves existing warm-up sets.

### Changed

- Workout history caches set ordering. The logger synchronizes weight and rep fields without launching a coroutine per field.
- Refreshed all six README screenshots using the starter routines on Android 17.

## [1.0.1] - 2026-11-30

### Fixed
- Enforce PIN retry limits across app restarts and activity recreation.
- Apply the background lock when sharing a workout backup.
- Exclude workout data, profile preferences, and PIN verification data from Android backup and device transfer.

## [1.0.0] - 2026-11-30

Initial release (`versionCode = 1`). First public snapshot of the offline-first workout tracker.

### Added

**Physique & onboarding**
- Skippable first-launch onboarding capturing current weight (`kg` / `lbs`), height (`cm` / `ft-in`), age, biological sex, primary goal, training experience, weekly frequency (2-6 days), available equipment, and injuries/focus notes.
- Editable profile from Settings or Progress at any time.
- Automatic Body Log baseline seeding; starting vs. current weight, BMI, and Mifflin-St Jeor BMR calculations.

**Live workout logger & rest timer**
- Start an empty session or launch directly from any routine template.
- Log working and warm-up sets with weight, reps, optional RPE, and previous-session hints (e.g. `Last: 80 kg x 8`).
- Automatic Personal Record (PR) detection using the Epley 1RM formula.
- Elapsed-realtime rest countdown (`SystemClock.elapsedRealtime()`) with -15s / +15s adjustment, pause/resume, skip, vibration, tone alert, and high-priority Android notifications.

**Routine templates & AI Routine Builder**
- 31 pre-seeded movements and a 3-day Push / Pull / Legs split.
- Full create, edit, reorder, duplicate, and delete support for routine templates.
- Copy-prompt / paste-JSON workflow with external LLMs: prompts embed the physique profile, equipment, constraints, local exercise catalog, and strict JSON schema.
- Forgiving `schemaVersion: 1` importer accepting wrapped objects, JSON arrays, single routines, and markdown code fences; case-insensitive exercise matching, custom exercise creation, pre-save editing, and atomic Room import.

**Exercise library, analytics & body log**
- Searchable exercise catalog filterable by muscle group and equipment; custom exercises with form cues and per-exercise estimated 1RM progression charts.
- Lifetime workout KPIs, weekly volume trend chart, inspectable session history, and bodyweight / body-fat / circumference log.

**Settings, privacy & UX**
- Full JSON backup export through the Android share sheet.
- System / Light / Dark themes with manual override and optional Android 12+ Material You Dynamic Color; dark-first Material 3 palette with tabular figures for timers, weights, reps, and analytics.
- App Lock with AndroidX Biometric fingerprint unlock and PBKDF2-salted backup PIN.

**Engineering**
- Offline-first single-activity architecture with manual DI (`AppContainer`) and no network permissions or backend dependencies.
- Room database with six entities, exported schemas, transactional multi-table writes, and canonical metric storage (`kg`, `cm`) converted at the UI/ViewModel boundary.
- Build tooling: Gradle 9.9.0, AGP 9.5.3, Kotlin 2.2.10, KSP 2.3.14, `build-apk.sh` helper, and unit tests for workout math, AI codec, routine sorting, and PIN hashing.

### Changed
- Nothing (initial release).

### Fixed
- Nothing (initial release).

[Unreleased]: https://github.com/rushabhp-droid/Ascend/compare/v1.5.5...HEAD
[1.5.5]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.5
[1.5.4]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.4
[1.5.3]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.3
[1.5.2]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.2
[1.5.1]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.1
[1.5.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.5.0
[1.4.1]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.4.1
[1.4.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.4.0
[1.3.1]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.3.1
[1.3.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.3.0
[1.2.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.2.0
[1.1.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.1.0
[1.0.1]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.0.1
[1.0.0]: https://github.com/rushabhp-droid/Ascend/releases/tag/v1.0.0
