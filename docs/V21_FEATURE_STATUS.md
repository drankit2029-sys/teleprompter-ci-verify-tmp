# v2.1 feature status — pro display & control

Implemented on `next-major-release` as the second major-release tranche of the
roadmap in `docs/V2_ROADMAP.md`. All runtime work stays local-only; builds and
tests run on the VM (`/home/ubuntu/Teleprompter-v2`), never on the laptop.

## #1 External display / HDMI prompter (P0)

- `presentation/ExternalDisplayDiscovery.kt` exposes a pure, JVM-testable view of
  available displays and selects an external display safely.
- `presentation/PrompterPresentation.kt` renders `PrompterStage` on the chosen
  secondary display using Android's `Presentation` API; the phone remains the
  controller (play/pause/restart/speed).
- `presentation/ExternalDisplayActivity.kt` is the entry point declared in the
  manifest. See `docs/compat/EXTERNAL_DISPLAY.md` for the exact wiring,
  permissions and limitations.

## #10 Display presets + per-script overrides

- Four named presets: **Studio** (warm white on black), **Outdoor** (bold
  high-contrast with outline), **Beam splitter** (mirrored, wide tracking) and
  **Presentation** (ink on paper).
- Stage → **Look → Display preset** applies a preset as an editable starting
  point; any later colour/font/focus change is a per-script override.
- Settings → **Display & controls → Default display preset** chooses the look
  for newly opened scripts that have no saved stage.
- `.tpscript` format is now **v5** and stores `stage.displayPreset`; v1–v4 files
  still load with the previous look and no preset.

## #11 Movable focus line, outline, scrim, letter spacing

- The focus position was already movable via **Focus line** (the percentage
  scrub). v2.1 adds a visible rule at that position: **Focus line** toggle.
- **Text outline** tightens the readability stroke into a crisp offset outline.
- **Reading scrim** (on by default) draws a soft band behind the focus area,
  light on dark scripts and dark on light scripts.
- **Letter spacing** (`-0.05em … +0.20em`) is a new scrub on the Look tab.
- All four are per-script `StageSettings`, sanitized and persisted in v5 JSON.

## #12 Configurable input bindings

- Settings → **Display & controls** exposes:
  - **Volume keys**: Speed (default) / Seek / Off.
  - **Tap on stage**: Show/hide controls (default) / Play–pause / Scrub by tap
    position.
  - **Foot pedal / remote**: Play–pause (default) / Seek forward / Speed up.
- `MainActivity.dispatchKeyEvent` resolves these through pure functions in
  `data/InputMappings.kt`; Bluetooth media keys and common foot-pedal keycodes
  therefore follow the same binding.
- Keyboard/D-pad shortcuts and the dialog focus guard are unchanged.

## Verification

- Pure JVM coverage: `DisplayPresetTest`, `InputMappingsTest`, plus the existing
  `ScriptFilterTest` / JSON tests updated for the v5 format.
- VM: `./gradlew :app:assembleBaseDebug :app:testDebugUnitTest
  :app:lintBaseDebug --offline --no-daemon`.
- VM device smoke (emulator-5604, API 36 phone): library shows the **Recent**
  pill and switches the sort to **Recently read** with a **Clear** action;
  Settings shows **DISPLAY & CONTROLS** with all four binding groups; Stage →
  Look shows the display presets and the new toggles/scrub; Stage → Window
  shows **External display**; tapping it with no monitor connected renders the
  controller's disconnected message plus **Find display** / **Stop presenting**
  without a crash. Evidence: uiautomator dumps on the VM.
- The corrected headless feature matrix is `scripts/verify_features_v2.py`
  (see `docs/compat/VERIFICATION_HARNESS.md`). Final clean run against the
  fixed build on an API 36 phone emulator: **17 PASS / 0 FAIL / 0 SKIP**
  (`/home/ubuntu/v2-tests/verify-v2/phone-api36-validated-20261129T164552Z/REPORT.md`).
  Earlier runs on emulators with a different app in the foreground were invalid
  and discarded; the harness now derives the package from the APK and asserts
  the expected screen for every check.
- External display passed a live two-display test on emulator-5604 with a
  simulated `overlay_display_devices` monitor: the controller reported
  **"Presenting \"Demo script\" on Overlay #1 (display 2)"**, a window of type
  `PRESENTATION` was on display 2, and removing the display produced the
  disconnected message with **Find display** / **Stop presenting** and no crash.
  This exposed a real bug (missing ViewTree owners on the Presentation's
  `ComposeView`), fixed in `f725ec1`.
- A separate focused feature pass on emulator-5604 covered 21 assertions across
  the recent view, editor bookmark, stage presets/toggles/letter spacing,
  external-display entry, Settings card and volume-key bindings — **21 PASS /
  0 FAIL**. Evidence: `/home/ubuntu/v2-tests/v21-feature-check2/results.json`
  and per-check screenshots. It found one real UX issue, now fixed: leaving the
  Recent view via Clear (or its pill) left "Recently read" active with no
  filter; the sort now returns to "Recently edited".

## Deliberately deferred to v2.2

Voice-follow scrolling, OCR import, built-in camera, cloud sync/remote control,
PiP auto-enter, revision history and onboarding remain v2.2 items.
