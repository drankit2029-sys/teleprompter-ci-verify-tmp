# Teleprompter — Desktop / Chromebook form-factor compatibility verdict

**Verdict: PARTIAL** — The app really runs and is usable in a genuine Android desktop form factor at 1920×1080 (library, editor, stage/playback, settings, keyboard input, ads and the transparent overlay all work), but PiP is unavailable on the desktop platform, the overlay only worked after force-granting `SYSTEM_ALERT_WINDOW` with adb, and the manifest lacks the declarations needed to guarantee Play distribution to touchless Chromebooks. These are conditional/platform issues rather than a core app failure.

- Date of verification: 2026-11-24 (UTC)
- Source: `/home/ubuntu/Teleprompter` (unmodified)
- Build: `./gradlew :app:assembleBaseDebug` → `app/build/outputs/apk/base/debug/app-base-debug.apk` (BUILD SUCCESSFUL, 37 s; log: `/home/ubuntu/tp-compat/build.log`)
- App id / version: `com.accessoryTools.teleprompter`, versionCode 1 / 1.0.0, minSdk 28 / targetSdk 37 / compileSdk 37
- Supporting notes: `/home/ubuntu/tp-compat/research-notes.md` (web research + URLs), `/home/ubuntu/tp-compat/static-audit-notes.md` (static audit)

## 1. Test device — real desktop form factor, not a phone simulation

Created with the **official Android CLI desktop profile** (no app source changes):

```text
android emulator create large_desktop
  -> downloaded system-images/android-34/android-desktop/x86_64
  -> Successfully created device 'desktop_large' with profile 'large_desktop'
android emulator start --headless --cold desktop_large   # initial boot
# relaunched detached after an unrelated tmux cleanup killed the wrapper:
emulator @desktop_large -port 5554 -no-window -no-audio -no-boot-anim \
  -no-snapshot -gpu swiftshader_indirect -cores 4 -memory 2560
```

Verified properties on `emulator-5554`:

| Property | Value |
|---|---|
| `wm size` | Physical size: **1920x1080** (work area) |
| `wm density` | Physical density: **160** |
| Build | Android 14 / API 34, product `sdk_gpc_x86_64` |
| Features | `android.hardware.type.pc` present; touchscreen features also present |
| Framebuffer from `adb exec-out screencap -p` | **1920x1200 RGBA PNG** — the desktop shell reserves the bottom 120 px for its taskbar. This is a real Android desktop shell (`org.chromium.home.pc`), **not** a `wm size` simulation of a phone. |

The app initially opened in a **small centered freeform window** (~420×730 px) with desktop minimize/maximize/close decorations; tapping the window's maximize control produced a true 1920×1080 full-work-area window, and that window state persisted across a reboot. All functional results below are from the **maximized** window.

## 2. Authoritative Google Play desktop screenshot spec (for the store listing)

Sources (full list with 20 URLs in `/home/ubuntu/tp-compat/research-notes.md`):

1. **Capture app screenshots for Google Play** — https://developer.android.com/google/play/requirements/screenshots-android-cli — **Last updated 2026-11-18 UTC**.
2. **Play Console help — preview assets / screenshots** — https://support.google.com/googleplay/android-developer/answer/9866151
3. **Adaptive app quality guidelines (Tier 3 / 2 / 1)** — https://developer.android.com/docs/quality-guidelines/adaptive-app-quality/tier-3 , `/tier-2`, `/tier-1` (archived predecessor: "Large screen app quality", https://developer.android.com/docs/quality-guidelines/archive/adaptive/large-screen-app-quality).
4. **Build for ChromeOS** — https://developer.android.com/develop/devices/chromeos/learn ; target API: https://developer.android.com/google/play/requirements/target-sdk ; resizability/orientation on large screens: https://developer.android.com/guide/practices/device-compatibility-mode .

Exact desktop ("Laptop and desktop — Chromebook and desktop") screenshot requirements from source 1:

| Item | Required / recommended |
|---|---|
| Count | **4–8 screenshots** (Play Console help: minimum 4 for the Chromebook / large-screen section) |
| Aspect ratio | **Exact 16:9 landscape** (or exact 9:16 portrait) |
| Dimensions | 16:9 width **1,920–7,680 px**; 9:16 width 1,080–4,320 px |
| Recommended output | **1920×1080 px (16:9)** or **3840×2160 px (16:9)** |
| Format / size | PNG (24-bit, no alpha) or JPEG, **≤8 MB per file** |
| Capture profile | `large_desktop` → device `desktop_large` (1920×1080) or `medium_desktop` → `desktop_medium` (3840×2160) |
| Explicitly rejected | **1366×768** (`small_desktop`) — Play Console rejects these dimensions for desktop screenshots |

Other Play-relevant rules recorded in the research: since 2026-08-31 new apps/updates must target API 36+ (this app targets 37 ✅); on ≥600 dp displays API 36+ ignores orientation/resizability overrides and API 37 removes the opt-out; **letterboxed apps get decreased discoverability on Google Play for tablets, foldables and ChromeOS**. Tier 3 ("Adaptive ready") is the baseline, Tier 1 is the desktop-differentiated target and the route to the Large Screen Badge; ChromeOS guidance asks for `android.hardware.touchscreen` declared `required="false"`.

**Important for this task's evidence:** `adb exec-out screencap -p` (and even `android screen capture`) on `desktop_large` produced **1920×1200 (8:5)** PNGs because the desktop taskbar is part of the framebuffer. The four evidence files below are *diagnostic evidence only* and are **not valid Play desktop screenshots**. Store assets must be cropped/created at exactly **1920×1080** (e.g. `ffmpeg -i raw.png -vf crop=1920:1080:0:0 -pix_fmt rgb24 out.png`) and show only app UI, with no system taskbar or window chrome.

## 3. Functional evidence

All evidence PNGs are 24-bit RGB (no alpha), captured with `adb -s emulator-5554 exec-out screencap -p` and converted with `ffmpeg -pix_fmt rgb24`. They live in `/home/ubuntu/tp-compat/desktop/`.

| # | Feature | Result | Evidence / observation |
|---|---|---|---|
| 1 | Build & install | **PASS** | `build.log` (BUILD SUCCESSFUL); `adb install -r` → Success; APK 46 MB debug |
| 2 | Launch + maximize on desktop shell | **PASS (with UX caveat)** | App launched via `monkey`, rendered in 1920×1080 work area after maximizing. Default launch is a small freeform window that must be maximized manually. `01-library-maximized.png` |
| 3 | Library screen | **PASS** | Header, search, filters, Import/Paste, "New script" FAB, script card, and a loaded AdMob test banner all render correctly at full width. `01-library-maximized.png` |
| 4 | Script editor | **PASS** | Two-column desktop layout (script + Script Statistics + Find and Replace) at ≥900 dp; keyboard text entry into the title worked ("DESKTOP-TEST" typed, then reverted to "Demo script"). `02-editor-maximized.png` |
| 5 | Stage / playback | **PASS** | Landscape side-panel layout with large centered text, position bar, Play/Pause, ±5 s, Restart, speed presets, countdown, loop, keep-awake. Position advanced 0:00 → 0:01/0:02 and text scrolled. `03-stage-playback.png` |
| 6 | Settings | **PASS** | Reading defaults (speed 140 wpm, text size 46 sp), adaptive contrast toggle, "Display-over-other-apps permission is granted", Start overlay, Backup/Restore, About section, ad banner — all render in one scrollable column. Verified by visual inspection (no separate evidence slot; 4-file evidence limit) |
| 7 | Picture-in-picture | **NOT AVAILABLE ON THIS DEVICE (not an app defect)** | Window tab shows "Picture-in-picture" **disabled/greyed out**; `cmd package has-feature android.hardware.picture_in_picture` → `false`; `pm list features` has no PiP. App's `FEATURE_PICTURE_IN_PICTURE` guard correctly hides/disables the control instead of crashing. Cannot be validated on a physical Chromebook here |
| 8 | Transparent overlay (floating script over other apps) | **PASS (permission force-granted via adb)** | `appops set com.accessoryTools.teleprompter SYSTEM_ALERT_WINDOW allow` (default state was `granted=false`). Disclosure dialogs ("Draw over other apps", "Screen capture for adaptive contrast") appeared; chose **Use manual colors**; overlay drew script text full-screen with a draggable control bar (Play/Restart/±/Area/Studio/Stop) and 2 `APPLICATION_OVERLAY` windows. Stop/shrink-and-re-expand/Stop removed the service and windows. Toast warned "Notifications are off; overlay controls remain in the app". `04-overlay-running.png` |
| 9 | Adaptive contrast / MediaProjection | **NOT TESTED (fallback used)** | Declined screen capture on the second disclosure dialog and used manual colors. Static audit shows explicit denial/failure fallbacks and that capture is restricted to the primary display |
| 10 | Ads (base flavor) | **PASS** | Test AdMob adaptive banner loaded and rendered in library and settings; no crash when ads unavailable is handled in code |
| 11 | Keyboard/mouse input | **PARTIAL** | Physical keyboard text entry and navigation shortcuts work; no mouse-wheel/trackpad scroll handling found in source; `dispatchKeyEvent` consumes stage shortcuts even when dialogs/text fields have focus |

