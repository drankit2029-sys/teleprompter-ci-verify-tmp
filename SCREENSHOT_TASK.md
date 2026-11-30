# Teleprompter — Feature Documentation + Complete Screenshot Matrix

You are working autonomously on a Linux VM. Your job is to document every
user-facing feature of the Teleprompter Android app and then capture a complete,
verified screenshot matrix demonstrating every feature at **four device classes
× two orientations = 8 configurations**. Work through the whole task, checkpoint
your progress to disk, and do not stop early. This is a long task; use scripts,
not manual one-off commands.

## Environment (already prepared — do not redo)

- Repo: `/home/ubuntu/Teleprompter` (source + docs; no git history)
- Ad-free screenshot APK (already built):
  `/home/ubuntu/Teleprompter/app/build/outputs/apk/agentOne/debug/app-agentOne-debug.apk`
- Package: `com.accessoryTools.teleprompter.agent1`
- Activity: `com.accessoryTools.teleprompter.MainActivity`
- adb: `/home/ubuntu/android-sdk/platform-tools/adb`
- Emulator: `emulator-5554`, API 36, headless, already booted in tmux session
  `tp-emu`. Do **not** kill it. If it dies, restart it with:
  `export ANDROID_HOME=/home/ubuntu/android-sdk ANDROID_SDK_ROOT=/home/ubuntu/android-sdk; /home/ubuntu/android-sdk/emulator/emulator -avd api36 -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot -camera-back none -camera-front none -memory 4096 -cores 4`
- JDK 17: `/usr/lib/jvm/java-17-openjdk-amd64`
- Android SDK: `/home/ubuntu/android-sdk`
- Python 3 with PIL + pytesseract; `tesseract` CLI installed.
- Output directory: `/home/ubuntu/teleprompter-screenshots/`
- The app is installed and launched; POST_NOTIFICATIONS and
  SYSTEM_ALERT_WINDOW are already granted.
- Docs to read first: `agents.md`, `plan.md`, `task.md`, `LAUNCH.md`,
  `README.md`, `docs/bug-report.md`; source under
  `app/src/main/java/com/accessoryTools/teleprompter/`.

## Deliverables (all under `/home/ubuntu/teleprompter-screenshots/`)

1. `FEATURES.md` — comprehensive feature documentation. For every feature:
   exact UI label/name, screen/tab, what it does, how it is demonstrated, and
   the screenshot filename(s) that prove it. Group by Library, Editor,
   Settings, Stage (Playback/Text/Look/Window), Modes (PiP/overlay), System.
2. `MANIFEST.md` — table of every captured PNG: filename, profile, orientation,
   feature, state shown, notes/known limitations. Also a coverage matrix
   (feature × 8 configs) with ✓/— and reasons for any gap.
3. `capture_driver.py` — the reusable Python driver that reproduces the whole
   matrix. It must be data-driven and documented enough to rerun.
4. `progress.md` — live progress log: current config, completed features,
   failures, next steps. Update it after every config and after any blocker.
5. `README.md` — how to reproduce: emulator command, build command, driver
   command, config table, permission setup.
6. `BUGS.md` — functional test results and bug reports. As you exercise each
   feature for its screenshot, also **test it functionally**: record PASS/FAIL,
   exact steps, expected vs actual behavior, severity (blocker/major/minor),
   device config, and the screenshot/log evidence. Include a summary table of
   every feature tested. If a feature fails, capture the failure state too and
   keep going; do not stop the matrix.
7. PNGs named exactly `<profile>-<orientation>-<feature>.png`, e.g.
   `compact-portrait-library.png`, `10in-landscape-stage-look.png`.
   Profiles: `compact`, `normal`, `7in`, `10in`.
   Orientations: `portrait`, `landscape`.

## Configuration matrix (exact)

| profile | portrait px | landscape px | density dpi |
|---|---|---|---|
| compact | 720×1280 | 1280×720 | 320 |
| normal | 1080×2340 | 2340×1080 | 420 |
| 7in | 1200×1920 | 1920×1200 | 213 |
| 10in | 1600×2560 | 2560×1600 | 240 |

