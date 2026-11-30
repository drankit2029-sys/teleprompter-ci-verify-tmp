# Teleprompter — Android XR Compatibility Verdict

**App:** `com.accessoryTools.teleprompter` (Teleprompter), Jetpack Compose + Kotlin, `minSdk 28`, `targetSdk 37`.
**Question:** Does the app actually work on Android XR (Galaxy XR / other Android XR headsets), for Google Play store-listing purposes?
**Assessment date:** 2026-11-24.
**Method:** authoritative documentation review + static audit of the real source and built APK + emulator/device availability checks. No real XR device or XR emulator session was available (see Limitations), so runtime XR behavior of overlays/screen capture is **unverified** and is not claimed as working.

## VERDICT: PARTIAL

**One sentence:** The app is installable and should render as an ordinary resizable 2D panel on Android XR (no blocking `<uses-feature>` declarations, `targetSdk 37`), but its defining features — a transparent `SYSTEM_ALERT_WINDOW` overlay floating above the camera/other apps, the PiP fallback, and MediaProjection-based adaptive contrast — are phone/tablet 2D-stack features with no verified XR support and no XR input/UI adaptation, so **store-listing XR screenshots cannot honestly be produced for this app as an XR experience right now**; the app must first be made XR-compatible (or XR claims limited to a plain 2D in-panel teleprompter).

Confidence: **high** for installability/2D-panel behavior and for the absence of XR-specific code; **medium** for the overlay/PiP/capture feature-loss conclusion (based on the Android XR app model + static audit, not on a real Galaxy XR run). Google's own docs say 2D mobile apps are "automatically compatible" as flat panels but explicitly warn of a "less-optimal user experience" and require checking camera preview/media projection behavior — they do **not** promise overlay or capture parity.

---

## 1. Research findings and citations

### 1.1 How ordinary 2D apps run on Android XR
- "Your 2D mobile or large-screen Android app works by default in Android XR, displayed as a 2D panel inside 3D space." — <https://developer.android.com/develop/xr/jetpack-xr-sdk/add-xr-to-existing>
- "Existing 2D mobile apps are automatically compatible with Android XR headsets and wired XR glasses devices as long as they don't require any features that are unsupported, such as telephony. Users can complete critical task flows … but … less-optimal user experience." — <https://developer.android.com/develop/xr/check-mobile-app-readiness>
- XR-compatible tier definition: app "runs full screen on a panel in the user's environment", not letterboxed, "automatically opted in and available on the Google Play Store"; apps requiring unsupported features are not installable through Play. — <https://developer.android.com/docs/quality-guidelines/android-xr/immersive>
- Default launch is **Home Space** (side-by-side 2D panels); Full Space and spatialization are opt-in. — <https://developer.android.com/develop/xr/jetpack-xr-sdk/transition-home-space-to-full-space>
- Play distribution: mobile-track apps are automatically discoverable to Android XR users "as long as the app doesn't include any unsupported features for Android XR." — <https://developer.android.com/develop/xr/package-and-distribute>

### 1.2 Manifest / API / Play requirements
- No generic `<uses-feature android:name="android.hardware.xr">` declaration is required for an ordinary 2D app; XR-specific features are `android.software.xr.api.spatial`, `android.software.xr.api.openxr`, `android.hardware.xr.input.controller`, etc. If an XR SDK is bundled into a mobile APK, the XR features must be declared `android:required="false"` (or `true` on a dedicated XR track). — <https://developer.android.com/develop/xr/jetpack-xr-sdk/build-immersive>, <https://developer.android.com/develop/xr/openxr/get-started>
- Unsupported `uses-feature` values that cause Play filtering on XR include telephony/SIP, GPS, NFC, many camera flags, **`android.software.picture_in_picture`**, legacy VR, and `android.hardware.type.*`. Mark optional where needed. — same URLs above.
- Target SDK: Android XR apps must target **API 34+** for new submissions/updates from **Aug 31, 2026** (general Play target API 36+); extension to Nov 1, 2026 available on request. This app targets **37**, so it satisfies the requirement. — <https://support.google.com/googleplay/android-developer/answer/11926878?hl=en>
- Start-mode properties (`PROPERTY_XR_ACTIVITY_START_MODE`) are only for choosing Home/Full Space, not needed for default 2D behavior. — <https://developer.android.com/develop/xr/jetpack-xr-sdk/transition-home-space-to-full-space>
- No separate XR declaration in Play Console is documented for a plain 2D app. — <https://developer.android.com/develop/xr/package-and-distribute>

