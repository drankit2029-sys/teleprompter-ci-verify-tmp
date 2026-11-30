# Teleprompter — Post-Compatibility Authoritative Feature Audit

**Date:** 2026-11-24 (UTC) · **Status:** FINAL · **Method:** read-only source + document analysis; no source files, screenshots, or emulators were modified or driven by this audit.

## Scope, sources, and reconciliation

**Sources read in full (required):** `FEATURE_INVENTORY.md` (baseline), `COMPAT_IMPLEMENTATION.md`, `DESKTOP-COMPATIBILITY.md`, `XR-COMPATIBILITY.md`, `CAPTURE_SPEC.md` (defines the 8 slots), all `app/src/main/java/com/accessoryTools/teleprompter/**/*.kt`, `AndroidManifest.xml`, `build.gradle.kts` / `app/build.gradle`, `strings.xml`, plus debug-source and prior capture evidence for cross-checks.

**Baseline verdict:** `FEATURE_INVENTORY.md` remains accurate for phone/tablet behavior. It is **superseded** only where the compatibility implementation added form-factor gating, wheel/focus input, fallback notices, and raised layout caps (documented in §4). Nothing in `FEATURE_INVENTORY.md` §11 ("planned but NOT implemented") became implemented.

**String-source note:** `strings.xml` contains exactly one resource — `app_name = "Teleprompter"`. **Every other label quoted below is a hard-coded Kotlin literal.** Quotes are verbatim; dynamic interpolations are shown as `${…}`. Enum-derived labels are named.

**Device-class dp geometry** (explains every YES/NO in the coverage matrix; computed from `CAPTURE_SPEC.md` resolutions/densities):

| Class | Capture size / density | Window dp | Breakpoints reached |
|---|---|---|---|
| Phone | 1080×1920 @480dpi | **360×640dp** | COMPACT (<600), short-height (<600) |
| 7-inch tablet | 1080×1920 @240dpi | **720×1280dp** | MEDIUM (600–840) |
| 10-inch tablet | 1080×1920 @160dpi | **1080×1920dp** | EXPANDED (≥840), but <1280 for raised caps |
| Desktop | 1920×1080 @160dpi | **1920×1080dp** | EXPANDED, ≥1280 raised caps apply |
| Android XR (simulated 2D panel) | 1920×1200 @240dpi | **1280×800dp** | EXPANDED, ≥1280 raised caps apply; 8:5 |

XR results are a **static/inference verdict**: no bootable XR emulator or hardware exists on this host; no real XR screenshots were captured (see `XR-COMPATIBILITY.md` §3–4). The `android-xr` class screenshots are *simulated 2D-panel* assets and must be labelled as such.

**The 8 Play Store slots** (identical for every class, per `CAPTURE_SPEC.md`):

| Slot | Name | Required state |
|---|---|---|
| 01 | `01-library` | Populated library: search, Favorites chip, sort label, New/Import/Paste, script cards |
| 02 | `02-editor` | Editor with title/body, "Saved", Undo/Redo, word/duration stats |
| 03 | `03-stage-playback` | Stage actively scrolling; transport, WPM, position bar, focus line |
| 04 | `04-stage-text` | Text tab configured (size, font, alignment, spacing, margins) |
| 05 | `05-stage-look` | Look tab (colors, mirror, focus/edge fade) |
| 06 | `06-stage-window` | Window tab; overlay/PiP/adaptive controls, or XR/desktop fallback notice |
| 07 | `07-overlay-camera-resize` | Overlay over camera-style still, expanded control bar **and** magenta resize handles |
| 08 | `08-settings-pip` | Settings + PiP entry where supported; desktop/XR fallback panel |

Screenshot builds use the **ad-free `agentOne` flavor** (`AD_FREE=true`), so ad UI is absent from all 8 slots by design (see F16/F45/F108/F109).

---

## 1. Master feature table

"Desktop" / "XR" columns state where and how the feature appears on those classes. Slot column uses the 01–08 numbers above; `—` means no slot directly demonstrates it (see §3).

### A. Library (route `library`)

| ID | Feature | Screen/route | Exact UI label(s) | User action | Expected behavior | Desktop | XR | Slot |
|---|---|---|---|---|---|---|---|---|
| F01 | Header + script count | Library | `"TELEPROMPTER"`; `"Your local script library"` / `"1 script stored on this device"` / `"$N scripts stored on this device"` | View | Yellow NeoPanel; count is total stored scripts, not filtered count | Same, widened to 2560dp at ≥1280dp | Same at 1280dp | 01 |
| F02 | Settings navigation | Library header | Gear icon, `contentDescription="Settings"` | Tap | Navigates to `settings` | Same | Same | 01, 08 |
| F03 | Search | Library toolbar / rail | `"Search titles and scripts"`; `"Search"` (short-landscape rail) | Type | Case-insensitive filter over title **and** content; query survives recomposition | Same | Same | 01 |
| F04 | Favorites filter | Library toolbar / rail | `"Favorites"` (FilterChip) | Tap | Favorites-only view; persisted to DataStore | Same | Same | 01 |
| F05 | Sort selector | Library toolbar / rail | `"Recently edited"`, `"Title"`, `"Newest first"` (button + dropdown items) | Tap → select | Re-sorts and persists | Same | Same | 01 (label; open menu only in prior matrix) |
| F06 | New script | Library | `"New script"` (FAB or inline button) | Tap | Creates `"Untitled script"`, opens Editor | Same | Same | 01, 02 |
| F07 | Import files | Library | `"Import"`; snackbars `"Imported 1 script"` / `"Imported $N scripts"`, `"Could not import: …"`, `"Could not import the selected file(s)."` | Tap → SAF multi-select | Imports TXT/MD/HTML/DOCX/ODT/RTF/octet-stream | Same | Same | 01 (button only; see §3) |
| F08 | Paste from clipboard | Library | `"Paste"`; `"Pasted script from clipboard"` / `"Clipboard is empty"` | Tap | Creates `"Pasted script"` from clipboard text | Same | Same | 01 (button only) |
| F09 | Open / Edit script | Library card | Card title; `"Edit"`; `"${words} words · ${duration} · ${relative}"`; `"Empty script"` | Tap card or Edit | Opens Editor for that script | Same | Same | 01 |
| F10 | Present from card | Library card | `"Present"` | Tap | Marks opened, loads `PrompterSession` with saved position/settings → Stage | Same | Same | 01 |
| F11 | Favorite toggle | Library card | cd `"Add favorite"` / `"Remove favorite"`; magenta heart when on | Tap | Toggles favorite | Same | Same | 01 |
| F12 | Card overflow actions | Library card | cd `"More actions"` → `"Duplicate"`, `"Share"`, `"Delete"` | Tap → select | Duplicate → `"{title} copy"`; Share → chooser; Delete → trash | Same | Same | 01 (card only; menu in prior matrix) |
| F13 | Delete + Undo | Library snackbar | `"Deleted ${title}"`, `"Undo"` | Delete, then Undo | Restores script from `files/trash` (30-day purge) | Same | Same | — (prior matrix) |
| F14 | Loading state | Library | `CircularProgressIndicator` | View | Shown while repository loads; banner ad disabled | Same | Same | — (transient) |
| F15 | Empty states | Library | `"No scripts yet"`, `"No favorites yet"`, `"No matching scripts"` + body texts + `"New script"`/`"Import"`/`"Paste"` | View / tap | Explains state and offers creation paths | Same | Same | — (01 is populated) |
| F16 | Banner ad (Library) | Library bottom | `"ADVERTISEMENT"`, `"Loading advertisement…"`, `"Advertisement unavailable"`, `"Ad paused while this screen finishes saving"` | Passive | 60dp adaptive banner; rotates 60s; width capped 728dp post-compat | Same, capped 728dp | Same 2D banner | — (ad-free build; base flavor only) |
| F17 | Responsive library layout / wheel rail | Library | No labels (300dp short-landscape rail; 232dp grid) | Wheel/trackpad in rail; native grid scroll | FAB hidden when short-landscape/compact-height/compact-width; cap 1240dp → **2560dp at ≥1280dp** | Rail not used; 2560dp cap at 1920dp | 2560dp cap at 1280dp | 01 |
| F18 | Share-target / open-with import | Global → Editor | Toasts `"The shared content did not include text."`, `"The opened item did not include a file."`, `"Could not import the shared content."` | Other app sends/opens content | Imports via `ScriptImporter`, opens Editor | Same | Same | — (system-driven) |