## 4. Static blockers and risks

No unconditional compile/runtime blocker was found. The app is explicitly resizable, has no locked orientation, uses `BoxWithConstraints` adaptive layouts, and has no phone-only hardware requirements. Findings, with file:line evidence in `/home/ubuntu/tp-compat/static-audit-notes.md`:

1. **Distribution risk (medium) — B1.** `AndroidManifest.xml:1–90` has **no `<uses-feature>` and no `<supports-screens>`**; specifically no `<uses-feature android:name="android.hardware.touchscreen" android:required="false"/>`. Google Play can filter the app from touchless Chromebooks even though it is mouse/keyboard usable.
2. **Conditional feature blocker — B2.** `SYSTEM_ALERT_WINDOW` (manifest line 5) is requested via `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` (`MainActivity.kt:619–641`, `1111–1123`). ChromeOS desktop mode may not offer "display over other apps"; without it the headline floating-overlay feature cannot start (`PrompterOverlayService.kt:176–181`).
3. **Conditional feature blocker — B3.** Adaptive contrast requires `MediaProjection` screen capture (`MainActivity.kt:463–464`, `PrompterOverlayService.kt:763–832`); unavailable capture degrades to manual colors, so this is not an app blocker.
4. **PiP absent on the desktop target (platform).** PiP support is declared correctly (`supportsPictureInPicture="true"` + four required `configChanges`), but the desktop emulator reports no PiP feature and the control is disabled. On ChromeOS, PiP availability depends on OS version/device; the overlay is the primary mode.
5. **Keyboard interception (moderate UX) — B4.** `MainActivity.kt:931–1043` consumes stage keys globally with no focused-field/dialog check; numeric/color dialogs are open while `stageActive`, so typing can trigger playback controls.
6. **No pointer-wheel scrolling (moderate UX) — B5.** No `onPointerEvent`/wheel handling; drag, keyboard and +/- buttons are the fallback. Tier 2/3 large-screen criteria expect mouse/trackpad scrolling.
7. **Minor:** activity recreation on ChromeOS display scaling/font changes (`configChanges` omits `density|fontScale|uiMode|keyboard|navigation`); 1000dp/1100dp content caps leave wide empty margins at 1920dp; 1920dp-wide adaptive banner request is uncapped; overlay controls are touch-only; no navigation rail; `LocalConfiguration`-based breakpoints on the library screen may not follow window resizes; stage side-panel width has no lower clamp for very narrow windows.

## 5. Test limitations