### 1.3 SYSTEM_ALERT_WINDOW overlays on Android XR
- **No authoritative Android XR documentation states that `SYSTEM_ALERT_WINDOW`/`TYPE_APPLICATION_OVERLAY` overlays work in the XR spatial environment.** Google's XR readiness checklist does not list 2D cross-app overlays as an XR capability. The XR app model presents apps as 2D panels, so "float above the camera or any other app" has no documented XR equivalent.
- Generic Android rules still apply: user must grant the permission (API 23+), target apps can hide overlays via `Window.setHideOverlayWindows()` (API 35+), full-occlusion touches from non-trusted overlays are blocked. — <https://developer.android.com/privacy-and-security/risks/tapjacking>
- Android 15+ restricts foreground-service starts while holding `SYSTEM_ALERT_WINDOW`. — <https://developer.android.com/about/versions/15/behavior-changes-15>
- **Conclusion:** overlay support on XR is unverified and cannot be promised in a store listing. Treat the flagship overlay mode as non-functional on XR until tested on Galaxy XR.

### 1.4 MediaProjection screen capture on Android XR
- XR readiness guidance explicitly flags **"Camera preview and media projection"** as an area to check when adapting a 2D app. — <https://developer.android.com/develop/xr/check-mobile-app-readiness>; generic guide <https://developer.android.com/guide/topics/large-screens/camera-preview-and-media-projection>
- Generic rules: per-session `createScreenCaptureIntent()` consent, one `MediaProjection` token / one `createVirtualDisplay()`, `mediaProjection` foreground-service type for targetSdk 34+, `onCapturedContentResize()` for resizes, status-bar chip and auto-stop on lock (Android 15 QPR1+), resizable app required. — <https://developer.android.com/media/grow/media-projection>, <https://developer.android.com/media/platform/av-capture>
- XR-specific documented limitation: DRM-protected spatial video is rendered to a protected buffer that prevents screen capture. — <https://developer.android.com/develop/xr/jetpack-xr-sdk/add-spatial-video>
- **No authoritative XR-specific statement was found that MediaProjection of the headset display works or fails for ordinary 2D panels.** Treat it as unverified; test on device. This app's projection path also hard-gates on `Display.DEFAULT_DISPLAY`.

### 1.5 Android XR emulator system images / profiles
- Official setup requires **Android Studio Canary** and AVD Form Factor → XR → **"XR Headset"** or **"XR Glasses"**; host OS support is **macOS 13.3+ on Apple Silicon or Windows 11** with 9th-gen Intel / Ryzen 1000+, 16 GB RAM, 8 GB VRAM — **no Linux host support is documented**. — <https://developer.android.com/develop/xr/jetpack-xr-sdk/run/create-avds/xr-headsets-glasses>
- Emulator limitations (authoritative): single-handed/right-hand pinch only, **simulated** passthrough (not real), mouse/keyboard/eye-tracking modes, no OpenXR support in the emulator (experimental since Emulator 35.4.4 Canary). — <https://developer.android.com/develop/xr/jetpack-xr-sdk/run/emulator/xr-headsets-glasses>, <https://developer.android.com/studio/releases/emulator>
- This VM's SDK repository does expose XR system images: `system-images;android-34;google-xr;x86_64` (Google Play XR, revision 7, tag `android-xr,google_apis_playstore`), plus `android-xr-preview-playstore` and `android-xr-v3-playstore` variants for arm64/x86_64. Device profiles include `xr_headset_device` and `xr_glasses_device`. These are official SDK packages, but the XR emulator itself is not supported on this Linux host. — local `sdkmanager --list` / `avdmanager list device`; repository listing <https://dl.google.com/android/repository/sys-img/google_apis/sys-img2-1.xml>