### B. Editor (route `editor/{scriptId}`)

| ID | Feature | Screen/route | Exact UI label(s) | User action | Expected behavior | Desktop | XR | Slot |
|---|---|---|---|---|---|---|---|---|
| F19 | Top bar / Back | Editor | `"EDIT SCRIPT"`; cd `"Back"` | Tap or system Back | Saves title/body and pops; failure → `"Could not save the script."` | Same | Same | 02 |
| F20 | Autosave status | Editor top + bottom | `"Saved"`, `"Saving…"`, `"Save failed"` | Auto | 600ms debounce; survives rotation/process death | Same | Same | 02 ("Saved") |
| F21 | Undo / Redo | Editor top | `"Undo"`, `"Redo"` (disabled when empty) | Tap | Word-boundary/350ms coalesced history, max 100 entries / 2MB | Same | Same | 02 |
| F22 | Title field | Editor | Label `"Title"` | Type | Single line; drives export filename (`safeFileName`, 60 chars) | Same | Same | 02 |
| F23 | Script body | Editor | Label `"Script"`, placeholder `"Write or paste your script here…"` | Type/paste | 26sp line height; sentence capitalization; IME lift | Same | Same | 02 |
| F24 | Overflow menu | Editor | cd `"More actions"` → `"Find and replace"`, `"Share text"`, `"Export Markdown"`, `"Export plain text"` | Tap → select | Toggles find panel / shares / exports | Same | Same | 02 (wide builds show Find panel) |
| F25 | Find and replace | Editor | `"FIND AND REPLACE"`, `"$N matches"` (`"999+"` cap), `"Find"`, `"Replace with"`, `"Match case"`, `"Replace"`, `"Replace all"` | Type / tap | Literal, case-optional search; buttons disabled at 0 matches | Same; always visible on wide | Same | 02 (wide classes only) |
| F26 | Statistics panel | Editor (≥900dp) | `"SCRIPT STATISTICS"`, `"Words"`, `"Characters"`, `"Read time"`, `"Pace"`, autosave note | View | Live counts; hidden on narrow | Visible (1080/1920dp) | Visible (1280dp) | 02 (10in/desktop/XR) |
| F27 | Share text | Editor menu | `"Share text"` → chooser `"Share script"` | Tap | EXTRA_TEXT ≤200KB; larger via FileProvider file | Same | Same | — (system sheet) |
| F28 | Export MD / TXT | Editor menu | `"Export Markdown"`, `"Export plain text"`; `"Script exported"` / `"Export failed: …"` | Tap → SAF save | `{sanitized-title}.md` (prepends `# Title`) / `.txt` | Same | Same | — (prior matrix) |
| F29 | Present from Editor | Editor bottom | `"Present"`; `"$words words · $duration at ${wpm} wpm"` | Tap | Saves, loads session with lastPosition, → Stage | Same | Same | 03 (subsequent state) |
| F30 | Editor notices | Editor | `"Save failed"`, `"Could not save the script."`, `"Could not prepare the prompter."`, `"This script is no longer available."` | On error | Non-blocking feedback / placeholder | Same | Same | — (error states) |

### C. Settings (route `settings`)

| ID | Feature | Screen/route | Exact UI label(s) | User action | Expected behavior | Desktop | XR | Slot |
|---|---|---|---|---|---|---|---|---|
| F31 | Settings header / Back | Settings | `"SETTINGS"`, `"Reading defaults, overlay, backup, and app info"`, cd `"Back"` | Tap / Back | Returns to Library; 900dp → **1440dp cap at ≥1280dp**, wheel scroll | Same | Same | 08 |
| F32 | Default speed | Settings → Reading defaults | `"Speed"` value `"${n} wpm"` (40–260, 21 steps) | Drag slider | Persists default WPM | Same | Same | 08 |
| F33 | Default text size | Settings → Reading defaults | `"Text size"` value `"${n} sp"` (18–100, 40 steps) | Drag slider | Persists default size | Same | Same | 08 |
| F34 | Default adaptive contrast | Settings → Reading defaults | `"Adaptive contrast"` + `"Sample the screen below and pick light or dark text automatically."` | Toggle switch | Persists flag (used only with overlay projection) | Same toggle | Same toggle (but no projection path on XR) | 08 |
| F35 | Transparent overlay card | Settings → Transparent overlay | `"Display-over-other-apps permission is granted."` / `"…required."`; `"Overlay is live with adaptive contrast."` / `"…manual high-contrast colors."`; `"Start overlay"`, `"Stop overlay"`, `"Grant permission"`; explanatory paragraph | Tap | Permission disclosure → settings → start → service | Same (may require adb force-grant; verified in desktop report) | **Replaced by F36 notice** | 08 (desktop) |
| F36 | XR overlay-card fallback notice | Settings → Transparent overlay | `"XR focus stage: system overlays and picture-in-picture are not available on XR. Present your script full-screen instead; manual text and background colours remain available on the stage's Look tab."` | View | No permission/start/stop controls on XR | N-A | **Yes — the whole card** | 08 (XR) |
| F37 | Backup | Settings → Backup and restore | `"Back up"`; `"Backed up 1 script"` / `"Backed up $N scripts"` / `"Backup failed: …"` | Tap → SAF ZIP | `teleprompter-backup-yyyyMMdd-HHmm.zip`; ≤50MB/2000 entries | Same | Same | 08 |
| F38 | Restore | Settings → Backup and restore | `"Restore"`; `"Restored 1 script"` / `"Restored $N scripts"` / `"Restore failed: …"` | Tap → SAF ZIP | Merges scripts; skips exact copies; collision → `"(restored)"` titles | Same | Same | 08 |
| F39 | About | Settings → About | `"Teleprompter 1.0.0"`; local-first copy; `"Developer: Nexdert · Noxedus2008@gmail.com"`; `"Imports: TXT, Markdown, HTML, DOCX, ODT, RTF, and clipboard text."` | View | Version/build info | Same | Same | 08 |
| F40 | Privacy policy link | Settings → About | `"Privacy policy"`; failure toast `"Could not open the privacy policy"` | Tap | Opens policy URL via browser | Same | Same | 08 |
| F41 | Ad privacy options | Settings → About (only if `privacyOptionsRequired`) | `"Ad privacy options"` | Tap | UMP privacy-options form; absent in ad-free builds | Same | Same | 08 (base flavor only) |
| F42 | Privacy summary dialog | Settings → About | Title `"Privacy"`; full local-storage/ads/overlay/capture text; `"Close"` | Tap / dismiss | Informational | Same | Same | — (dialog; prior matrix) |
| F43 | Licenses dialog | Settings → About | Title `"Licenses"`; Apache-2.0 / Google SDK terms text; `"Close"` | Tap / dismiss | Informational | Same | Same | — (dialog; prior matrix) |
| F44 | Storage footer notice | Settings bottom | `"Teleprompter keeps scripts in app-private storage on this device. Scripts stay local; ads are served by Google AdMob in the library and settings."` | View | Informational | Same | Same | 08 |
| F45 | Banner ad (Settings) | Settings bottom | Same labels as F16 | Passive | 60dp banner, width ≤728dp; disabled during backup/restore | Same | Same 2D banner | — (ad-free build) |
| F46 | Settings responsive/wheel | Settings | No labels | Wheel/trackpad scroll | `wheelScroll` modifier added post-compat for non-lazy column | **Yes — wheel works** | N-A (unverified input) | 08 (layout visible) |

