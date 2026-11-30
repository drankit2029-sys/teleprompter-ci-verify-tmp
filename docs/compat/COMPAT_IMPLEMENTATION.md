# Teleprompter — Desktop + Android XR compatibility implementation

Date: 2026-11-24 (UTC)
Source edited (canonical tree, sole editing session): `/home/ubuntu/Teleprompter`
Basis: `DESKTOP-COMPATIBILITY.md` §6, `XR-COMPATIBILITY.md` §5, `static-audit-notes.md`, `FEATURE_INVENTORY.md`.

No XR SDK / WindowSizeClass / other new dependencies were added. No emulators were started or stopped by this task; no screenshots or store-capture workflow were touched; no functional feature tests were run (a separate session handles those).

---

## 1. Fix inventory (file:line references)

### A. Desktop / touchless-Chromebook distribution and input

1. **Manifest distribution declarations (report §6.1)**
   - `app/src/main/AndroidManifest.xml:14-26` — added `android.hardware.touchscreen` and `android.hardware.touchscreen.multitouch` with `android:required="false"`, `android.software.picture_in_picture` with `required="false"` (the correct platform feature name; the report's `hardware.picture-in-picture` spelling is not a real feature string), and `<supports-screens>` with resizeable/small/normal/large/xlarge/anyDensity all true.
   - `app/src/main/AndroidManifest.xml:53` — `configChanges` now also includes `density|fontScale|uiMode|keyboard|navigation`; `resizeableActivity="true"`, `supportsPictureInPicture="true"`, no `screenOrientation` are preserved.
   - Verified in the merged manifest (`app/build/intermediates/merged_manifests/baseDebug/processBaseDebugManifest/AndroidManifest.xml:18-36`): all three `<uses-feature>` entries have `android:required="false"`, so PiP is **not** required for Play filtering.

2. **Large-screen reflow (report §6.4/§6.6, XR §5.6)**
   - `ui/Adaptive.kt:16-33` — new `rememberWindowWidthDp()` / `rememberWindowHeightDp()` built on `LocalWindowInfo.current.containerSize`; all existing breakpoint helpers (`:37-58`) now use actual window metrics instead of whole-device `LocalConfiguration`, so they follow desktop window resize / multi-window / XR panel changes.
   - `ui/library/LibraryScreen.kt:130,269` — 1240dp cap raised to 2560dp at window widths ≥1280dp (non-binding below that).
   - `ui/settings/SettingsScreen.kt:88-89,180` — 900dp cap raised to 1440dp at ≥1280dp.
   - `ui/editor/EditorScreen.kt:120-121,283` — 1320dp cap raised to 2240dp at ≥1280dp.
   - `ui/StageScreen.kt:125,267,330,372` — 1100dp chrome cap raised to 1920dp at ≥1280dp; `ui/StageScreen.kt:190` clamps the side-panel stage width to ≥1dp so a saved 560dp panel can no longer compute a negative width.
   - `prompter/PrompterStage.kt:49-51,67-75` — new optional `maxTextWidthDp` (default **1000dp**, unchanged) and `readableAtDistance` (default false) parameters; `ui/StageScreen.kt:126-130,197-198` supplies 1920dp at ≥1280dp and 2400dp on XR plus a 1.25× / 140sp ceiling for XR viewing distance. The `min(constraints.maxWidth, maxTextWidth)` path already prevents clipping at 8:5, 16:9, 9:16 and 21:9.
   - `ads/BannerAdSlot.kt:98-104` — inline adaptive banner request width capped at 728dp; phone/tablet widths (<728dp) are unaffected.

3. **Mouse wheel / trackpad scrolling (report §6.4, B5)**
   - `ui/WheelScroll.kt:19-43` — new reusable `Modifier.onWheelDelta` + `Modifier.wheelScroll(ScrollState)`. The installed Compose BOM has no `Modifier.onPointerEvent`, so this uses its exact equivalent: `pointerInput` + `awaitPointerEvent(PointerEventPass.Initial)` filtered on `event.type == PointerEventType.Scroll` and `PointerType.Mouse`. Sign follows Compose's own `AndroidConfig.calculateMouseWheelScroll` (negative scroll factor), i.e. `dispatchRawDelta(-delta)`.
   - Applied to the stage script (`ui/StageScreen.kt:236-241`, mirrors drag-to-scrub while paused/unlocked), the stage control panel (`ui/StageScreen.kt:644`), settings (`ui/settings/SettingsScreen.kt:182`) and the library short-landscape rail (`ui/library/LibraryScreen.kt:284,294-295`). Library card grids are `LazyVerticalGrid`, which Compose already scrolls with the wheel natively.

4. **Stage keyboard handling respects focus/dialogs (report §6.5, B4)**
   - `ui/DialogFocus.kt:12-36` — new `DialogFocusTracker` (counts overlapping dialogs) and `TrackDialogOpen` helper, provided from `MainActivity.kt:100,132-135`.
   - `MainActivity.kt:302` tracks the two root disclosure dialogs; `ui/StageScreen.kt:1336` (numeric `Set …` field) and `:1813` (custom colour dialogs) track their own dialogs.
   - `MainActivity.kt:999-1015` — `dispatchKeyEvent` now skips all stage shortcuts when a dialog is open, a native `EditText` has focus, or the Activity window has lost focus (dialog window); Space/Enter/typing/media keys reach the focused field instead.

5. **Overlay control bar keyboard reachability + fallbacks (report §6.7)**
   - `overlay/OverlayControlBar.kt:179-180,258-263,381-383,393-417` — every action button and the collapsed "TP" square are focusable with generated IDs, Enter / Numpad Enter / D-pad centre / Button A / Space key activation, and key-label content descriptions. Focus order follows child insertion order. Notification Play/pause + Stop actions remain (unchanged, `PrompterOverlayService.kt` notification builder).
   - `MainActivity.kt:323` — clearer notification-denied explanation ("keep Teleprompter open and use its stage controls …").
   - `MainActivity.kt:473-476` — overlay-permission disclosure now explains that devices without "display over other apps" can keep the full-screen stage instead.
   - Known constraint: the overlay control window intentionally stays `FLAG_NOT_FOCUSABLE` so it cannot steal keyboard input from the app underneath; keyboard operation of that bar is therefore only possible on windowing systems that route focus into it. Notification actions remain the reliable fallback.

6. **PiP unavailable → no dead control**
   - `MainActivity.kt:182-184` — `enterPrompterPip()` uses the centralized capability snapshot.
   - `ui/StageScreen.kt:1193-1203` — when PiP is absent/unsupported the button is replaced by the explanation "Picture-in-picture is not available here; the full-screen stage still works."; `:1238-1246` updates the Window-tab context text. On devices/Chromebooks that do report PiP, the control and behaviour are unchanged.

### B. Android XR compatibility

7. **Centralized runtime form-factor detection (XR §5.1/§5.8)**
   - New `formfactor/DeviceCapabilities.kt:1-81` — caches a snapshot from `PackageManager.hasSystemFeature` for `android.hardware.type.pc`, `android.software.xr.api.spatial`, `android.software.xr.api.openxr`, and `PackageManager.FEATURE_PICTURE_IN_PICTURE`. Exposes `isXr`, `isDesktop`, `showPictureInPictureEntry`, `showOverlayEntry`, `allowInterstitialAds`, `readableStageText`, `maxStageTextWidthDp` plus `LocalDeviceCapabilities` (`:79`). No required XR `<uses-feature>` was added; no XR SDK dependency was added.
   - `MainActivity.kt:121,132-135` initializes and provides it; `ui/StageScreen.kt:120,124` and `ui/settings/SettingsScreen.kt:279` consume it.

8. **XR focus stage replaces overlay/PiP (XR §5.2/§5.3/§5.4)**
   - `ui/StageScreen.kt:443-447` — XR-only chrome line "XR focus stage · system overlay / PiP unavailable".
   - `ui/StageScreen.kt:1205-1224` — on XR the Transparent-overlay button is replaced with the in-app focus-stage explanation; manual text/background colours remain on the Look tab (untouched).
   - `ui/settings/SettingsScreen.kt:279-287` — the Settings overlay card shows the same explanation instead of permission/start controls on XR.
   - `MainActivity.kt:346,361-373,408-420,679-688` — every overlay start path is gated by `showOverlayEntry`; `PrompterOverlayService.start` is never called on XR, including from the projection result callback.
   - `MainActivity.kt:516-532` — `createScreenCaptureIntent()` is wrapped in `runCatching`; failure shows a toast and falls back to manual high-contrast colours (no crash). The fallback helper `startOverlayWithManualColors()` (`MainActivity.kt:345-356`) is also XR-gated.

9. **Adaptive layout / text for arbitrary panels (XR §5.6)**
   - Covered by items 2 and 3 above: WindowMetrics-based breakpoints, raised caps at ≥1280dp, raised XR stage text width (2400dp), larger XR text ceiling (140sp effective), negative-width clamp, and wheel scrubbing so no precision-only drag path is required (transport buttons, presets and −/+ controls already existed).

10. **Ads on XR/desktop (XR §5.7)**
    - `ads/InterstitialAds.kt:77-83` — full-screen interstitials suppressed when `allowInterstitialAds` is false (XR or desktop), regardless of future call sites.
    - `ads/BannerAdSlot.kt:98-104` — banners are kept (they render as ordinary 2D views) but capped to 728dp. Banners remain only on Library/Settings; never stage, overlay or PiP.

---

## 2. Build and verification

- `JAVA_HOME=/opt/jdk-21 ANDROID_HOME=/home/ubuntu/android-sdk JAVA_TOOL_OPTIONS="-Djava.net.preferIPv4Stack=true" ./gradlew clean :app:assembleBaseDebug`
  → **BUILD SUCCESSFUL in 10s**, 39/39 tasks executed. Log: `/home/ubuntu/tp-compat/compat-build-clean.log`.
  APK: `app/build/outputs/apk/base/debug/app-base-debug.apk` (46,183,087 B).
- `./gradlew :app:lintBaseDebug` → **BUILD SUCCESSFUL in 14s**. Log: `/home/ubuntu/tp-compat/compat-lint-final.log`. (lint config restricts checks to `NewApi|InlinedApi|OldTargetApi` unless `-PfullLint=true`.)
- Only compiler warning is the pre-existing `LocalLifecycleOwner` deprecation in `ads/BannerAdSlot.kt:65` (untouched line).
- Merged manifest verified: touchscreen/multitouch/PiP features all `required="false"`; `resizeableActivity="true"`, PiP supported, no orientation lock.
- No emulator was claimed, started or stopped by this task.

## 3. Phone / tablet behaviours intentionally unchanged

- All defaults below 1280dp window width: 1000dp stage text cap, 1100dp stage chrome, 1240dp library, 900dp settings, 1320dp editor, compact font scaling, side-panel widths (260/320/380dp) and resize clamps (240–560dp), short-handset landscape rail, FAB visibility rules, all grid minimums and dialogs.
- Stage keyboard shortcuts, MediaSession actions, PiP aspect cycling/actions, overlay start/disclosure/permission flow, MediaProjection consent, notification actions, area editor, ad-free `agent*` flavors and UMP/AdMob initialization are unchanged on handheld devices.
- Interstitials still fire on the phone/tablet stage-exit path with the existing ≥2 actions / ≥60 s gate; banners still rotate every 60 s in Library/Settings.
- No new permissions, no XR SDK, no orientation lock, and no change to script storage/import/export.

## 4. Remaining limitations

1. **No real XR hardware available for runtime XR verification.** The XR emulator cannot boot on this Linux host (no hardware Vulkan/YCbCr), so overlay/PiP/media-projection/ads/input/layout behaviour on a real Galaxy XR is still **unverified** and is not claimed as working. All XR changes are capability-gated and build-verified only.
2. No ChromeOS/touchless Chromebook hardware test was run; Play installability and system overlay permission availability there should still be validated on device.
3. Keyboard operation of the overlay control bar depends on the window manager routing focus into the `FLAG_NOT_FOCUSABLE` overlay window; notification actions and in-app stage controls remain the reliable fallback.
4. The app remains a flat 2D panel on XR (no Jetpack XR spatial panel / gaze / controller APIs). This is deliberate: adding XR SDK dependencies would require an XR device/emulator to validate and would violate the "no required XR features" constraint.
5. Mouse-wheel handling uses `pointerInput` + `PointerEventType.Scroll` because `Modifier.onPointerEvent` does not exist in Compose BOM 2026.09.00; behaviour was not exercised on a physical mouse in this phase (functional testing is a separate session).
6. No full lint pass with `-PfullLint=true` was requested or run; the project's standard `lintBaseDebug` configuration passed.
