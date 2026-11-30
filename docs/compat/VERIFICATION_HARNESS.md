# Headless verification harness (v2 / v2.1 redesigned UI)

`scripts/verify_features_v2.py` is the authoritative cross-API/device UI check
for the v2/v2.1 app. It replaces the abandoned `verify_features.py` and the
`matrix/` drivers. A VM copy is kept at
`/home/ubuntu/v2-tests/verify_features_v2.py`.

## Run

Builds/tests run **on the VM only** (never on the laptop). Against an owned,
booted emulator:

```bash
python3 /home/ubuntu/v2-tests/verify_features_v2.py \
  --serial emulator-5602 --label phone-api36-v21 \
  --adb /home/ubuntu/android-sdk/platform-tools/adb \
  --apk /home/ubuntu/Teleprompter-v2/app/build/outputs/apk/base/debug/app-base-debug.apk
```

- The application id is read from the APK's `output-metadata.json`
  (`com.accessoryTools.teleprompter` for `base`, `.agent1` etc. for agent
  flavors). `--package` overrides it. Without an APK, the installed base
  flavor is preferred over stale `.agentN` installs.
- When `--apk` is supplied, that package is **uninstalled first** and a failed
  install aborts the run. This avoids silently testing a stale app after an
  `INSTALL_FAILED_UPDATE_INCOMPATIBLE` signature mismatch.
- Flags: `--no-clear` (keep data), `--only L04,L07` (subset), `--out DIR`.
- No physical phone and no display are needed; only adb to an emulator.

Evidence per run (default `/home/ubuntu/v2-tests/verify-v2/<label>-<UTC>/`):

- `REPORT.md` — PASS/FAIL/SKIP table and environment (package, version, display).
- `results.json`, `results.jsonl` — machine-readable results.
- `<TEST>-<STATUS>.png` / `.xml` / `.txt` — screenshot, uiautomator dump and
  visible-text snapshot captured at **every** check.

Exit status is 0 only with zero FAIL rows; SKIP is reported, not hidden.

## Navigation model

Every check starts by navigating to its own screen and **asserting** it:
`goto_library` → `goto_editor` / `goto_stage` / `goto_settings`. A check that
lands on the wrong route is a FAIL with `wrong screen, expected …` and the
actual state in the detail, never a silent measurement of the wrong UI.
Settings/library pages are normalized with short (40%-of-container) swipes
inside the real scrollable node, so headings are not skipped. The IME is only
dismissed when `mInputShown=true`, never on mere EditText focus (that BACK
would exit the editor).

## UI contract it assumes (all strings verified in current source)

| Area | Stable locator used | Source |
| --- | --- | --- |
| Library | heading `Teleprompter`; `N scripts on device`; `content-desc="Settings, button"`; `Search scripts`; FAB `content-desc="Create, paste, or import a script"` (text `New`) | `ui/library/LibraryScreen.kt` |
| Filter strip | `Favorites`, **new `Recent`**, `Folder` / `Folder: <name>`, sort pill `Recently edited`; dropdown `All folders`, `New folder…` | `ui/library/LibraryScreen.kt` |
| Sort options | `Recently edited`, `Title`, `Newest first`, **new `Recently read`** | `data/SettingsRepository.kt` |
| Card actions | `content-desc="More actions for <title>"`, `Add to favorites` / `Remove from favorites`; menu `Move to folder`, `Edit tags`, `Duplicate`, `Share`, `Delete` | `ui/library/LibraryScreen.kt` |
| Creation sheet | `Blank script`, `Paste from clipboard`, `Import file` | `ui/library/LibraryScreen.kt` |
| Editor | heading `EDIT SCRIPT`; fields `Title` / `Script`; `content-desc="Add bookmark"`; bookmark summary `N saved · Cues: …` | `ui/editor/EditorScreen.kt` |
| Cue summary | live string is `Cues: 4 · Pause 1s · Note 1 · Heading 1 · Bold 1` for the seeded content (`Cues: <n>` + `Pause <n>s` + `Note <n>` + `Heading <n>` + `Bold <n>`); marker tokens are case-insensitive (`[Note]`/`[Pause]` parse fine) | `ui/editor/EditorScreen.kt`, `data/Cue.kt` |
| Dialogs | `Folder name (blank = no folder)` / `Save`; `Add a tag` / `Add tag` / `Done`; `Privacy summary` → `Privacy` / `Removing the app` | `ui/FolderTagDialogs.kt`, `ui/settings/SettingsScreen.kt` |
| Settings | sections are uppercased: **new `DISPLAY & CONTROLS`**, `READING DEFAULTS`, `TRANSPARENT OVERLAY`, `BACKUP AND RESTORE`, `ABOUT`; buttons `Start overlay` / `Stop overlay` | `ui/settings/SettingsScreen.kt` |
| Overlay consent | Android 13 dialog `Allow Teleprompter to send you notifications?` → `Allow`; app dialog `Screen capture for adaptive contrast` → `Use manual colors` | `MainActivity.kt`, `ui/settings/SettingsScreen.kt` |
| Stage | five tabs `Playback`, `Text`, `Look`, `Window`, `Cues`; viewport `Script stage…` reveals auto-hidden chrome | `ui/StageScreen.kt` |
| Overlay service | `…overlay.PrompterOverlayService`; two exact-package `APPLICATION_OVERLAY` windows; collapsed `TP` control window (165x165 at 480dpi) expands on tap | `overlay/OverlayControlBar.kt`, `overlay/PrompterOverlayService.kt`, `AndroidManifest.xml` |
| Share import | explicit component `<pkg>/com.accessoryTools.teleprompter.MainActivity` with `ACTION_SEND`, `text/plain`, `EXTRA_TEXT` | `AndroidManifest.xml`, `MainActivity.kt` |

### Stale assumptions that were removed

- Hard-coded `com.accessoryTools.teleprompter.agent1` while testing the `base`
  APK; install failures were ignored, so the v2.0 agent1 app was measured.
- Assuming route state from the previous check (L01 ran on Settings, L04/L05
  measured library text while claiming to test the editor).
- Old tab model (four tabs), old folder strings (`Folder: All`, `All`,
  `Move to folder…`), and pre-redesign docs (`UX_FLOW.md` library layout).
- `%20` for spaces in `input text`; fixed 540px swipe coordinates; long flings
  that skipped Settings sections; BACK pressed on a focused-but-hidden IME.
- Counting scripts via app-private files or a collapsed header; overlay PASS
  based on `dumpsys window | grep teleprompter` (matched the activity) or on
  an exact-substring match that also matched another flavor's overlay windows.

Last validated: 2026-11-29, emulator-5602 (1080x1920 @480), base debug APK —
**17 PASS / 0 FAIL / 0 SKIP**; evidence in
`/home/ubuntu/v2-tests/verify-v2/phone-api36-v21-final2-20261129T145701Z/`.