### D. Stage (route `stage`)

| ID | Feature | Screen/route | Exact UI label(s) | User action | Expected behavior | Desktop | XR | Slot |
|---|---|---|---|---|---|---|---|---|
| F47 | Stage header readout | Stage chrome | Script title; `"${WPM} WPM · ${progress}% · ${remaining} left"` | View | Chrome cap 1100dp → **1920dp at ≥1280dp** | 1920dp cap | 1920dp cap | 03 |
| F48 | XR focus-stage chrome notice | Stage top chrome | `"XR focus stage · system overlay / PiP unavailable"` | View | XR-only line | N-A | **Yes** | 06 (XR) |
| F49 | Lock / Exit | Stage chrome | `"Lock"`, `"Exit"` | Tap | Lock hides chrome & blocks gestures; Exit → save + eligible interstitial | Same | Same (interstitial suppressed) | 03, 06 |
| F50 | Stage gestures | Stage surface | No labels | Tap toggles chrome; long-press unlocks; vertical drag while paused scrubs with 5500px/s² fling | Manual scrub alternative to keyboard/wheel | Same | N-A (no verified gesture/controller input) | 03 |
| F51 | Mouse-wheel scrubbing | Stage surface | No labels | Wheel/trackpad while unlocked & paused | `onWheelDelta` → `scrollByPixels(delta)`; mirrors drag-scrub (compat) | **Yes** | N-A (unverified) | — (input invisible) |
| F52 | Position scrubber | Stage panel | `"Position"`, `"${elapsed} / ${total}"` | Drag slider | Seek; pauses during scrub, resumes after; 150ms eased thumb | Same | Same | 03 |
| F53 | Transport | Stage panel | `"Play"` → `"Pause"`; `"Cancel"` (countdown); `"Replay"` (end) | Tap | Countdown cancel / play / pause / replay | Same | Same | 03 |
| F54 | Seek / restart buttons | Stage panel | `"−5s"`, `"+5s"`, `"Restart"` | Tap | ±5s seek; restart to top (does not auto-play) | Same | Same | 03 |
| F55 | Tabs | Stage panel | `"Playback"`, `"Text"`, `"Look"`, `"Window"` | Tap | Switch panel; scroll reset; `wheelScroll` on content | Same | Same | 03/04/05/06 |
| F56 | Speed control | Playback | `"Speed"`, `"${n} WPM"`, `"${px/s} px/s · ${total} total"` | Slider / − / + / type / long-press reset | 40–260, step 5; haptics | Same | Same | 03 |
| F57 | Presets | Playback | `"Presets"`; `"100"`, `"120"`, `"140"`, `"160"`, `"180"`, `"220"` | Tap | Sets exact WPM | Same | Same | 03 |
| F58 | Countdown choice | Playback | `"Countdown"`: `"Off"`, `"3s"`, `"5s"` | Tap chip | Countdown before autoscroll | Same | Same | 03 |
| F59 | Loop at end | Playback | `"Loop at end"` | Toggle | Wraps to top instead of end card | Same | Same | 03 |
| F60 | Keep screen awake | Playback / Window | `"Keep screen awake"` | Toggle | `FLAG_KEEP_SCREEN_ON` | Same | Same | 03, 06 |
| F61 | Text size | Text | `"Text size"`, `"${n} sp"` (18–100, step 2, default 46) | Slider / − / + / type / reset | Live resize; XR ceiling raised to 140sp effective | Same | **1.25× / ≤140sp** | 04 |
| F62 | Line spacing | Text | `"Line spacing"`, `"%.2f×"` (1.00–2.00, step 0.05) | Slider / − / + / type / reset | Live spacing | Same | Same | 04 |
| F63 | Side margins | Text | `"Side margins"`, `"${n} dp"` (8–80, step 2) | Slider / − / + / type / reset | Live margins | Same | Same | 04 |
| F64 | Font chips | Text | `"Font"`: `"Sans"`, `"Serif"`, `"Mono"`, `"Light"`, `"Medium"`, `"Condensed"`, `"Smallcaps"`, `"Serif Med"`, `"Cursive"`, `"Casual"` | Tap chip | Applies typeface live | Same | Same | 04 |
| F65 | Custom font add/remove | Text | `"+ Add font"`; cd `"Remove font $name"` | Tap / SAF TTF-OTF | Stored in `filesDir/fonts`; missing font → sans-serif fallback | Same | Same | 04 (chip only if seeded) |
| F66 | Weight | Text | `"Weight"`: `"Regular"`, `"Medium"`, `"Bold"` | Tap chip | Applies weight live | Same | Same | 04 |
| F67 | Alignment | Text | `"Alignment"`: `"Center"`, `"Left"`, `"Right"` | Tap chip | Physical alignment (RTL-safe) | Same | Same | 04 |
| F68 | Text color presets | Look | `"Text color"`: `"Warm"`, `"White"`, `"Amber"`, `"Mint"`, `"Ink"`, `"Custom"` | Tap swatch | Unreadable combos filtered | Same | Same; manual colors are primary path | 05 |
| F69 | Background presets | Look | `"Background"`: `"Black"`, `"Charcoal"`, `"Navy"`, `"Forest"`, `"Paper"`, `"Custom"` | Tap swatch | Preset fill; custom allowed | Same | Same | 05 |
| F70 | Custom colour dialog | Look | `"Text colour"` / `"Background colour"`, `"#RRGGBB"`, `"HUE"`, `"SATURATION"`, `"VALUE"`, `"PRESETS"`, `"Done"` | Drag sliders / tap swatch / Done | Live HSV color; dialog tracked by focus guard | Same | Same | — (dialog; prior matrix) |
| F71 | Focus line | Look | `"Focus line"`, `"${n}%"` (20–80, default 30) | Slider / − / + / type / reset | Moves fully-opaque reading band | Same | Same | 05, 03 |
| F72 | Edge fade | Look | `"Edge fade"`, `"${n}%"` (default 72) | Slider / − / + / type / reset | Gradient fade above/below focus band | Same | Same | 05, 03 |
| F73 | Mirror modes | Look | `"Mirror ↔"`, `"Mirror ↕"` | Toggle button | Horizontal / vertical text mirroring | Same | Same | 05 (toggle; prior matrix for visible mirror) |
| F74 | Stage adaptive contrast | Look | `"Adaptive contrast"` | Toggle switch | Samples screen ~1/s **only** while overlay projection active | Same (projection unverified) | Toggle visible but no capture path | 05 |
| F75 | PiP entry / fallback notice | Window | `"Picture-in-picture"` **or** `"Picture-in-picture is not available here; the full-screen stage still works."` | Tap / view | PiP entry; failure toast `"Picture-in-picture could not be started"` | **Notice — feature flag absent** | **Notice — `!isXr` gate** | 06 (desktop/XR fallback), 08 (phone PiP) |
| F76 | Overlay start-stop / XR notice | Window | `"Transparent overlay"` / `"Stop overlay"` **or** `"XR focus stage: system overlays are not available. Use the full-screen stage and the manual colours on the Look tab."` | Tap / view | Starts overlay flow; XR blocks it | Button (permission-dependent) | **Notice only** | 06, 07 |
| F77 | Window context text | Window | XR paragraph; `"Overlay is live. Open your camera app; touches pass through the script."`; `"Overlay keeps the script above another app. Picture-in-picture is not available on this device."`; `"…is the fallback when overlays are blocked."` | View | Explains current mode/fallback | PiP-absent variant | XR variant | 06 |
| F78 | Reset position | Window | `"Reset position"` | Tap | Restarts from top and unlocks | Same | Same | 06 |
| F79 | Exit stage | Window | `"Exit stage"` | Tap | Exit with ad eligibility check | Same (no interstitial) | Same (no interstitial) | 06 |
| F80 | Overlay area editor | Window | `"OVERLAY AREA"`; `"Choose where the script floats. Drag the box to move it; drag a corner to resize. Changes apply live to a running overlay."`; `"Full"`, `"Top"`, `"Bottom"`, `"Center"`, `"Reset"` | Drag box/corners; tap presets | Normalized area, min 20%; live-updates overlay; large-area move ignored so panel stays scrollable | Same | Same preview; overlay not started | 07 (live handles), 06 (editor) |
| F81 | Numeric value dialog | Any scrub control | `"Set $label"`, `"Set"`, `"Cancel"`; `%` suffix for percent | Tap value → type | Quantized/clamped value; long-press value resets; focus guard suppresses keys | Same | Same | — (dialog; prior matrix) |
| F82 | Countdown overlay | Stage | Big yellow digit; `"Tap to cancel"` | Tap / `"Cancel"` | Cancel leaves paused at top | Same | Same | — (03 is already playing) |
| F83 | End-of-script card | Stage | `"End of script"`, `"Finished in ${total}."`, `"Replay"`, `"Exit"` | Tap | Replay or exit when loop off/unlocked | Same | Same | — (prior matrix) |
| F84 | Locked badge | Stage | `"Locked · hold anywhere to unlock"`; cd `"Locked. Long press anywhere to unlock."`; action `"Unlock"` | Long-press / `L` | Unlocks chrome and gestures | Same | Same | — (prior matrix) |
| F85 | Panel resize grips | Stage | 3-dash visual grips (no label) | Drag | Bottom panel 0.35–0.92; side panel 240–560dp; negative-width clamp added post-compat | Same, clamped | Same | — (prior matrix) |
| F86 | Stage wide layout / text caps | Stage | No labels | View | Chrome 1920dp at ≥1280dp; text cap 1000dp → **1920dp (≥1280dp) / 2400dp on XR** | 1920dp | **2400dp + 1.25× font** | 03–06 |

