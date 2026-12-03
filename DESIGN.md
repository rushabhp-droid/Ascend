# Design System: Ascend — Material You Gym Tracker

## 1. Visual Theme & Atmosphere
Ascend is a dark-first, distraction-free Material 3 interface for gym logging. The default appearance on Android 12+ (API 31+) follows **Material You**: the wallpaper-derived dynamic color scheme is enabled by default (`dynamicColorEnabled = true`) and refreshes when wallpaper colors change. System, Light, and Dark overrides remain available in Settings.

When dynamic color is unavailable (older Android versions) or turned off, Ascend falls back to a cool-blue Material 3 Expressive tonal palette: deep slate `#0F131A` canvas, layered `#191F29` / `#232B38` surface containers, luminous sky-blue `#8EC5FF` primary actions, muted `#B7C9DF` secondary roles, and emerald `#7FD49B` for tertiary/readiness cues. A matching light fallback uses a `#F8FAFF` canvas with `#155FA0` primary. Accents are calm, never neon, and elevation comes from subtle tonal steps and hairline borders rather than heavy shadows.

An opt-in **AMOLED Background** dark overlay in Settings (`amoledBackgroundEnabled`, off by default) switches dark-mode surfaces to pure black while preserving the active Material You accent colors. The [README gallery](README.md#screenshots) shows the app with starter data.

## 2. Color Palette & Roles

### Material You (default, Android 12+)
* **Dynamic Primary / Secondary / Tertiary**: Derived from the device's Material You overlay via `dynamicDarkColorScheme` / `dynamicLightColorScheme`. On OEM ROMs whose system preset locks `android.R.color.system_*` to monochrome greyscale (such as Nothing OS's preset theme), Ascend automatically derives a Material 3 tonal palette directly from `WallpaperManager.getWallpaperColors(FLAG_SYSTEM)` so theme colors still track wallpaper changes.
* **Dynamic Surface Containers**: `surfaceContainer` / `surfaceContainerHigh` step the card and sheet layers above the dynamic background.
* **Live Updates**: Wallpaper color changes are observed on start/resume and through `OnColorsChangedListener`, so the palette stays in sync without a restart.

### Material 3 Expressive Fallback Palette
* **Canvas (`#0F131A`)**: App background and lowest surface layer.
* **Surface Container (`#191F29`)**: Cards, bottom navigation, and modal sheet surfaces.
* **High Surface Container (`#232B38`)**: Hero cards, focused inputs, and contrast tiles.
* **Hairline Border (`#394354`)**: 1dp outlines on cards and chips (`outlineVariant`).
* **Primary (`#8EC5FF`)**: Primary CTAs, active indicators, and key workout metrics.
* **Secondary (`#B7C9DF`)**: Secondary labels, hydration quick-log chips, and quiet accents.
* **Tertiary / Readiness (`#7FD49B`)**: Success and `Ready` readiness states.
* **Recovery status** uses the secondary color roles for Recovering and error roles for Needs Rest in Progress.
* **Light Fallback**: `#F8FAFF` background/surface with `#155FA0` primary.

### Optional AMOLED Background (dark mode only)
* **Pure Black (`#000000`)**: Background, surface, and lowest container.
* **Near-Black Containers (`#0A0A0C`)**: `surfaceContainer`, with `#050507` / `#141418` / `#1D1D24` surrounding steps.
* **Hairline Border (`#272732`)**: Replaces the dark `outlineVariant` while keeping Material You primary, secondary, tertiary, and error accents unchanged.

## 3. Typography Rules
Clean sans-serif hierarchy (`Roboto Flex` / `Inter` fallback) with strong weight contrast between screen titles (`24sp` SemiBold), section titles (`20sp`), and compact metadata (`12sp` Medium). All timers, weights, reps, distances, counters, and numeric inputs use tabular figures (`fontFeatureSettings = "tnum"`) to prevent layout jitter. `CompactIntegerField` keeps small numeric values centered and readable in tight grids.

## 4. Component Stylings
* **Buttons:** Pill-shaped `Button` CTAs using the active primary role, tonal `secondaryContainer` chips for quick actions, compact icons, and thumb-friendly padding.
* **Cards/Containers:** Rounded (`16dp`) `AscendCard` surfaces using the theme's container steps and hairline borders; the TODAY hero uses a primary-tinted border.
* **Inputs/Forms:** Filled and outlined rounded containers (`12dp`) on elevated surface containers; numeric fields use `CompactIntegerField` with tabular figures.
* **Chips & Navigation:** Compact pill chips for filters, readiness states, and segmented controls; Material 3 `NavigationBar` for Workout / Routines / Exercises / Progress with themed active indicators.
* **Glossary Help:** `TermInfoButton` renders an accessible `(i)` affordance and a dialog explanation for advanced terms (for example, mesocycle, deload, EMOM, circuit, AMOLED Background, and PR types) without leaving the current flow.