### 1.6 Authoritative Google Play XR screenshot spec
From Play Console Help, **Add preview assets to showcase your app** (<https://support.google.com/googleplay/android-developer/answer/9866151?hl=en>), verbatim:

> **Android XR:** To showcase your app, you must upload between 4 and 8 screenshots. Screenshots must be PNG or JPEG, up to 8 MB each, 8:5 aspect ratio.
> - Recommended image resolution: 3840x2400 (minimum 1920x1200).

| Property | Required XR value |
|---|---|
| Count | **4–8** screenshots |
| Aspect ratio | **8:5** |
| Minimum resolution | **1920 × 1200** |
| Recommended resolution | **3840 × 2400** |
| Format | **PNG or JPEG** (24-bit PNG, no alpha, per general requirements) |
| Max file size | **8 MB per image** |
| Device type | Android XR headsets (device-specific screenshots) |

Note: Google's "Capture app screenshots for Google Play" page (<https://developer.android.com/google/play/requirements/screenshots-android-cli>) currently documents phone, foldable, tablet and laptop/desktop capture only — **no XR/8:5 spec and no 2026-11-18 XR update could be verified there**. The authoritative XR numbers above come from Play Console Help.

---

## 2. Build and static evidence

### 2.1 Build / APK verification (completed)
- `./gradlew :app:assembleBaseDebug` → **BUILD SUCCESSFUL** in 43 s; APK: `/home/ubuntu/Teleprompter-XR/app/build/outputs/apk/base/debug/app-base-debug.apk` (46,060,666 B).
- `aapt2 dump badging`: `minSdkVersion 28`, `targetSdkVersion 37`, permissions `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`, Ad ID / Privacy Sandbox permissions, `WAKE_LOCK`.
- Merged manifest inspected at `app/build/intermediates/merged_manifests/baseDebug/processBaseDebugManifest/AndroidManifest.xml`: **no `<uses-feature>` elements at all** → nothing filters the app off XR devices in Play, but also no XR feature/opt-in.
- Library-injected permissions/features confirmed: AdServices `android.ext.adservices` (`required=false`), WorkManager services/receivers, AdMob `AdActivity`, Custom Tabs queries. No XR SDK or XR permission was injected.

### 2.2 Static incompatibility evidence table

| Area | Concrete finding | Evidence (file:line, relative to `/home/ubuntu/Teleprompter-XR/`) | XR impact |
|---|---|---|---|
| Manifest – permissions | `SYSTEM_ALERT_WINDOW` declared and required by the whole overlay mode. | `app/src/main/AndroidManifest.xml:5`; `.../overlay/PrompterOverlayService.kt:176-181`; `.../MainActivity.kt:278,620-622,1111-1122` | **Blocker for flagship mode.** No documented XR cross-app 2D overlay surface; the overlay-permission settings flow is a 2D phone UX. |
| Manifest – FGS | `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`; service type `specialUse\|mediaProjection` with subtype text describing "transparent, non-interactive overlay above other apps while the user records video". | `app/src/main/AndroidManifest.xml:6-8,75-83` | Play special-use declaration needed; XR grant/behavior unverified; `startForeground` failure is fatal to overlay startup. |
| Manifest – features | **No `<uses-feature>` at all** (no camera/mic/touchscreen/orientation/VR/AR/XR). | `app/src/main/AndroidManifest.xml:2-90` | Positive: installable; negative: treated as ordinary handheld 2D app, no XR tier. |
| Manifest – activity | `configChanges="screenSize\|smallestScreenSize\|screenLayout\|orientation\|keyboardHidden"`, `resizeableActivity="true"`, no orientation lock. | `app/src/main/AndroidManifest.xml:39,42` | Positive: panel resize won't restart activity; Compose must still adapt (below). |
| Manifest – PiP | `supportsPictureInPicture="true"`; runtime `FEATURE_PICTURE_IN_PICTURE` guard disables the button when absent. | `app/src/main/AndroidManifest.xml:44`; `.../MainActivity.kt:163-168,267-270`; `.../ui/StageScreen.kt:1182-1189` | PiP is not an XR presentation mode; advertised "fallback when overlays are blocked" is dead on XR. Graceful, but feature loss. |
| Build config | `compileSdk 37`, `targetSdk 37`, `minSdk 28`; no `androidx.xr.*`/OpenXR/Sceneform/`windowsizeclass` dependency. | `app/build.gradle:32-35,64-69,172-185`; `gradle/libs.versions.toml:1-32` | Meets Play's API 34+ XR target requirement, but the app is flat 2D only. |
| Compose adaptivity | `screenWidthDp/screenHeightDp` heuristics (`isLandscapeScreen`, `isShortLandscape`, `isCompactHeightScreen`), no `WindowSizeClass`. | `.../ui/Adaptive.kt:13-38` | XR panel resizing flips phone-style breakpoints; layout can change unexpectedly. |
| Compose layout | `useSidePanel = isLandscape`; breakpoints 600/640/840 dp, 240–560 dp side panel; content caps 900–1,320 dp. | `.../ui/StageScreen.kt:96-97,148-183,435-450`; `.../ui/library/LibraryScreen.kt:95-97`; `.../ui/editor/EditorScreen.kt:75-76`; `.../ui/settings/SettingsScreen.kt:65` | On a large XR virtual panel the UI remains a narrow centered strip; not distance/angle aware. |
| Compose text | Stage text capped 1000/2000 dp, compact font 12–24 sp. | `.../prompter/PrompterStage.kt:60-67,175-179,233` | Legibility at headset viewing distance unaddressed. |
| Compose input | `detectVerticalDragGestures`, `detectTapGestures`, velocity fling; hardware key codes; no gaze/pinch/hover/controller APIs. | `.../ui/StageScreen.kt:188-220`; `.../overlay/OverlayControlBar.kt:181-226,329-356`; `.../MainActivity.kt:931-1043` | XR input model unsupported; scrubbing/controls may be unusable. |
| Overlay window | `TYPE_APPLICATION_OVERLAY` via `WindowManager.addView` for script and control windows; `FLAG_NOT_TOUCHABLE`, `FLAG_LAYOUT_NO_LIMITS`, cutout mode. | `.../overlay/PrompterOverlayService.kt:673-724,286-291,1106-1111` | **Blocker**: no general cross-app overlay surface in XR; flags reference 2D cutouts/stacking. |
| Overlay display selection | Targets a specific `displayId`, `createDisplayContext`, stops when display disappears; activity can launch on overlay display via `setLaunchDisplayId`. | `.../PrompterOverlayService.kt:92-99,184-214,381-399`; `.../MainActivity.kt:1157-1163` | XR logical displays/panels don't map to phone display IDs; overlay may be torn down. |
| Overlay permission UX | Disclosure says "float above the camera or any other app"; opens `ACTION_MANAGE_OVERLAY_PERMISSION`, failure → Toast. | `.../MainActivity.kt:412-443,1111-1122` | XR has no equivalent camera-app-overlay workflow. |
| Overlay a11y | Script view `IMPORTANT_FOR_ACCESSIBILITY_NO`. | `.../overlay/PrompterOverlayView.kt:146-151` | XR accessibility users cannot access overlay text. |
| MediaProjection entry | `createScreenCaptureIntent()` launched without `runCatching`; result starts overlay service. | `.../MainActivity.kt:446-466,324-352` | Unguarded if XR rejects/doesn't provide consent. |
| MediaProjection capture | `ImageReader` + `createVirtualDisplay(..., VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ...)`, luminance sampling ~700 ms. | `.../PrompterOverlayService.kt:63-81,763-850,1101-1104` | "Screen beneath overlay" is a 2D concept; no XR proof. Manual-color fallback exists (`913-927`) but adaptive feature effectively unavailable. |
| MediaProjection gate | Adaptive contrast only if `displayId == Display.DEFAULT_DISPLAY`. | `.../MainActivity.kt:265-270,374-389`; `.../PrompterOverlayService.kt:215-238` | XR panel on non-default display silently loses feature. |
| PiP implementation | Aspect cycling, `RemoteAction`s, `setSeamlessResizeEnabled(false)`, PiP debug receiver. | `.../MainActivity.kt:151-189,191-248,1146-1153`; `.../platform/PrompterCommandReceiver.kt:31-36`; `app/src/debug/AndroidManifest.xml:5-11` | Entire subsystem inert on XR. |
| Ads | `play-services-ads 25.5.0`, UMP 4.0.0; `AdView` WebView banners, full-screen interstitials on stage exit, WebView consent form. | `gradle/libs.versions.toml:10-11,26-27`; `app/build.gradle:184-185`; `.../ads/BannerAdSlot.kt:47,66-72,93-169`; `.../ads/InterstitialAds.kt:67-126`; `.../ads/ConsentManager.kt:32-99`; `.../MainActivity.kt:128-142,580-600` | 2D-only ad/consent UI, not XR input-aware; full-panel interstitial highly disruptive in headset. `MobileAds.initialize` and UMP failures are guarded, so app stays usable. |
| Edge-to-edge / insets | `enableEdgeToEdge()`, hide system bars on stage, `safeDrawingPadding()`. | `.../MainActivity.kt:34,109,490-508`; `.../ui/StageScreen.kt:181,228,295` | Phone bar/cutout assumptions have no XR equivalent; XR panel chrome behavior untested. |

**What works in the app's favor:** no orientation lock, `resizeableActivity=true`, no camera/GPS/telephony `<uses-feature>` filters, Compose uses `BoxWithConstraints`/`fillMaxSize`, PiP/projection availability checks and manual-color fallbacks prevent crashes. The base in-app teleprompter (library → editor → stage → settings) is ordinary Compose UI and should render in an XR 2D panel; this is a static/documentation inference, **not** a verified XR run.

---

## 3. Emulator / device availability

- **Real XR hardware:** none available.
- **XR system image:** installed successfully in 2m01s — `system-images;android-34;google-xr;x86_64` (revision 7). AVD `XR-compat-avd` created with the official `xr_headset_device` profile.
- **Boot attempts (Emulator 37.4.1):** `-gpu swiftshader_indirect`, `swiftshader`, `lavapipe`, `angle`; installed `libvulkan1`, `mesa-vulkan-drivers`, `vulkan-tools`; enabled `Vulkan = on` in `advancedFeatures.ini` and `hw.gpu.enabled=yes`/`hw.gpu.mode=lavapipe`. Every attempt ended with:
  `FATAL | GPU driver is not supported to run avd: XR-compat-avd. Missing capabilities to support YCbCr content.`
  Host has only software Vulkan (`llvmpipe`, `VK_PHYSICAL_DEVICE_TYPE_CPU`, no YCbCr), no hardware GPU. Official docs list macOS/Windows hosts only for the XR emulator, so this is an environment limitation, not an app result.
- **Fallback:** a regular large-screen emulator (`desktop_large`, API 34 Android Desktop image, overridden to 1920×1200 @160 dpi, `emulator-5554`) booted successfully. The built debug APK installed and launched; library, editor and stage were navigated and **four clearly labelled 1920×1200 (8:5) reference frames** were captured to `/home/ubuntu/tp-compat/xr/evidence/` (unwatermarked originals in `evidence/raw/`). Each image carries a red banner reading `SIMULATED 2D PANEL - NOT XR`; file names also state `NOT-XR`. These are **not** XR evidence and must never be submitted as XR Play screenshots.
  - `simulated-2d-panel-01-library-initial-1920x1200-NOT-XR.png` — first, pre-relayout narrow centered panel (illustrates the static "narrow centered strip" finding).
  - `simulated-2d-panel-02-library-1920x1200-NOT-XR.png` — library after relayout to full desktop width.
  - `simulated-2d-panel-03-editor-1920x1200-NOT-XR.png` — script editor with side statistics panel.
  - `simulated-2d-panel-04-stage-1920x1200-NOT-XR.png` — presenting stage with control side panel.
- Existing `emulator-5558` (`k3d-api36`, owned by K3D) was never touched. `emulator-5557` (`api37`) belongs to another agent and was not touched.

---

## 4. Limitations

1. No Galaxy XR / Android XR device and no working XR emulator session → **overlay, MediaProjection, PiP, ads, input and layout behavior on real XR hardware are unverified**.
2. The "PARTIAL" verdict combines authoritative docs (2D apps run as panels; no promise of overlay/capture) with static code evidence; it is not a runtime pass/fail from an XR device.
3. The simulated 2D frames use a desktop/large-screen Android image, not an XR build; resizing, panning, system chrome and gaze/controller input are absent.
4. Play Console accepts XR screenshots only from genuine XR presentation; simulated desktop frames cannot be used for the XR device-type asset set.
5. Google's XR emulator docs and image licensing target Canary Android Studio and macOS/Windows; CLI use here is a best-effort workaround.
6. **Coordination conflict:** after capture, `talk.txt` recorded an orchestrator note that `emulator-5554` was also being driven by the parallel TP-DESKTOP agent at the same time as this agent's `desktop_large` capture session. The four frames above were taken from `desktop_large` on 5554 during that window; they may overlap TP-DESKTOP's input/capture. This does not affect the XR verdict (no XR device/emulator was involved), but the frames should be treated as potentially contended screenshots. 5554 was stopped by this agent afterward; no other agent's emulator was stopped.

---

## 5. Concrete fixes needed before XR claims / XR screenshots

1. **Test on real Android XR hardware** (Galaxy XR or equivalent) — install the APK via Play internal testing, run library/editor/stage/settings, overlay start, and projection consent; record actual failures.
2. **Replace the cross-app overlay with an XR-native presentation**: in-app immersive stage in Home Space/Full Space, or a Jetpack XR spatial panel (SceneCore / Compose for XR), with a supported small-panel mode; do not advertise "floats above the camera/other apps" on XR.
3. **Replace the PiP fallback** with an XR-appropriate persistent panel / multi-window flow; don't promise PiP on XR.
4. **Harden MediaProjection**: wrap `createScreenCaptureIntent()` in `runCatching`, check `FEATURE_MEDIAProjection`-style capability / XR support, remove or relax the `Display.DEFAULT_DISPLAY` gate, handle `onCapturedContentResize`, and keep the manual-color fallback. Verify capture actually works on XR; if not, expose manual contrast controls as the primary path.
5. **Add XR input support** (gaze/pinch/controller via Jetpack XR input APIs) and larger targets; provide non-touch stage controls.
6. **Adaptive layout**: use `WindowSizeClass`/`WindowMetrics` instead of phone dp heuristics, support arbitrary panel sizes/aspects, and size stage text for viewing distance; remove narrow fixed dp caps.
7. **Ads**: use XR-safe formats or suppress interstitials on XR; validate UMP WebView consent with XR input.
8. **Manifest**: if XR SDK features are added to the mobile APK, declare them `android:required="false"`; never add unsupported required `<uses-feature>` values (telephony, GPS, PiP, legacy VR, `hardware.type.*`).
9. **Only then** capture genuine XR Play assets: **4–8 PNG/JPEG images, 8:5, ≥1920×1200 (3840×2400 recommended), ≤8 MB each** from the real XR device/emulator, and submit them as XR device-type screenshots.

---

## 6. Verdict for store listing

- **Today:** do **not** submit XR device-type screenshots or claim XR-optimized support. The app is an ordinary 2D Android app that should be automatically discoverable/installable on Android XR, but its differentiating workflow is not verified or XR-native, and no legitimate XR screenshots can be produced in this environment.
- **After fixes 1–8 and a real XR capture session:** an "XR-compatible" (2D panel) listing with compliant 8:5 assets is feasible; an "XR-differentiated / Made for XR" listing requires actual XR features.

---

## 7. Sources (authoritative)

1. <https://developer.android.com/develop/xr/jetpack-xr-sdk/add-xr-to-existing>
2. <https://developer.android.com/develop/xr/check-mobile-app-readiness>
3. <https://developer.android.com/docs/quality-guidelines/android-xr/immersive>
4. <https://developer.android.com/develop/xr/jetpack-xr-sdk/transition-home-space-to-full-space>
5. <https://developer.android.com/develop/xr/package-and-distribute>
6. <https://developer.android.com/develop/xr/jetpack-xr-sdk/build-immersive>
7. <https://developer.android.com/develop/xr/openxr/get-started>
8. <https://support.google.com/googleplay/android-developer/answer/11926878?hl=en> (target API)
9. <https://developer.android.com/privacy-and-security/risks/tapjacking>
10. <https://developer.android.com/about/versions/15/behavior-changes-15>
11. <https://developer.android.com/guide/topics/large-screens/camera-preview-and-media-projection>
12. <https://developer.android.com/media/grow/media-projection>
13. <https://developer.android.com/media/platform/av-capture>
14. <https://developer.android.com/develop/xr/jetpack-xr-sdk/add-spatial-video>
15. <https://developer.android.com/develop/xr/jetpack-xr-sdk/run/create-avds/xr-headsets-glasses>
16. <https://developer.android.com/develop/xr/jetpack-xr-sdk/run/emulator/xr-headsets-glasses>
17. <https://developer.android.com/studio/releases/emulator>
18. <https://support.google.com/googleplay/android-developer/answer/9866151?hl=en> (XR screenshot spec)
19. <https://developer.android.com/google/play/requirements/screenshots-android-cli> (no XR spec found)
20. <https://dl.google.com/android/repository/sys-img/google_apis/sys-img2-1.xml> (XR system-image license/package listing)