### E. Modes, system, and platform features

| ID | Feature | Screen/route | Exact UI label(s) | User action | Expected behavior | Desktop | XR | Slot |
|---|---|---|---|---|---|---|---|---|
| F87 | PiP compact presentation | PiP window | No chrome; title omitted | System PiP entry | Font ×0.34 clamped 12–24sp, 10dp padding, 2000dp max width | **N-A — PiP absent** | **N-A — blocked** | 08 (phone/tablets) |
| F88 | PiP remote actions | PiP window | `"Play"`/`"Pause"` (cd `"Play or pause the teleprompter"`), `"Restart"` (cd `"Restart from the beginning"`), `"Resize"` (cd `"Cycle picture-in-picture size and shape"`) | Tap action | Transport + aspect cycle | N-A | N-A | 08 (phone) |
| F89 | PiP aspect cycling | PiP window | No labels | `"Resize"` action / double-tap / debug adb hook | 9:16 → 3:4 → 1:1 → 4:3 → 16:9; seamless resize off | N-A | N-A | 08 (phone, one aspect) |
| F90 | Overlay-permission disclosure | Dialog from Settings/Window | `"Draw over other apps"`; body ending `"If this device does not offer that permission, keep the full-screen stage running instead — no system overlay is required."`; `"Continue"`, `"Not now"` | Tap | Opens `ACTION_MANAGE_OVERLAY_PERMISSION`; failure toast `"Could not open the overlay permission settings"` | Shown (may be unavailable on ChromeOS) | Never shown | — (prior matrix) |
| F91 | Screen-capture disclosure | Dialog on overlay start | `"Screen capture for adaptive contrast"`; `"Continue"`, `"Use manual colors"` | Tap | Launches MediaProjection consent; no consent surface → `"Screen capture is unavailable here; using manual colors"`; denial → `"Screen capture denied; using manual high-contrast colors"` | Reachable but not exercised | Never shown | — (prior matrix) |
| F92 | Notification-denied notice | Overlay start (API 33+) | `"Notifications are off; keep Teleprompter open and use its stage controls to pause, seek or stop the overlay"` | System permission result | Overlay still starts; clearer explanation added by compat | Same | N-A | — (toast) |
| F93 | Floating script layer | Overlay window | Status chip `"${n} WPM"` (1.5s); hint `"Drag inside to move · corners to resize"` | Passive (touch-through) | Mirrors stage rendering, clipped to `OverlayArea`; `FLAG_KEEP_SCREEN_ON`; cutout NEVER | Same | **No system overlay** | 07 |
| F94 | Overlay expanded control bar | Overlay control window | `"⋮⋮"`, `"Play"`/`"Pause"`, `"Restart"`, `"−"`, `"+"`, `"Area"`, `"Studio"`, `"Stop"`, `"AUTO"` chip | Tap; drag handle | Play/pause, restart, ±10 WPM, area, return to app, stop; 5s auto-collapse | Same; buttons now key-focusable | N-A | 07 |
| F95 | Overlay compact bar | Overlay control window | `"▶"`/`"⏸"`, `"↺"`, `"−"`, `"+"`, `"Area"`, `"S"`, `"■"` | Tap | Shorter-side <430dp only; tablets/desktop keep expanded bar | **No** — shorter side 1080dp ≥430dp | N-A | 07 (phone) |
| F96 | Collapsed `"TP"` square | Overlay control window | `"TP"`; cd `"Expand teleprompter controls (keyboard: Enter or D-pad centre)"` | Tap / drag | Auto-collapse after 5s; snaps to nearest edge after 1.6s; suppressed during area adjust | Same | N-A | — (07 shows expanded) |
| F97 | Overlay area-adjust mode | Overlay script window | `"Area"` → `"Done"`; toasts `"Drag the area to move it; drag a corner to resize"`, `"Overlay area saved"`; on-canvas hint | Drag inside/corners | Pauses playback, dims outside, 4 magenta/paper handles, min 20%, persists live | Same | N-A (no overlay) | 07 |
| F98 | FGS notification + actions | Notification shade | Channel `"Floating teleprompter"`; `"Teleprompter overlay active"` / `"Screen capture active — adaptive contrast"`; texts; `"Play/pause"`, `"Stop capture"`, `"Stop"` | Tap body/actions | Ongoing notification; capture state adds Stop capture and `mediaProjection` FGS type | Same | N-A | — (prior matrix) |
| F99 | Stop capture | Notification / projection callback | `"Stop capture"` | Tap | Releases projection, demotes FGS, keeps overlay with manual colors | Same (unverified) | N-A | — (prior matrix) |
| F100 | MediaSession transport | System/media controllers | No labels (actions PLAY/PAUSE/STOP/SKIP/FF/RW) | Headset/BT/media keys | Active only on stage; ±5s skip, ±15s FF/RW | Same | Same (unverified) | — (system) |
| F101 | Hardware keyboard shortcuts | Stage | No labels | Space/Enter/D-pad-A/media keys → play-pause; Left/Right → ±5s; Up/Down → ±5 WPM; PageUp/Down → ±2sp; `R` restart; `M` mirror; `L` lock; media stop → pause | **Suppressed while a dialog or text field has focus (compat fix)** | **Yes — primary input** | N-A (no verified key delivery) | — (input invisible) |
| F102 | Dialog-focus suppression | Global (compat) | No labels | Typing while dialog open | `DialogFocusTracker` + `hasTextInputFocus()` stop shortcut interception; keys reach focused field | **Yes — core desktop fix** | N-A (unverified) | — (input invisible) |
| F103 | XR overlay-blocked toast | Global (compat) | `"System overlays are not available on XR; use the in-app focus stage"` | Attempt overlay start | Blocks every overlay start path incl. projection callback; shows in-app stage instead | N-A | **Yes** | 06/08 (XR notice equivalent) |
| F104 | Non-default-display fallback | Overlay / projection | `"Adaptive contrast uses the main display; using manual colors here"` | Start overlay on secondary display | Projection released; manual high-contrast colors used | Same (secondary monitors) | N-A | — (toast) |
| F105 | Secondary-display support | Overlay / Studio | No labels | Target a display via `EXTRA_DISPLAY_ID`; `"Studio"` reopens app there | `createDisplayContext`; missing display → `"The requested display is unavailable"`; removed display → `stopSelf()` | **Yes** | N-A (XR panels ≠ phone display IDs) | — (no slot) |
| F106 | Internal command receiver | `PrompterCommandReceiver` (nonexported) | No labels | In-app broadcasts: TOGGLE_PLAY, RESTART, SPEED_UP/DOWN (±10), CYCLE_PIP_SIZE | Silent state changes; debug-only exported PiP receiver in debug builds | Same | Same | — (system-internal) |
| F107 | Interstitial ad on Stage exit | Stage → Library | Google ad UI (no app label) | Tap top-bar/end-card `"Exit"` | ≥2 exits and ≥60s gate; never on Back/PiP/overlay/lock; `onFinished()` always navigates | **Suppressed (`allowInterstitialAds=false`)** | **Suppressed** | — (ad-free build) |
| F108 | Ad placeholder states | Library / Settings | `"ADVERTISEMENT"`, `"Loading advertisement…"`, `"Advertisement unavailable"`, `"Ad paused while this screen finishes saving"` | Passive | Shown only in `base` non-AD_FREE builds; `agent*` flavors render nothing | Same | Same | — (ad-free build) |
| F109 | UMP consent / ad privacy | Startup / Settings | Google UMP form (SDK-owned strings); `"Ad privacy options"` | Consent form / Settings tap | `gather()` before `MobileAds.initialize`; failure leaves ads unrequested and allows retry | Same | Same (2D form) | — (ad-free build) |
| F110 | RTL + word-safe wrap | Stage / overlay | `"Alignment"`: `"Center"`, `"Left"`, `"Right"` | View | `supportsRtl=true`; physical-right alignment; `WordWrap` real newlines, hyphen/code-point safe bidi | Same | Same | 03/04 (RTL script seed) |
| F111 | Form-factor detection snapshot | Global (compat) | Manifests only via notices above | Automatic | Runtime `PackageManager.hasSystemFeature` for `type.pc`, XR spatial/OpenXR, PiP; no required XR feature added; drives F36/F48/F75/F76/F103/F107 | `isDesktop=true` | `isXr=true` | 06, 08 |
| F112 | WindowMetrics breakpoints | Global layout (compat) | No labels | Window resize / multi-window | `LocalWindowInfo.containerSize` now drives all width/height helpers; raised caps at ≥1280dp | **Yes — follows window resize** | **Yes — follows panel resize** | 01–08 (layout) |

