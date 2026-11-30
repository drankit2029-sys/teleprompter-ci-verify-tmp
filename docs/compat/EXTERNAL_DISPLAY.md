# External-display prompter (roadmap v2.1 #1, P0)

Self-contained implementation of a user-facing **Present on external display**
capability using Android's `Presentation` API. No existing app files were
modified except an **additive** Activity declaration in `AndroidManifest.xml`;
MainActivity, StageScreen, PrompterStage, settings and build files are untouched.

## Files

- `app/src/main/java/com/accessoryTools/teleprompter/presentation/ExternalDisplayDiscovery.kt`
  — pure, JVM-testable display model (`DisplayCandidate` / `DisplaySnapshot`,
  availability rules, deterministic selection). No Android types.
- `app/src/main/java/com/accessoryTools/teleprompter/presentation/ExternalDisplayAdapter.kt`
  — thin `DisplayManager` adapter that turns platform displays into candidates.
- `app/src/main/java/com/accessoryTools/teleprompter/presentation/PrompterPresentation.kt`
  — `Presentation` subclass rendering the existing
  `PrompterStage(modifier, maxTextWidthDp, readableAtDistance)` composable.
- `app/src/main/java/com/accessoryTools/teleprompter/presentation/ExternalDisplayActivity.kt`
  — phone-side controller (discovery, lifecycle, play/pause/restart, reconnect).
- `app/src/test/java/com/accessoryTools/teleprompter/presentation/ExternalDisplayDiscoveryTest.kt`
  — JVM unit tests for the pure logic.

## How it works

1. `ExternalDisplayActivity` asks `DisplayManager` for all connected displays
   and for `DISPLAY_CATEGORY_PRESENTATION` displays, de-duplicates by display id,
   and converts them to pure candidates. HDMI, DisplayPort and connected
   Wi-Fi Display (Miracast/Cast) displays appear here; the category query is
   what makes externally connected displays discoverable without a special
   permission. The display-type label is a best-effort name heuristic only —
   Android does not expose a public `Display.type` — and never affects whether
   a display is presentable.
2. `ExternalDisplayDiscovery.select(candidates, displayId)` returns a snapshot
   only when the display is valid, powered on and not the default (phone)
   display. An explicit id wins; otherwise the first available external
   display is used.
3. `PrompterPresentation` shows `PrompterStage` on that display. The stage reads
   the existing `PrompterSession` singleton, so it renders the exact same
   script, cues, styling and scroll offset as the phone stage.
4. The phone stays the controller: the Activity UI exposes **Play/Pause**,
   **Restart**, **Find display** and **Stop presenting**. These call
   `PrompterSession.togglePlay()`, `restart()` etc.; the Presentation
   recomposes from the same snapshot state. A polite live region announces
   status for TalkBack, and every control has a content description.
5. A `DisplayManager.DisplayListener` (plus `Presentation.onDisplayRemoved` /
   `onDisplayChanged`) dismisses the window on unplug, Wi-Fi Display dropout or
   display invalidation. The Activity shows a disconnected message and offers
   **Find display** to retry. `onStop` dismisses and unregisters everything;
   the window is recreated on resume.

No network access, no ads and no new permissions are involved.

## MainActivity / UI entry point needed (parent agent)

MainActivity was deliberately **not** edited. Add one UI affordance (for
example a new `onPresentExternal` callback on `StageScreen`, or a library card
action) and put this single line in its callback in `MainActivity.TeleprompterRoot`,
where `context` is `LocalContext.current` and `activity` is the `MainActivity`
already in scope:

```kotlin
activity.startActivity(Intent(context, com.accessoryTools.teleprompter.presentation.ExternalDisplayActivity::class.java).putExtra(com.accessoryTools.teleprompter.presentation.ExternalDisplayActivity.EXTRA_SCRIPT_ID, PrompterSession.scriptId))
```

`Intent` and `PrompterSession` are already imported in MainActivity. The
optional `EXTRA_SCRIPT_ID` lets the Activity reload the script from
`ScriptRepository` if the process died; omit it if the session is guaranteed to
be loaded. The convenience helper
`ExternalDisplayActivity.launch(context, PrompterSession.scriptId)` does the
same thing and additionally accepts an explicit `displayId`.

Nothing else is required for the capability to build and run. The Activity is
not exported, so it can only be launched from inside the app (or `adb` in
development).

## Permissions and limitations

- **No runtime permission** is required to enumerate displays or create a
  `Presentation`. Wi-Fi Display must be connected by the user through the
  system Cast/Smart View settings first; this app does not create Miracast
  sessions or scan Wi-Fi peers.
- HDMI / DisplayPort / external displays must be physically connected (or
  simulated) before opening the controller. If none is available the phone UI
  explains what to do and offers **Find display**.
- `FLAG_SECURE` displays are still presentable, but their content cannot be
  captured/screenshotted by the system; the snapshot reports `isSecure`.
- Control is in-process via `PrompterSession`. Running the phone and the
  Presentation in a different process is not supported (and not used here);
  there is no remote-control transport.
- The Presentation window is dismissed when the phone Activity is stopped; it
  is recreated on resume. This is intentional to avoid leaking a window on a
  display the user may have detached while the app was in the background.
- If the script was loaded only on the phone and the process is killed, pass
  `EXTRA_SCRIPT_ID` so the Activity can restore it; otherwise it presents
  whatever `PrompterSession` currently holds.
- `PrompterStage` reports its layout metrics to the shared `PrompterSession`.
  Keep the phone on this controller Activity while presenting; an in-app phone
  stage (or PiP stage) composed at the same time would compete for those
  metrics.
- Local-only: no data leaves the device.

## Testing on an emulator / device

Unit tests (pure logic, no Android framework classes):

```sh
./gradlew :app:assembleBaseDebug :app:testDebugUnitTest --offline --no-daemon
```

Simulate a secondary display on an emulator, then open the controller from the
app UI:

```sh
adb shell settings put global overlay_display_devices 1280x720/240
adb shell dumpsys display | grep -i 'DisplayDeviceInfo'   # note the new display id
adb shell settings put global overlay_display_devices null # remove it again
```

Launch directly for a smoke test (the Activity is not exported, so use `adb shell
am start` from a shell with the app installed; add `--user 0` if needed):

```sh
adb shell am start -n com.accessoryTools.teleprompter/.presentation.ExternalDisplayActivity \
  --ei com.accessoryTools.teleprompter.extra.DISPLAY_ID <id> \
  --es com.accessoryTools.teleprompter.extra.SCRIPT_ID <script-id>
```

Omit both extras to auto-select the first available external display. With a
real HDMI/DisplayPort monitor or a connected Wi-Fi Display, verify:

1. The chosen monitor shows the current script with the phone's styling.
2. Play/Pause and Restart on the phone are reflected immediately on the monitor.
3. Unplugging the display or ending the Cast session shows the disconnected
   message without crashing; reconnecting plus **Find display** restores it.
4. Rotating the phone / backgrounding and resuming the controller does not
   leave a stale window on the monitor.