- **Real desktop profile, but still an emulator.** `desktop_large` runs the official `android-desktop` system image at native 1920×1080 @160 dpi with `android.hardware.type.pc`; it is not a physical Chromebook/Googlebook. Touchscreen features are present, so a truly touchless Chromebook was not exercised.
- **Permission force-grant.** `SYSTEM_ALERT_WINDOW` was granted with `adb shell appops set ... allow`; a real user grant through ChromeOS "Display over other apps" settings was not tested and may not be offered on all ChromeOS builds.
- **No PiP hardware/OS support** in this image (feature flag false) — PiP behaviour on physical ChromeOS remains unknown.
- **MediaProjection not exercised** — manual colors were selected at the disclosure dialog; adaptive contrast on a desktop display is unverified.
- **Synthetic input only.** `uiautomator dump` failed with "null root node" on this image, so the UI was driven by screenshot-coordinate taps, keyevents and typed text through a single adb driver. Short `input tap` events occasionally failed to register on the overlay's custom touch-only control bar; a 300 ms press worked reliably (input-injection artifact, not reproducible as an app defect).
- **Emulator interference.** The first `android emulator start` process was killed by an unrelated parallel task's tmux cleanup; it was relaunched detached with the same AVD. No app source was modified. The temporary "DESKTOP-TEST" title typed during the keyboard test was reverted ("Demo script").
- **Evidence captures are 1920×1200** (desktop taskbar included) and are diagnostic, not Play-store assets. Both claimed emulator lines are released in `/home/ubuntu/talk.txt`; only emulators started by this task were stopped.

## 6. Concrete fixes needed

**Priority 1 — Play distribution / desktop polish**

1. Add to `AndroidManifest.xml`:
   ```xml
   <uses-feature android:name="android.hardware.touchscreen" android:required="false" />
   <uses-feature android:name="android.hardware.touchscreen.multitouch" android:required="false" />
   <supports-screens android:resizeable="true" android:smallScreens="true"
       android:normalScreens="true" android:largeScreens="true"
       android:xlargeScreens="true" android:anyDensity="true" />
   ```
   and consider `<uses-feature android:name="android.hardware.picture-in-picture" android:required="false"/>`; keep `resizeableActivity="true"` and no `screenOrientation` (already correct).
2. Add `density|fontScale|uiMode|keyboard|navigation` to `configChanges` and verify state retention through ChromeOS display-scaling and keyboard hot-plug (or handle `onConfigurationChanged` explicitly).
3. For store assets, capture/crop to **exactly 1920×1080 16:9, 24-bit RGB PNG (no alpha), 4–8 images, ≤8 MB**, with no taskbar/window decorations and no promotional text over the UI; generate them from the maximized app on `desktop_large`, not from a phone profile.

**Priority 2 — large-screen quality (Tier 2/3)**

4. Add mouse-wheel / trackpad scroll handling (scrub script, scroll settings/library) to meet large-screen input expectations.
5. Make `MainActivity.dispatchKeyEvent` respect focus and dialog state: do not consume Space/Enter/letters/media keys while an `AlertDialog` or `TextField` has focus; use Compose `onKeyEvent` on the stage instead of a global Activity override where possible.
6. Widen or intentionally reflow content at ≥1280 dp (current 1000/1100/1240 dp caps leave large blank margins), cap the adaptive banner at a desktop-friendly width (e.g. 728 dp or anchored adaptive), and add a Navigation rail / persistent controls for desktop-style navigation.
7. Make overlay control bar keyboard-focusable (`isFocusable = true`, focusable actions, key labels) and keep notification actions available; surface a clear explanation if notifications are off.

**Priority 3 — verification**

8. Test on a physical touchless Chromebook/Googlebook: Play installability, overlay permission availability, PiP availability, external keyboard/mouse/trackpad, window minimize/maximize/resize and multi-window.
9. Exercise the MediaProjection adaptive-contrast round-trip on a desktop display (including external monitor / display removal) before claiming that feature in the listing.

## 7. Bottom line for the store listing

The app is **not a phone-only app stretched to a desktop**: it adapts correctly and its core prompter workflow is fully usable at 1920×1080. Do not claim PiP as a desktop feature, do not assume the overlay permission will be available on every Chromebook, and fix the manifest declarations before relying on Play distribution to touchless Chromebooks. With those caveats and the crop-to-1920×1080 screenshot workflow, desktop store assets can legitimately be produced from this build.