---

## 2. Coverage matrix (feature ID × device class)

`YES` = feature usable/present on that class; `NO` = explicitly absent or unavailable; `N-A` = not applicable (no input hardware / no such surface / not reached). A one-line reason is given for every **NO**.

| ID | Phone | 7-inch | 10-inch | Desktop | XR |
|---|---|---|---|---|---|
| F01 | YES | YES | YES | YES | YES |
| F02 | YES | YES | YES | YES | YES |
| F03 | YES | YES | YES | YES | YES |
| F04 | YES | YES | YES | YES | YES |
| F05 | YES | YES | YES | YES | YES |
| F06 | YES | YES | YES | YES | YES |
| F07 | YES | YES | YES | YES | YES |
| F08 | YES | YES | YES | YES | YES |
| F09 | YES | YES | YES | YES | YES |
| F10 | YES | YES | YES | YES | YES |
| F11 | YES | YES | YES | YES | YES |
| F12 | YES | YES | YES | YES | YES |
| F13 | YES | YES | YES | YES | YES |
| F14 | YES | YES | YES | YES | YES |
| F15 | YES | YES | YES | YES | YES |
| F16 | YES | YES | YES | YES | YES |
| F17 | YES | NO — short-landscape rail only triggers below 480dp height; 720×1280dp never qualifies | NO — 1080×1920dp never qualifies as short-landscape | NO — 1080dp height cannot be <480dp | NO — 800dp panel height is not short-landscape |
| F18 | YES | YES | YES | YES | YES |
| F19 | YES | YES | YES | YES | YES |
| F20 | YES | YES | YES | YES | YES |
| F21 | YES | YES | YES | YES | YES |
| F22 | YES | YES | YES | YES | YES |
| F23 | YES | YES | YES | YES | YES |
| F24 | YES | YES | YES | YES | YES |
| F25 | YES | NO — 720dp < 900dp wide breakpoint; find panel is toggled in single column | YES | YES | YES |
| F26 | NO — 360dp < 900dp; statistics are hidden | NO — 720dp < 900dp | YES | YES | YES |
| F27 | YES | YES | YES | YES | YES |
| F28 | YES | YES | YES | YES | YES |
| F29 | YES | YES | YES | YES | YES |
| F30 | YES | YES | YES | YES | YES |
| F31 | YES | YES | YES | YES | YES |
| F32 | YES | YES | YES | YES | YES |
| F33 | YES | YES | YES | YES | YES |
| F34 | YES | YES | YES | YES | YES |
| F35 | YES | YES | YES | YES (conditional on SYSTEM_ALERT_WINDOW grant; desktop report force-granted it) | NO — `showOverlayEntry=false` on XR; replaced by F36 |
| F36 | N-A | N-A | N-A | N-A | YES |
| F37 | YES | YES | YES | YES | YES |
| F38 | YES | YES | YES | YES | YES |
| F39 | YES | YES | YES | YES | YES |
| F40 | YES | YES | YES | YES | YES |
| F41 | YES | YES | YES | YES | YES |
| F42 | YES | YES | YES | YES | YES |
| F43 | YES | YES | YES | YES | YES |
| F44 | YES | YES | YES | YES | YES |
| F45 | YES | YES | YES | YES | YES |
| F46 | N-A — no mouse/trackpad | N-A — no mouse/trackpad | N-A — no mouse/trackpad | YES | N-A — no verified mouse/trackpad on XR hardware |
| F47 | YES | YES | YES | YES | YES |
| F48 | N-A | N-A | N-A | N-A | YES |
| F49 | YES | YES | YES | YES | YES |
| F50 | YES | YES | YES | YES | N-A — no verified XR gesture/controller path |
| F51 | N-A — no wheel input | N-A — no wheel input | N-A — no wheel input | YES | N-A — wheel input on XR 2D panel unverified |
| F52 | YES | YES | YES | YES | YES |
| F53 | YES | YES | YES | YES | YES |
| F54 | YES | YES | YES | YES | YES |
| F55 | YES | YES | YES | YES | YES |
| F56 | YES | YES | YES | YES | YES |
| F57 | YES | YES | YES | YES | YES |
| F58 | YES | YES | YES | YES | YES |
| F59 | YES | YES | YES | YES | YES |
| F60 | YES | YES | YES | YES | YES |
| F61 | YES | YES | YES | YES | YES (1.25× / 140sp ceiling) |
| F62 | YES | YES | YES | YES | YES |
| F63 | YES | YES | YES | YES | YES |
| F64 | YES | YES | YES | YES | YES |
| F65 | YES | YES | YES | YES | YES |
| F66 | YES | YES | YES | YES | YES |
| F67 | YES | YES | YES | YES | YES |
| F68 | YES | YES | YES | YES | YES |
| F69 | YES | YES | YES | YES | YES |
| F70 | YES | YES | YES | YES | YES |
| F71 | YES | YES | YES | YES | YES |
| F72 | YES | YES | YES | YES | YES |
| F73 | YES | YES | YES | YES | YES |
| F74 | YES | YES | YES | YES | N-A — projection path disabled with overlay; manual colors usable |
| F75 | YES | YES | YES | NO — `FEATURE_PICTURE_IN_PICTURE=false` on desktop image; notice shown | NO — `showPictureInPictureEntry = !isXr && …` |
| F76 | YES | YES | YES | YES (permission conditional) | NO — XR overlay entry gated off; notice shown |
| F77 | YES | YES | YES | YES | YES |
| F78 | YES | YES | YES | YES | YES |
| F79 | YES | YES | YES | YES | YES |
| F80 | YES | YES | YES | YES | YES (preview only; no live overlay) |
| F81 | YES | YES | YES | YES | YES |
| F82 | YES | YES | YES | YES | YES |
| F83 | YES | YES | YES | YES | YES |
| F84 | YES | YES | YES | YES | YES |
| F85 | YES | YES | YES | YES | YES |
| F86 | NO — 360dp keeps 1000dp cap and 1100dp chrome | NO — 720dp keeps 1000dp cap | NO — 1080dp <1280dp raised-cap threshold | YES | YES |
| F87 | YES | YES | YES | NO — PiP unavailable on desktop image | NO — PiP explicitly unsupported on XR |
| F88 | YES | YES | YES | NO — no PiP window/actions on desktop | NO — no PiP window on XR |
| F89 | YES | YES | YES | NO — no PiP to resize on desktop | NO — no PiP to resize on XR |
| F90 | YES | YES | YES | YES (may not be offered by ChromeOS build) | NO — overlay flow unreachable on XR |
| F91 | YES | YES | YES | YES (not exercised; manual colors chosen) | NO — projection/overlay flow unreachable on XR |
| F92 | YES | YES | YES | YES | N-A |
| F93 | YES | YES | YES | YES (adb force-granted in verification) | NO — no cross-app overlay surface on XR |
| F94 | YES | YES | YES | YES | NO — control window never created on XR |
| F95 | YES | NO — shorter side 720dp ≥430dp keeps expanded bar | NO — shorter side 1080dp ≥430dp | NO — shorter side 1080dp ≥430dp | N-A |
| F96 | YES | YES | YES | YES | NO — no overlay bar on XR |
| F97 | YES | YES | YES | YES | NO — no overlay to adjust on XR |
| F98 | YES | YES | YES | YES | NO — FGS overlay never starts on XR |
| F99 | YES | YES | YES | YES (unverified) | NO — no projection on XR |
| F100 | YES | YES | YES | YES | YES |
| F101 | N-A — no physical keyboard normally | N-A — no physical keyboard normally | N-A — no physical keyboard normally | YES | NO — no verified key delivery to XR 2D panel |
| F102 | N-A — no keyboard focus contention | N-A | N-A | YES | NO — no verified focus/dialog key behavior on XR |
| F103 | N-A | N-A | N-A | N-A | YES |
| F104 | N-A — single display | N-A | N-A | YES | N-A |
| F105 | N-A | N-A | N-A | YES | NO — XR logical panels do not map to phone display IDs |
| F106 | YES | YES | YES | YES | YES |
| F107 | YES | YES | YES | NO — `allowInterstitialAds=false` on desktop | NO — `allowInterstitialAds=false` on XR |
| F108 | YES | YES | YES | YES | YES |
| F109 | YES | YES | YES | YES | YES |
| F110 | YES | YES | YES | YES | YES |
| F111 | YES | YES | YES | YES | YES |
| F112 | YES | YES | YES | YES | YES |