## 5. Layout Principles
Use `16dp` outer screen margins and a `14dp` vertical card rhythm. Prefer stable-keyed lazy lists, two-line compact headers during active logging, and bottom sheets for secondary configuration and inspection. The phone's thumb zone is reserved for the docked set controls and the isolated rest-timer banner. Routine editing uses a dedicated full-screen route instead of a cramped sheet.

## 6. Revamped Screens

### Focused workout home
The idle dashboard opens with a **Today Telemetry Strip**: weekly workouts against the profile goal with a progress bar, today's logged hydration in cup units with a one-tap quick-log chip that opens the tabbed hydration sheet, and the current mesocycle block/deload status. All three cards are 116 dp tall. A single **TODAY** card previews one routine (split tag, exercise count, and first movements) with full-width **Start Workout** and **Start Empty Workout** actions. Templates labeled with today's weekday take priority; undated templates follow the existing rotation. **Today's Readiness & Metrics** shows up to three recently trained muscle groups with readiness bars, deload controls, weekly streak, working sets, and an eight-week volume chart. A compact **AI Routine Builder** row closes the dashboard. The Routines tab holds the full template list.

During a session, a compact two-line header keeps the interval timer, rest timer, and Finish action within reach while maximizing set-row space. Exercise cards are tracking-type aware: `WEIGHT_REPS` shows `KG`/`LBS` × `REPS` with RPE plus plate, warm-up, and drop-set tools; `TIMED` shows optional load plus `SEC` with a hold timer; `CARDIO` shows `KM`/`MI` plus `MIN`. Completed exercises auto-collapse unless expanded. A bottom-docked thumb bar nudges the focused or next pending set by ±weight / ±rep (or ±5s / ±1min for timed sets) and offers complete/undo; the docked `RestTimerBanner` shows the elapsed-realtime countdown separately so both stay reachable without covering the set rows.

Exercise overflow menus group Swap Exercise, Move Up/Down, Add/Edit Cue Note, Plate Calculator & Warm-up (weight-and-reps only), and Remove Exercise; saved cue notes render inline above the rows. Composite PR badges join `1RM` (or `PR` for timed/cardio peaks), `REP`, and `VOL` with a middot separator. The finish dialog offers an opt-in template-sync checkbox only when the live structure differs from the source routine.

### Routines and full-screen editor
Routine templates are managed from the Routines tab, with template creation/editing moved to a full-screen `RoutineEditorScreen` (`routine_editor?routineId={routineId}`). Its 2×2 control grid uses `CompactIntegerField` for sets, rep min/max, and rest so multi-digit values never overflow. Superset groups, drop sets, and interval settings remain available with glossary help.

### Progress
Progress uses a 3-segment **Analytics | History | Body Log** switcher. Analytics keeps the 12-week consistency heatmap, weekly-goal progress bar, mesocycle switch, and readiness bars, now with month headers, an intensity legend, and a tap tooltip that reports the selected day's volume. History inspects timed holds and cardio distance/time; deleting a completed session is non-destructive and surfaced through an **UNDO** snackbar. Body Log continues to host weight, body-fat, circumference, and hydration tracking.

### Hydration and help
The water calculator and reminder sheet is tabbed: **Log & Today** for quick/manual logging and today's entries, **Goal & Reminders** for the daily goal, reminder interval, and daytime window. The Workout telemetry hydration card, the water-drop icon, and Progress → Body Log open the same sheet; deleted entries expose undo hooks. Accessible `TermInfoButton` dialogs explain advanced fitness and app terms throughout these screens.

## 7. Widget and shortcut surfaces
The Glance widget uses Ascend’s Light, Dark, or System setting and shares the app’s palette resolver, including Material You, the blue fallback, and AMOLED black in dark mode. Already placed widgets refresh after an appearance change. The card uses `surface` and `onSurface`, the metrics use `surfaceVariant` and `onSurfaceVariant`, and the header action uses paired accent and content colors. The **WEEK / VOL / WATER** strip sits below the workout details. The header action shows **Log ✓** when a set is pending, **Resume** when an active workout has no pending sets, **Start** when no workout is active or completed today, or **Share** after today’s workout is complete. The initial placeholder uses the localized `Tap to train` hint. With App Lock on, the widget and tile show a generic open action.