Apply a config with:

```bash
ADB=/home/ubuntu/android-sdk/platform-tools/adb
$ADB shell wm size 720x1280
$ADB shell wm density 320
$ADB shell settings put system accelerometer_rotation 0
$ADB shell settings put system user_rotation 0   # 0=portrait, 1=landscape
$ADB shell am force-stop com.accessoryTools.teleprompter.agent1
$ADB shell am start -W -n com.accessoryTools.teleprompter.agent1/com.accessoryTools.teleprompter.MainActivity
```

`wm size` is expressed in the natural (portrait) orientation; `user_rotation`
produces the landscape screenshot. Verify every screenshot with PIL: portrait
must be exactly `W×H`, landscape exactly `H×W`. Reject blank/black images
(`Image.getbbox()` and pixel variance checks).

## Feature set to capture (minimum core set; expand after reading source)

Capture each of these in **all 8 configs** unless physically impossible. If a
state is genuinely config-independent or unreachable, document why in
`MANIFEST.md` and capture the closest meaningful state.

### Library
1. `library` — default library: header, script count, search field, Favorites,
   sort control, Import/Paste/New script, script card with stats and actions.
2. `library-search` — a query typed, filtered results visible.
3. `library-favorites` — Favorites filter active with a favorited script.
4. `library-sort` — sort menu open showing the sort options.
5. `library-card-menu` — three-dot card menu open (Present/Edit/Duplicate/
   Share/Delete).
6. `library-delete-undo` — delete flow with Undo snackbar/confirmation.
7. `library-empty` — empty search / no-results state.
8. `library-import` — import flow (format sheet or SAF file picker).
9. `library-paste` — paste-text dialog.
10. `library-new` — new blank script editor (or new-script dialog).
11. `library-tablet-dashboard` — two-pane tablet dashboard (capture for 7in and
    10in; for phones document that the compact layout is the equivalent).

### Editor
12. `editor` — editor with title/content, stats, Present bar.
13. `editor-menu` — overflow menu open (Share, Export Markdown, Export TXT,
    Find & replace, etc.).
14. `editor-find-replace` — find/replace panel with a query and Replace all.
15. `editor-undo-redo` — undo/redo buttons active after an edit.
16. `editor-stats` — word/character/read-time stats visible.
17. `editor-export` — export format sheet/dialog.
18. `editor-share` — system share sheet for the script.
19. `editor-autosave` — saved/autosave indicator (may be part of `editor`).

### Settings
20. `settings` — reading defaults (WPM, text size, etc.).
21. `settings-adaptive` — adaptive contrast toggle and explanation.
22. `settings-overlay` — overlay status, permission, start/stop.
23. `settings-backup` — backup/restore section and actions.
24. `settings-about` — version, privacy policy, ad privacy options.
25. `settings-privacy` — privacy policy dialog or ad privacy options dialog.

### Stage
26. `stage-playback` — Playback tab: speed presets/slider, play/pause, ±5s,
    restart, progress scrubber, countdown, loop.
27. `stage-playing` — script scrolling with progress/position readout.
28. `stage-text` — Text tab: text size, line spacing, side margins.
29. `stage-text-fonts` — font family, weight, alignment.
30. `stage-look` — Look tab: text colors, background presets.
31. `stage-look-2` — Look tab scrolled: focus line, edge fade, mirrors,
    keep-awake.
32. `stage-window` — Window tab: PiP, transparent overlay, area presets.
33. `stage-window-area` — overlay area editor with magenta corner handles.
34. `stage-countdown` — 3-second countdown overlay.
35. `stage-locked` — lock badge, chrome hidden.
36. `stage-mirror` — horizontally mirrored text.
37. `stage-end` — end-of-script Replay/Exit overlay.
38. `stage-focus` — focus line/edge fade visual (may reuse `stage-playing`).
39. `stage-panel-resize` — panel resized via the top grip (optional).
40. `stage-rtl` — RTL Arabic rendering (optional, if easy to seed).