**Flavor caveat:** F16, F45, F107, F108 and F109 are build-flavor/platform dependent. All 8 slots in every class are captured with ad-free `agentOne`; the coverage matrix describes **feature availability in the app**, not visibility in those specific screenshots.

---

## 3. Features that cannot be shown in the 8 slots per class

These are explicitly called out because the 8-slot set cannot represent them on every class. "Demonstrated instead" names the class/slot or the separate evidence set that carries the state.

| Feature(s) | Why it cannot fit the 8 slots | Demonstrated instead |
|---|---|---|
| F87–F89 PiP compact window, actions, aspect cycle; F75 PiP entry button | Desktop has no PiP feature flag; XR gates PiP off. Slot 06/08 on those classes must show the fallback notice/panel | **Phone** slot `08-settings-pip` (real PiP + actions); tablets where the feature is present |
| F93–F97 real cross-app overlay, expanded bar, area-adjust handles; F98/F99 notification | XR has no cross-app overlay surface; slot 07 there is only a labelled 2D-panel representation with the focus-stage notice. Desktop overlay needs `SYSTEM_ALERT_WINDOW` force-grant | **Phone / tablet / desktop** slot `07-overlay-camera-resize` (real overlay); desktop also `04-overlay-running.png` in `tp-compat/desktop/` |
| F91 MediaProjection consent + F74 adaptive contrast (AUTO chip/dark-on-bright) | Consent dialogs and live luminance switching are transient and neither slot 06 nor 07 can show both dialog + effect; desktop projection unverified; XR unreachable | Prior phone matrix states `projection-disclosure` / `overlay-adaptive` (`teleprompter-screenshots`), plus `COMPAT_IMPLEMENTATION.md` §B.8 |
| F90 overlay-permission disclosure; F91 capture disclosure | Modal dialogs would occlude the required slot UI; Play slots must show app UI, not permission prompts | Prior phone matrix `overlay-disclosure` / `projection-disclosure` |
| F96 collapsed `TP` square; F98 notification shade | Slot 07 requires the **expanded** bar with resize handles; notification shade is system UI, disallowed by the capture spec | Prior phone matrix `overlay-collapsed` / `notification` |
| F82 countdown digit; F83 end card; F84 locked badge; F73 visible mirrored text | Stage slot 03 must show active scrolling; these are alternate mutually exclusive stage states | Prior matrix `stage-countdown` / `stage-end` / `stage-locked` / `stage-mirror` (phone/tablet) |
| F70 custom HSV colour dialog; F81 numeric `Set …` dialog | Dialogs cover the Look/Text panel that slots 04/05 must show | Prior matrix custom-colour / value-dialog states |
| F26 statistics panel; F25 Find & Replace panel | Phone window is 360dp (<900dp) so the two-column editor cannot exist there | **10-inch / desktop / XR** slot `02-editor` (≥900dp two-column layout) |
| F05 sort dropdown open; F12 card overflow; F13 Delete+Undo; F15 empty states; F07/F08 import/paste toasts | Slot 01 requires the populated default library; these are transient/negative states | Prior matrix `library-sort`, `library-card-menu`, `library-delete-undo`, `library-empty`, `library-import`, `library-paste` (phone/tablet) |
| F27 share sheet; F28 export sheet | System sheets violate the "actual app UI only" rule | Prior matrix `editor-share` / `editor-export` |
| F16/F45/F108/F109 banners, ad placeholders, UMP form | All 8 slots use `AD_FREE=true` `agentOne`; banners are deliberately absent | `base` flavor evidence in `DESKTOP-COMPATIBILITY.md` §3 and prior `library-ads` / `settings-ads` |
| F85 panel-resize grips in active drag | Grips are visible but a drag gesture cannot be frozen into a static slot | Prior matrix `stage-panel-resize` |
| F51 wheel scrubbing; F101 keyboard shortcuts; F102 dialog-focus guard; F112 window-metric reflow | Pure input/layout behavior leaves no distinctive static evidence | Desktop slot 03/06 shows the layout those paths operate on; `COMPAT_IMPLEMENTATION.md` §A.3–A.4 and functional-test evidence |
| F104 secondary displays; F105 display removal; F106 command receiver; F100 MediaSession; F110 RTL bidi detail | No Play slot is allocated to multi-display/system-internal behavior; RTL needs seeded Arabic text | `DESKTOP-COMPATIBILITY.md` §3, `COMPAT_IMPLEMENTATION.md`, prior `stage-rtl` |
| F36/F48/F76/F103 XR focus-stage notices and fallback paragraphs | They *are* the required state for XR/desktop slots 06/08 — no separate slot needed | **XR / desktop** slots `06-stage-window` and `08-settings-pip` |

---

## 4. New XR/desktop-specific features added by the compatibility fixes

All items below are post-baseline additions from `COMPAT_IMPLEMENTATION.md`, verified in source.

| # | Feature / fix | Code location | Exact user-visible behavior | Slot |
|---|---|---|---|---|
| 1 | **Runtime form-factor detection** (`DeviceCapabilities`) | `formfactor/DeviceCapabilities.kt:16–81`; provided at `MainActivity.kt:121,132–135` | Detects `android.hardware.type.pc` (desktop), XR spatial/OpenXR, PiP feature; caches one snapshot. No required `<uses-feature>` was added, so installability on XR/desktop is preserved | 06, 08 (via notices) |
| 2 | **WindowMetrics-based breakpoints** (`rememberWindowWidthDp/HeightDp`) | `ui/Adaptive.kt:16–58` | Layout follows the actual window (multi-window, desktop resize, XR panel), not whole-device config; `COMPACT<600`, `MEDIUM<840`, `EXPANDED≥840`, short-landscape <480dp height | All |
| 3 | **Raised large-screen content caps at ≥1280dp** | Library 2560dp (`LibraryScreen.kt:130,269`); Editor 2240dp (`EditorScreen.kt:120–121,283`); Settings 1440dp (`SettingsScreen.kt:88–89,180`); Stage chrome 1920dp (`StageScreen.kt:125,267,330,372`) | No more narrow centred strip at 1920dp/1280dp | 01, 02, 03, 08 |
| 4 | **Wider / more legible XR stage text** | `prompter/PrompterStage.kt:49–51,67–75`; `StageScreen.kt:126–130,197–198` | `maxTextWidthDp` 1000 → 2400 on XR/large screens; `readableAtDistance=true` → font ×1.25 capped at 140sp | 03–06 (XR) |
| 5 | **Negative side-panel width clamp** | `StageScreen.kt:190` | A saved 560dp panel can no longer compute a negative stage width on narrow windows | 03–06 |
| 6 | **XR focus-stage chrome notice** | `StageScreen.kt:443–447` | `"XR focus stage · system overlay / PiP unavailable"` | 06 (XR) |
| 7 | **XR Window-tab fallback notices** | `StageScreen.kt:1199–1227,1236–1251` | `"Picture-in-picture is not available here; the full-screen stage still works."` + `"XR focus stage: system overlays are not available. Use the full-screen stage and the manual colours on the Look tab."` + XR context paragraph | 06 (XR/desktop) |
| 8 | **XR Settings overlay-card notice** | `SettingsScreen.kt:279–287` | Replaces permission/start/stop with the full XR fallback paragraph | 08 (XR) |
| 9 | **All overlay start paths gated on XR** | `MainActivity.kt:346,361–373,408–420,679–688` | `"System overlays are not available on XR; use the in-app focus stage"`; `PrompterOverlayService.start` never called on XR, including from projection callback | 06, 08 |
| 10 | **MediaProjection intent hardened** | `MainActivity.kt:516–532` | `createScreenCaptureIntent()` wrapped in `runCatching`; failure → `"Screen capture is unavailable here; using manual colors"` instead of a crash | 06, 07 |
| 11 | **Mouse wheel / trackpad scrolling** | `ui/WheelScroll.kt:19–43`; applied at `StageScreen.kt:236–241,644`, `SettingsScreen.kt:182`, `LibraryScreen.kt:284,294–295` | `pointerInput` + `PointerEventType.Scroll` (mouse only) because Compose BOM lacks `Modifier.onPointerEvent`; stage wheel scrubs while paused/unlocked; lazy grids scroll natively | 03/06/08 (layout), 01 (rail) |
| 12 | **Dialog / text-focus-aware keyboard handling** | `ui/DialogFocus.kt:12–36`; `MainActivity.kt:100,132–135,302,999–1015`; `StageScreen.kt:1336,1813` | `dispatchKeyEvent` skips stage shortcuts when a dialog is open, an `EditText` has focus, or the window lost focus — Space/Enter/typing reach the field | 03–06 (desktop keyboard UX) |
| 13 | **Keyboard-reachable overlay control bar** | `overlay/OverlayControlBar.kt:179–180,258–263,381–383,393–417` | Every button + the `TP` square gets an id, `isFocusable=true`, Enter/Numpad-Enter/D-pad-centre/Button-A/Space activation and `"(keyboard: Enter or D-pad centre)"` content descriptions; notification actions remain the reliable fallback because the control window stays `FLAG_NOT_FOCUSABLE` | 07 |
| 14 | **Clearer notification-denied explanation** | `MainActivity.kt:323` | `"Notifications are off; keep Teleprompter open and use its stage controls to pause, seek or stop the overlay"` | 07 (phone/desktop) |
| 15 | **Overlay permission disclosure fallback wording** | `MainActivity.kt:473–476` | Paragraph now says devices without "display over other apps" can keep the full-screen stage instead | 07 / prior matrix dialog |
| 16 | **PiP-unavailable replacement notice** | `StageScreen.kt:1193–1203,1238–1246` | PiP button replaced by explanation on unsupported devices; Window text gets a PiP-absent variant | 06 (desktop), 08 (phone PiP) |
| 17 | **Ads suppressed on XR/desktop** | `ads/InterstitialAds.kt:77–83` (gate `allowInterstitialAds`); `ads/BannerAdSlot.kt:98–104` (≤728dp) | No full-panel interstitials on XR/desktop; banners remain as ordinary 2D views, capped at 728dp | 01/08 (base flavor) |
| 18 | **Play distribution declarations** | `AndroidManifest.xml:13–25,53–58` | `touchscreen` + `multitouch` + `android.software.picture_in_picture` all `required="false"`; `<supports-screens>` all true; `configChanges` gains `density|fontScale|uiMode|keyboard|navigation`; `resizeableActivity="true"` | Not screenshot-visible; enables all classes |