### Modes / system
41. `pip` — PiP window over the launcher.
42. `pip-actions` — PiP actions visible (tap the PiP window).
43. `pip-aspect` — PiP resized to another aspect (optional).
44. `overlay-expanded` — floating control bar expanded over the launcher.
45. `overlay-collapsed` — collapsed yellow "TP" square.
46. `overlay-resizing` — area-adjust mode with magenta handles.
47. `overlay-adaptive` — adaptive contrast over bright/dark content.
48. `overlay-disclosure` — prominent in-app disclosure before overlay.
49. `projection-disclosure` — MediaProjection disclosure/consent dialog.
50. `notification` — foreground-service notification with Play/pause/Stop.
51. `overlay-stop` — notification Stop capture action or in-app Stop overlay.

### Ads (optional, base build only)
52. `library-ads` — banner ad in Library (base flavor, test ad).
53. `settings-ads` — banner ad in Settings (base flavor, test ad).
The primary matrix uses the ad-free `agentOne` flavor so screenshots are clean.
Document this in `FEATURES.md`/`MANIFEST.md`. Capture the ad states only if time
permits; they are not required for the core matrix.

## Technical guidance

- **Navigation**: prefer `uiautomator dump --compressed` + parse nodes by
  `text`/`content-desc`/`bounds`, then `input tap` the center. Compose exposes
  text and content descriptions. If a dump fails, retry; if it is unusable,
  fall back to OCR (`pytesseract`) or pixel-color detection (the app uses
  teal `#00C2C8`, magenta `#FF00FF`, yellow `#FFD700`, black borders).
- **Text input**: tap the field, then `adb shell input text 'query'` (escape
  spaces as `%s`). For long scripts, use the app's ACTION_SEND text intake:
  `adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "..."`.
- **Seed data**: the app seeds one 235-word "Demo script". Duplicate it 2–3
  times via the card menu to populate the library, favorite one, and edit one
  for search/favorites/sort states. Keep the demo script intact for stage
  captures.
- **Permissions/setup** (already granted, but re-apply if needed):
  `pm grant com.accessoryTools.teleprompter.agent1 android.permission.POST_NOTIFICATIONS`;
  `appops set com.accessoryTools.teleprompter.agent1 SYSTEM_ALERT_WINDOW allow`.
- **Stability**: disable animations
  (`settings put global window_animation_scale 0`, `transition_animation_scale 0`,
  `animator_duration_scale 0`), keep the screen awake
  (`settings put system screen_off_timeout 2147483647`, `svc power stayon true`),
  and dismiss immersive-mode "GOT IT" hints.
- **Stage tabs**: open the demo script with Present. The panel is at the bottom
  in portrait and on the side in landscape. Tap the `Playback`, `Text`, `Look`,
  `Window` tab labels. Scroll inside the panel to reach lower controls.
- **Countdown**: set countdown to 3s on Playback, tap Play, capture immediately
  (within 3s). If the capture misses it, retry.
- **End state**: drag the progress slider to ~99% (or tap near the end), then
  Play; wait for the Replay/Exit overlay.
- **Lock**: tap the lock control (or send `input keyevent 40` = L). Capture.
  Unlock with a long-press on the badge (`input swipe x y x y 1000`) or `L`.
- **Mirror**: Look tab → horizontal mirror button. Capture visibly reversed
  text.
- **PiP**: Window tab → Picture-in-picture. Press Home, capture the PiP window
  over the launcher. Tap the PiP window for actions. Exit with the system close
  action or force-stop/relaunch.
- **Overlay**: Window tab → Start overlay → in-app disclosure → Continue.
  Overlay permission is already granted. Press Home to show the overlay over
  the launcher. Wait ~6s for the bar to collapse into the TP square; capture
  `overlay-collapsed`. Tap the TP square to expand; capture
  `overlay-expanded`. Tap `Area` to enter resize mode; capture
  `overlay-resizing`. Stop via the in-app Stop or notification action.