**Explicit non-features / limitations carried forward:** the app remains a flat 2D panel on XR (no spatial panels, gaze, or controllers); no required XR feature or XR SDK dependency was added; real XR runtime behavior of overlay/PiP/projection/ads/input/layout remains **unverified** (no bootable XR emulator on this Linux host); mouse-wheel behavior was not exercised on physical hardware in the implementation phase; keyboard operation of the overlay bar depends on the window manager routing focus into a `FLAG_NOT_FOCUSABLE` window.

---

## 5. Platform-dependent features and exact graceful fallbacks

| Feature | Happy path | Exact graceful fallback (verbatim strings / behavior) |
|---|---|---|
| **Overlay permission** (`SYSTEM_ALERT_WINDOW`) | `"Draw over other apps"` disclosure → `"Continue"` → `Settings.ACTION_MANAGE_OVERLAY_PERMISSION`; resume re-checks `Settings.canDrawOverlays` | `"Not now"` cancels; settings-intent failure → `"Could not open the overlay permission settings"`; service start without grant → `"Overlay permission is required"` + `stopSelf()`. **XR** → `"System overlays are not available on XR; use the in-app focus stage"` and the whole UI is replaced by fallback paragraphs. **Desktop/ChromeOS** may not offer the permission; full-screen stage is the documented alternative (desktop verification needed an adb force-grant). |
| **Post notifications** (`POST_NOTIFICATIONS`, API 33+) | Request before overlay start; ongoing notification with Play/pause, Stop capture, Stop | Denied → overlay still starts; long toast `"Notifications are off; keep Teleprompter open and use its stage controls to pause, seek or stop the overlay"` |
| **PiP** | Window tab `"Picture-in-picture"`; compact stage + 3 `RemoteAction`s; aspect cycle 9:16→3:4→1:1→4:3→16:9 | Hidden/replaced by `"Picture-in-picture is not available here; the full-screen stage still works."` when `!showPictureInPictureEntry` (XR always, desktop feature flag false). Start failure → toast `"Picture-in-picture could not be started"`. `enterPictureInPictureMode`/params/resize wrapped in `runCatching`; resize ignored outside PiP; interstitials skipped in PiP. |
| **MediaProjection / adaptive contrast** | `"Screen capture for adaptive contrast"` → `"Continue"` → consent; sample ~1/s on `Display.DEFAULT_DISPLAY`; LIGHT (<0.43)/DARK (>0.57)/hysteresis; notification adds `"Stop capture"` and FGS type `mediaProjection` | `"Use manual colors"` → `adaptiveContrast=false`. Consent denied → `"Screen capture denied; using manual high-contrast colors"`. Capture intent throws → `"Screen capture is unavailable here; using manual colors"`. Non-default display → `"Adaptive contrast uses the main display; using manual colors here"`. Projection/ImageReader/VirtualDisplay failure → `"Adaptive contrast unavailable; using manual colors"` + FGS demotion to `specialUse`. Projection `onStop` → release + manual colors. **XR** → path unreachable; manual colors remain on Look tab. |
| **Ads / UMP** | `ConsentManager.gather()` → `MobileAds.initialize` → banners in Library/Settings (60s rotation) + interstitial on Stage exit (≥2 exits, ≥60s) | Consent info/form error → `started=false` retry, no ads requested; init failure → `"Advertisement unavailable"`; disabled slot → `"Loading advertisement…"` / `"Ad paused while this screen finishes saving"`. `AD_FREE` flavors: consent instantly ready, MobileAds never initialized, no banner/frame/label, interstitials no-op. **XR/desktop**: interstitials suppressed; banners kept but capped 728dp. |
| **Import / share / export** | TXT/MD/HTML/DOCX/ODT/RTF via picker, share intent, clipboard; Markdown prepends `# Title`; share uses EXTRA_TEXT ≤200KB then FileProvider | `"Could not open the selected file."`, `"Legacy .doc files are not supported. Save the file as .docx or .txt."`, `"PDF import is not available yet. Export the script as .txt or .docx."`, `"The selected file does not contain readable text."`, `"There was no text to import."`, `"The document has too many internal parts."`, `"The document is too large to import."`, `"The document is missing its readable text part."`, `"The selected file is too large to import."`; share-intent failures → `"The shared content did not include text."` / `"The opened item did not include a file."` / `"Could not import the shared content."`; export errors → `"Export failed: …"` |
| **Backup / restore** | ZIP to user-chosen URI; restore merges and skips exact copies | `"Could not open the selected backup file for writing."`, `"Could not open the selected backup file."`, `"Backup contains too many entries."`, `"Backup is too large."`, `"Backup entry is too large."` surfaced as `"Backup failed: …"` / `"Restore failed: …"`; limits 50MB / 2000 entries |
| **Custom fonts** | TTF/OTF imported into `filesDir/fonts`, applied live | Missing/unreadable font → `sans-serif` / `FontFamily.SansSerif`; unsafe names sanitized; long-press value resets defaults |
| **Secondary displays** | Overlay attaches to chosen `displayId`; `"Studio"` reopens the app there | Missing display → `"The requested display is unavailable"`; removed display → `stopSelf()`; Studio launch failure → launch on primary display. **XR** panels do not map to phone display IDs. |
| **DataStore / storage** | Persisted settings, atomic file writes, 30-day trash purge | Unreadable DataStore → `"DataStore unreadable; using defaults"` (log) + defaults (140 wpm, 46sp, adaptive on, sort UPDATED, area FULL); write failure → `"DataStore write failed"`; seed failure → `"Demo seed failed"` |

---

## Audit conclusion

The post-compatibility app exposes **112 distinct user-facing features/behaviors**. Phone and tablet behavior from the baseline is intact; the compatibility layer adds 18 form-factor/input/fallback changes (§4), removes or replaces PiP, overlay, interstitials and projection on XR/desktop via explicit notices (§5), and raises layout caps at ≥1280dp. All 112 features are mapped to the 8 Play slots or explicitly justified as unrepresentable in §3. The only class that cannot honestly supply genuine Play assets is **XR** (simulated 2D panel only; 8:5, ≥1920×1200 required) — see `XR-COMPATIBILITY.md` §6.