- **Adaptive contrast**: enable adaptive contrast, start the overlay, and
  complete the MediaProjection consent dialog (AOSP: choose "Share entire
  screen" / "Start now"). Put a bright app/page behind the overlay (Chrome or a
  white image in the gallery) and capture `overlay-adaptive`. If the consent
  flow cannot be automated, capture the consent dialog as
  `projection-disclosure` and document the limitation.
- **Disclosure dialogs**: to capture `overlay-disclosure`, revoke overlay
  permission (`appops set ... SYSTEM_ALERT_WINDOW deny`) and start the overlay;
  capture the in-app disclosure, then grant and continue.
- **Notification**: `adb shell cmd statusbar expand-notifications`, capture,
  then `cmd statusbar collapse`.
- **Ads**: only for the optional base-build shots. Build with
  `JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64 ./gradlew :app:assembleBaseDebug`
  and install `app/build/outputs/apk/base/debug/app-base-debug.apk` as
  `com.accessoryTools.teleprompter`. Test ads require network; if they do not
  load, document it and skip.

## Quality bar

- Every PNG must be the exact expected size for its config.
- No blank/black frames; no system permission dialogs covering a feature
  unless the dialog itself is the feature.
- No test-ad banners in the primary matrix (agentOne is ad-free).
- The feature must be clearly visible: the relevant panel/tab/dialog open, the
  relevant control highlighted/active, and enough surrounding UI to identify
  the screen.
- Prefer a consistent status bar/time; not critical, but avoid notification
  clutter. Collapse the shade and dismiss system dialogs before each capture.
- For each config, capture in a sensible order (library → editor → settings →
  stage → modes) to minimize navigation churn.
- After each config, run a verification script over that config's PNGs
  (dimensions, non-blank, count) and append results to `progress.md`.

## Workflow

1. Read the docs and source. Write `FEATURES.md` (you may refine it as you go).
2. Write `capture_driver.py` with helpers: `set_config`, `launch`, `dump`,
   `find`, `tap`, `wait`, `swipe`, `screencap`, `verify`, plus one function per
   feature state. Make it resumable (skip existing verified PNGs).
3. Pilot on `compact-portrait`: capture the full core set, inspect the images
   (PIL/OCR), fix navigation issues, then run the remaining 7 configs.
4. Capture the extended/optional states where feasible.
5. Run the final verification, write `MANIFEST.md` and `README.md`, and leave a
   concise summary in `progress.md`.
6. Keep the emulator and tmux session alive for follow-up work.

## Subagents

You may use subagents freely to parallelize work: source analysis, feature
inventory, per-config capture, screenshot verification, and bug triage. Give
each subagent a narrow, non-overlapping task and have it write results to a
file under `/home/ubuntu/teleprompter-screenshots/` (for example
`subagent-<name>.md`) so nothing is lost. Do not let two subagents drive the
same emulator at the same time; serialize all adb input/capture through the
main session or a single capture subagent.

## Rules

- Do **not** modify app source or rebuild unless a screenshot genuinely cannot
  be captured otherwise. The APK is already built and installed.
- Do **not** kill processes you did not start. Claim the emulator in
  `/home/ubuntu/talk.txt` with `[AGENT] CLAIM emulator api36 until <UTC time>`
  and release it when done.
- Use `nice -n 10` for heavy work. The VM is shared.
- Work in tmux; a dropped SSH tunnel must not kill the task.
- Checkpoint after every config. If interrupted, resume from `progress.md`
  and skip already-verified PNGs.
- Do not stop after one config. The deliverable is the full 8-config matrix.
- If a feature is impossible on the emulator (e.g., a physical-camera-only
  behavior), document it clearly and capture the closest state; do not silently
  omit it.

Start now. First read the docs and source, then write `FEATURES.md`, then build
the driver and begin the pilot config.
