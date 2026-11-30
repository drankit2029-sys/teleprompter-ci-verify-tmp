# Teleprompter — Authoritative Feature Inventory (v2.0 / v2.1)

Source: direct audit of `app/build.gradle`, `app/src/main/AndroidManifest.xml`,
`app/src/debug/AndroidManifest.xml`, `app/proguard-rules.pro`, `app/src/*/res/**`,
and all 53 Kotlin files in `app/src/main` and `app/src/debug` on branch
`next-major-release`.

---

## 0. App, Flavors, Build, Manifest & Startup

- **Package / Version (`app/build.gradle`)**:
  - `applicationId`: `com.accessoryTools.teleprompter`
  - `versionCode`: `2`, `versionName`: `"2.0.0"`
  - `minSdk`: `28`, `targetSdk`: `37`, `compileSdk`: `37` (`compileSdkMinor = 1`),
    `buildToolsVersion = '37.0.0'`, Java 17, Compose + BuildConfig enabled.
- **Product Flavors (`flavorDimensions 'agent'`)**:
  - `base`: `AD_FREE = false` (ads enabled); only flavor with `release` enabled.
  - `agentOne` (`.agent1`, `"Teleprompter Agent1"`), `agentTwo` (`.agent2`,
    `"Teleprompter Agent2"`), `agentThree` (`.agent3`, `"Teleprompter Agent3"`),
    `agentFour` (`.agent4`, `"Teleprompter Agent4"`): `AD_FREE = true`, `release`
    variant disabled.
- **Build Types & Signing (`app/build.gradle`, `app/proguard-rules.pro`)**:
  - `debug`: Google official test AdMob IDs (`ca-app-pub-3940256099942544~3347511713`,
    banner `.../9214589741`, interstitial `.../1033173712`).
  - `release`: Reads `TELEPROMPTER_APP_ID`, `TELEPROMPTER_BANNER`,
    `TELEPROMPTER_INTERSTITIAL` env vars and `keystore.properties` (fails build
    if missing). `minifyEnabled true`, `shrinkResources true`; ProGuard keeps
    GMS Ads, UMP, and `androidx.work.impl.WorkDatabase_Impl.<init>()`.
- **Manifest (`app/src/main/AndroidManifest.xml`, `app/src/debug/AndroidManifest.xml`)**:
  - Permissions: `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`,
    `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`,
    `POST_NOTIFICATIONS`, `INTERNET`, `ACCESS_NETWORK_STATE`.
  - Optional features (`required="false"`): `android.hardware.touchscreen`,
    `android.hardware.touchscreen.multitouch`, `android.software.picture_in_picture`.
  - `<supports-screens>` all true (`small`, `normal`, `large`, `xlarge`,
    `resizeable`, `anyDensity`); `allowBackup="false"`, `supportsRtl="true"`,
    `networkSecurityConfig` (`cleartextTrafficPermitted="false"`).
  - `FileProvider` (`${applicationId}.fileprovider`, cache path `exports/`).
  - `androidx.startup.InitializationProvider` removes `androidx.work.WorkManagerInitializer`
    to prevent R8 startup crash from transitive WorkManager.
  - Activities: `MainActivity` (`exported="true"`, `singleTop`, `resizeableActivity="true"`,
    `supportsPictureInPicture="true"`, `adjustResize`, comprehensive `configChanges`),
    `.presentation.ExternalDisplayActivity` (`exported="false"`, `singleTop`, `resizeableActivity="true"`).
  - Service: `.overlay.PrompterOverlayService` (`exported="false"`,
    `foregroundServiceType="specialUse|mediaProjection"` with `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`).
  - Receivers: `.platform.PrompterCommandReceiver` (`exported="false"`),
    `.debug.PipDebugReceiver` (debug-only, `exported="true"`,
    action `com.accessoryTools.teleprompter.debug.CYCLE_PIP_SIZE`).
- **Startup (`TeleprompterApp.kt`)**:
  - Initializes `StageTypefaces`, `ScriptRepository`, `SettingsRepository`.
  - Hooks `PrompterSession` callbacks (`savePrompterSettings`, `saveOverlayArea`).
  - Clears `cacheDir/exports`, applies persisted settings & overlay area, and runs
    `scripts.seedDemoOnce("Demo script", PrompterSession.demoScript)`.
- **Visual Theme (`TeleprompterTheme.kt`)**:
  - Refined neo-brutalist palette: Paper `#FBF9EE`, White `#FFFDF7`,
    Yellow `#FFE033`, Ink `#161616`, MutedInk `#5C5C55`, SoftSurface `#F0EDDC`,
    SubtleBorder `#D6D2BE`, Danger `#D03030`.
  - Rounded corners (`6/8/12/14/18dp`), 2–3dp ink borders, 2–3dp offset ink shadows
    (dropdown menus use M3 elevation instead of offset shadow so text stays readable).

---

## 1. Navigation & Intents (`MainActivity.kt`)

- **Routes**: `library` (start), `editor/{scriptId}`, `settings`, `stage`
  (redirects to `library` if `PrompterSession.scriptId == null` after process death).
- **Extras**: `MainActivity.EXTRA_OPEN_PROMPTER = "open_prompter"` launches `stage`.
- **Incoming `ACTION_SEND` / `ACTION_VIEW`**:
  - MIME types: `text/plain`, `text/markdown`, `text/html`, `application/pdf`,
    `application/vnd.openxmlformats-officedocument.wordprocessingml.document`,
    `application/vnd.oasis.opendocument.text`, `application/rtf`,
    `application/octet-stream`.
  - `ACTION_SEND` handles `EXTRA_STREAM` / `clipData` URI or `EXTRA_TEXT`
    (`"Shared script"`; missing text toast: `"The shared content did not include text."`).
  - `ACTION_VIEW` handles `intent.data` (`"The opened item did not include a file."`).
  - Imports script and navigates to `editor/{id}`.
- **Stage Exit**:
  - Explicit **Exit** (`exitStage`): unlocks, pauses unless `overlayRunning`, saves
    stage settings + `lastPosition`, runs `InterstitialAds.maybeShow(activity)`,
    then pops to `library`.
  - System **Back** (`BackHandler`): saves settings/progress and pops **without** interstitial.

---

## 2. Library (`ui/library/LibraryScreen.kt`)

### 2.1 Header & Search
- Heading: **"Teleprompter"**; live-region subtitle: **"1 script on device"** or
  **"$count scripts on device"**; **"Settings, button"** icon (`NeoSquareIconButton`).
- On compact width (`<600dp`), header collapses (`AnimatedVisibility`) while search
  is focused or grid is scrolled past item 0 offset 64.
- `NeoSearchBar`: placeholder **"Search titles and scripts…"**,
  `contentDescription="Search scripts"`, clear icon **"Clear search"** when non-empty.
  Case-insensitive substring filter over title and content.

### 2.2 Creation Flow (FAB & Bottom Sheet)
- Standard layouts: bottom-right `NeoFab` **"New"** (or **"Working…"** with spinner
  when importing/pasting), `contentDescription="Create, paste, or import a script"`.
- Short-landscape left rail (`<480dp` height landscape): full-width **"New script"** button.
- Opens `ModalBottomSheet` **"Create script"** with 3 options:
  1. **"Blank script"** — *"Start writing in the editor with autosave"* -> creates
     `"Untitled script"` and opens editor.
  2. **"Paste from clipboard"** — *"Turn copied text into a ready-to-present script"*
     -> snackbar **"Pasted script from clipboard"** / **"Clipboard is empty"**.
  3. **"Import file"** — *"TXT, Markdown, HTML, DOCX, ODT, RTF, or PDF"* -> SAF
     `OpenMultipleDocuments`; snackbar **"Imported 1 script"** / **"Imported $count scripts"**
     or importer error / **"Could not import the selected file(s)."**.

### 2.3 Filter Strip, Folders, Tags & Sort (`LibraryScreen.kt`, `FolderTagDialogs.kt`, `ScriptFilter.kt`)
- `FilterChipStrip` (`stateDescription = "Selected" / "Not selected"`):
  - **"Favorites"**: persists `library_favorites_only` in DataStore.
  - **"Recent"**: keeps only scripts with `lastOpenedAt > 0`; enabling sets sort
    to **"Recently read"**; disabling/clearing reverts **"Recently read"** to
    **"Recently edited"**.
  - Folder dropdown pill: **"Folder"** (or **"Folder: <folder>"**) with
    **"All folders"**, existing folders, and **"New folder…"**.
  - Inline tag pills (first 3 tags as **"#<tag>"**) + overflow **"+N tags"**
    (or **"#<selected>"**) dropdown with **"All tags"** and all tags.
  - Sort dropdown pill (`library_sort_order` persisted): **"Recently edited"**
    (default), **"Title"**, **"Newest first"**, **"Recently read"**.
  - **"Clear"** pill (shown when any filter active): clears search, Favorites,
    Recent, folder, tag, and reverts `RECENT` sort to `UPDATED`.
- **Dialogs** (all set `TrackDialogOpen(true)` and 48dp button targets):
  - **"New folder"**: field **"Folder name"**, **"Assign script"** chips (first 8
    scripts), **"Create"** / **"Cancel"**.
  - **"Move to folder"**: shows **"Current folder: <name|none>"**, field
    **"Folder name (blank = no folder)"**, **"Existing folders"** chips, **"Save"**,
    **"Clear folder"**, **"Cancel"**.
  - **"Edit tags"**: **"Tags on this script"** removable chips (`contentDescription="Remove tag <tag>"`),
    field **"Add a tag"**, **"Add tag"** / **"Done"**.
- **Caps (`Script.kt`)**: folder max 80 chars, tag max 48 chars, max 12 tags per
  script (case-insensitive dedup, strips ISO control chars and `,`).

### 2.4 Script Cards & Empty States
- Card tap (`onClickLabel="Edit <title>"`) -> opens editor. Title fallback **"Untitled script"**.
- Metadata: **"{words} words · {duration} · {relative time}"**.
- Favorite toggle (`"Add to favorites"` / `"Remove from favorites"`).
- Overflow (`"More actions for <title>"`, compact vertical `DropdownMenu`):
  **"Move to folder"**, **"Edit tags"**, **"Duplicate"**, **"Share"**, **"Share PDF"**,
  **"Export PDF"**, divider + **"Delete"**.
- Preview: first 3 non-empty lines (2 lines max) or **"Empty draft — tap card to start writing"**.
- Metadata pills: folder pill (`<folder>`), up to 3 `"#<tag>"` pills + `"+N"`.
- Primary card button: **"Edit"** (when `words == 0`) or **"Present"** (marks opened,
  loads into `PrompterSession`, opens `stage`).
- **Duplicate**: `"{title} copy"`, resets `favorite=false`, `lastPosition=0f`, `lastOpenedAt=0L`.
- **Delete / Undo**: moves `.tpscript` to `files/trash` (30-day purge); snackbar
  **"Deleted {title}"** with **"Undo"**.
- **Empty / loading states**: spinner; **"No matching scripts"** (+ **"Clear filters"**);
  **"No scripts yet"** (+ **"New script"**, **"Import"**, **"Paste"**).

---

## 3. Editor, Bookmarks & Find/Replace (`ui/editor/EditorScreen.kt`)

- **Top Bar**: **"Back"**, heading **"EDIT SCRIPT"**, live-region save status
  **"Saved"** / **"Saving…"** / **"Save failed"**, **"Undo"** / **"Redo"**
  (100-entry / 2 MB history, debounced on word boundaries / 350ms), overflow
  (`"More script actions, including export and share"`): **"Find/replace"**,
  **"Share text"**, **"Share PDF"**, **"Move to folder"**, **"Edit tags"**,
  divider + **"Export MD"**, **"Export TXT"**, **"Export PDF"**.
- **Fields**:
  - Compact row: **"Folder: All"** / **"Folder: <folder>"**, up to 2 `#tag`s,
    **"Edit folder"** button.
  - **"Title"** single-line field (max 120 chars, fallback `"Untitled script"`).
  - **"Script"** multi-line `TextFieldState` (placeholder **"Write or paste your script here…"**,
    26sp line height, sentence caps, 600ms autosave debounce).
  - IME-aware caret scrolling (`caretClearanceScrollDelta`): keeps caret 64dp above
    soft keyboard and restores scroll when IME closes.
- **Bottom Bar**: `imePadding()` + `systemBarsPadding()`, save status +
  **"{words} words · {duration} at {wpm} wpm"**, **"Present"** button (spinner while saving).
- **Statistics (`>=900dp` wide layout)**: **"SCRIPT STATISTICS"** card with
  **"Words"**, **"Characters"**, **"Read time"**, **"Pace"**.
- **Bookmarks & Cues Card (`BOOKMARKS & CUES`)**:
  - Collapsed by default (remembered per script in session). **"Show"** / **"Hide"**
    toggle; summary **"{N} saved · Cues: {c} [· Pause Xs] [· Note N] [· Heading N] [· Bold N] [· none detected]"**
    + **"Add"** (`contentDescription="Add bookmark"`).
  - Expanded list (200dp max): empty **"No bookmarks yet — add one at the text cursor."**,
    rows with label, **"Character {offset}"**, **"Jump"** (moves cursor + focuses Script),
    **"Rename"**, **"Remove"**.
  - Dialogs: **"Add bookmark"** (`"Label"`, `"Add"` / `"Cancel"`) and **"Rename bookmark"**
    (`"Label"`, `"Save"` / `"Cancel"`).
  - **Anchored reconciliation**: 40-char anchor window (`20 before / 20 after`), max
    200 bookmarks, label max 60 chars; repo writes relocate or drop deleted anchors.
- **Find & Replace (`FIND AND REPLACE`)**:
  - Always visible on `>=900dp`, menu-toggled on narrow (auto-focuses **"Find"**).
  - Live-region **"{matchLabel} matches"** (`"999+"` cap), fields **"Find"**,
    **"Replace with"**, checkbox **"Match case"**, buttons **"Replace"**, **"Replace all"**.

---

## 4. Storage, Import, Export, Share, Backup & PDF

- **Storage (`ScriptRepository.kt`, `ScriptJson.kt`)**:
  - Atomic `.tpscript` JSON files in `files/scripts/<id>.tpscript`, **v5** schema
    (backward-compatible with v1–v4; malformed fields sanitized safely).
- **Import (`ScriptImporter.kt`, `DocumentText.kt`, `PdfText.kt`, `PdfTextMarker.kt`)**:
  - 25 MB size cap. Supports TXT/MD (BOM + UTF-8/Windows-1252), HTML, DOCX, ODT,
    RTF, and text-based **PDF** (Content streams: uncompressed, FlateDecode,
    ASCII85/ASCIIHex + `%TeleprompterText:1:` marker for lossless app PDF round-trips;
    8s / 4000-stream / 8MB-stream / 20MB-decoded caps). Legacy `.doc` rejected cleanly.
  - PDF failure messages: password-protected, no readable text (scanned), invalid PDF,
    too large, or timeout.
- **Export / Share (`ScriptSharing.kt`, `PdfExporter.kt`, `PdfPagination.kt`)**:
  - **Share text** (`EXTRA_TEXT` <= 200 KB UTF-8, else `.txt` via `FileProvider`).
  - **Export MD** (`{title}.md`, prepends `# Title`), **Export TXT** (`{title}.txt`),
    **Export PDF** / **Share PDF** (A4 595×842pt, title + `"Page N of M"` footer,
    RTL `BidiFormatter` support, `%TeleprompterText:1:` marker after `%%EOF`).
  - Snackbars: **"Script exported"**, **"PDF exported"**, **"Export failed: …"**.
- **Backup & Restore (`SettingsScreen.kt`, `ScriptRepository.kt`)**:
  - ZIP (`teleprompter-backup-yyyyMMdd-HHmm.zip`), caps 2000 entries / 5 MB per
    script / 50 MB total; skips exact copies, renames ID collisions as `"{title} (restored)"`.
  - Snackbars: **"Backed up 1 script"** / **"Backed up $count scripts"**,
    **"Restored 1 script"** / **"Restored $count scripts"**.

---

## 5. Stage, Playback, Cues, Gestures, Hardware Keys & MediaSession

### 5.1 Stage Surface, Transport & Chrome (`StageScreen.kt`, `PrompterStage.kt`, `PrompterSession.kt`)
- `Choreographer` frame-synced scrolling; `WordWrap` + `LineBreak.Simple` + `Hyphens.None`;
  offscreen `DstIn` focus gradient mask.
- **Top chrome**: title, **"{WPM} WPM  ·  {progress}%  ·  {remaining} left"**, optional XR line
  **"XR focus stage · system overlay / PiP unavailable"**, **"Lock"**, **"Exit"**.
- **Position scrubber**: **"Position"**, **"{elapsed} / {total}"**, `Slider` (150ms eased seek).
- **Transport**: **"Play"** / **"Pause"** / **"Cancel"** (countdown) / **"Replay"** (end),
  **"−5s"**, **"+5s"**, **"Restart"**.
- **Overlays**:
  - Countdown (40% scrim, yellow digit, **"Tap to cancel"**; only from top/end, not on loop).
  - Locked badge: **"Locked · hold anywhere to unlock"** (`L` key / long-press / a11y `"Unlock"`).
  - End overlay: **"End of script"**, **"Finished in {total}."**, **"Replay"** / **"Exit"**.

### 5.2 Cues (`Cue.kt`, `CueStyledText.kt`)
- `[pause]` (1s), `[PAUSE n]` (1–60s, case-insensitive) -> auto-pauses with yellow
  banner **"Paused — cue"**, **"{n}s"**, **"Play now"**.
- `[note] text` -> dimmed (`0.32f` alpha) or hidden via **"Hide note text"** on Cues tab.
- `# Heading` (`#`..`######` at line start) -> `1.22x` bold; `**bold**` -> bold.
- **Cues tab** (5th tab): **"BOOKMARKS"** (Jump), **"Hide note text"** switch,
  **"CUES"** (up to 40 rows + `"+N more cues"` + Jump, or `"No cues detected in this script."`).

### 5.3 Five Tabs & Shared `ScrubControl`
- Tabs: **"Playback"**, **"Text"**, **"Look"**, **"Window"**, **"Cues"**.
- `ScrubControl`: `−` / `+` buttons (`48dp`), slider, tap value opens **"Set {label}"**
  dialog (`"Set"` / `"Cancel"`), long-press resets default.
- **Playback**: Speed (**40–260 WPM**, step 5, default 140), Presets (**100/120/140/160/180/220**),
  Countdown (**Off | 3s | 5s**), **Loop at end**, **Keep screen awake**.
- **Text**: Text size (**18–100 sp**, step 2, default 46), Line spacing (**1.00–2.00×**,
  step 0.05, default 1.34), Side margins (**8–80 dp**, step 2, default 28),
  Fonts (10 built-in + custom TTF/OTF via **"+ Add font"** + remove `×`),
  Weight (**Regular | Medium | Bold**), Alignment (**Center | Left | Right**).
- **Look**:
  - **Display preset** (`DisplayPreset.kt`): **Studio**, **Outdoor**, **Beam splitter**,
    **Presentation** (editable starting points).
  - **Text color** (**Warm, White, Amber, Mint, Ink, Custom**) & **Background**
    (**Black, Charcoal, Navy, Forest, Paper, Custom**); unreadable pairs filtered.
  - **Focus line** (**20%–80%**, default 30%), **Edge fade** (**0%–100%**, default 72%),
    **Mirror ↔**, **Mirror ↕**, **Adaptive contrast** toggle, **Letter spacing**
    (**-0.05 to +0.20 em**, step 0.01, default 0.00), **Focus line** rule toggle,
    **Text outline** toggle, **Reading scrim** toggle (default on).
  - Custom color dialog: `#RRGGBB` preview, WCAG AA warning (<4.5:1), **HUE/SATURATION/VALUE**
    sliders, 8 `NeoSwatchColors` presets, **"Done"**.
- **Window**: **"Picture-in-picture"**, **"External display"**, **"Transparent overlay"** /
  **"Stop overlay"** (capability-gated on XR/non-PiP devices), **Keep screen awake**,
  **"Reset position"**, **"Exit stage"**, and **"OVERLAY AREA"** editor (**Full, Top,
  Bottom, Center, Reset**, draggable/resizable preview with a11y actions).

### 5.4 Gestures, Mouse Wheel, Hardware Keys & MediaSession (`MainActivity.kt`, `InputMappings.kt`)
- Stage drag (paused/unlocked) -> scrub + inertial fling (`5500 px/s²`).
- Mouse wheel (`WheelScroll.kt`) -> scrub stage while paused/unlocked; scrolls panels/settings/rail.
- Configurable **Tap on stage**: `Show/hide controls` (default), `Play/pause`, `Scrub by tap position`.
- Configurable **Volume keys**: `Speed` (default), `Seek`, `Off`.
- Configurable **Foot pedal / remote** (`BUTTON_A`, `MEDIA_PLAY_PAUSE`, `HEADSETHOOK`):
  `Play/pause` (default), `Seek forward`, `Speed up`.
- Other keys (guarded by `stageActive && !dialogOpen && !hasTextInputFocus()`, active while locked):
  Space/Enter/DPAD_CENTER toggle play; Left/Right/Media RW/FF ±5s; DPAD_UP/DOWN ±5 WPM;
  PageUp/Down ±2sp; `R`/Button B restart; `M` mirror; `L` lock; `MEDIA_STOP` pause.
- `MediaSession` (`"Teleprompter"`): play, pause, stop, next/prev (±5s), FF/RW (±15s).

---

## 6. PiP, Transparent Overlay & External Display

- **PiP (`MainActivity.kt`, `PrompterStage.kt`)**:
  - Compact text (`0.34x` clamped 12–24sp), actions **Play/Pause**, **Restart**,
    **Resize** (cycles `9:16 -> 3:4 -> 1:1 -> 4:3 -> 16:9`, seamless resize off).
- **Transparent Overlay (`PrompterOverlayService.kt`, `PrompterOverlayView.kt`, `OverlayControlBar.kt`)**:
  - Disclosures: **"Draw over other apps"**, Android 13+ notification permission,
    **"Screen capture for adaptive contrast"** (`Continue` / `Use manual colors`).
  - Two `TYPE_APPLICATION_OVERLAY` windows (`CUTOUT_MODE_NEVER`): full-screen
    touch-through script window (`FLAG_NOT_TOUCHABLE` except during Area adjust) +
    `WRAP_CONTENT` Neo-brutalist control dock (`FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`).
  - Control bar: top drag handle, compact 2-row grid (`<430dp`) or single-row
    (`>=430dp` + `"AUTO"` badge): **Play/Pause**, **Restart**, **Stop**, **−**,
    live **WPM readout**, **+**, **Area/Done**, **Studio**.
  - Idle collapse: **2000ms** (2200ms after drag) via 320ms GPU morph into **52dp**
    yellow **"TP"** pill with green playing dot and 2D spring-fling edge-snap physics.
  - Adaptive contrast: 256px virtual display, 700ms sampling, median luminance + hysteresis.
  - Notification (`"Floating teleprompter"`): **"Play/pause"**, **"Stop"**, plus
    **"Stop capture"** while MediaProjection is active.
  - Note: Overlay canvas renders `PrompterSession.script` via `StaticLayout` with
    outline/scrim/mirrors/alignment/margins/fonts, and does not currently apply
    stage cue markdown hiding (`[note]`/`#`/`**`), `letterSpacingEm`, or `textOutline` toggle.
- **External Display (`ExternalDisplayActivity.kt`, `PrompterPresentation.kt`, `ExternalDisplayDiscovery.kt`)**:
  - Discovers non-default `STATE_ON` presentation displays (HDMI/DP/WiFi/Virtual);
    presents controls-free `PrompterStage` on secondary display via `Presentation`
    with phone controller (**Play/Pause**, **Restart**, **Find display**, **Stop presenting**)
    and live disconnect handling.

---

## 7. Settings, Accessibility, Ads & Responsive Breakpoints

- **Settings (`SettingsScreen.kt`)**: 5 cards:
  1. **`READING DEFAULTS`**: Speed, Text size, Adaptive contrast, **Large text** (1.25x, max 2.5x total).
  2. **`DISPLAY & CONTROLS`**: Default display preset, Volume keys, Tap on stage, Foot pedal / remote.
  3. **`TRANSPARENT OVERLAY`**: Status + Start/Stop/Grant permission (or XR explanation).
  4. **`BACKUP AND RESTORE`**: Back up / Restore ZIP with progress spinners.
  5. **`ABOUT`**: Version, developer info, supported imports, **Privacy policy**,
     **Ad privacy options** (when UMP requires), **Privacy summary**, **Licenses**.
- **Accessibility (`A11y.kt`, `DialogFocus.kt`)**: 48dp touch targets, focus rings,
  traversal groups, headings, live regions, state descriptions, custom a11y actions,
  WCAG contrast checks (`4.5:1` / `3.0:1`), `TrackDialogOpen` shortcut guard.
- **Ads & Consent (`ads/*`)**: UMP consent before `MobileAds.initialize`; 60dp (40dp
  short-landscape) `"ADVERTISEMENT"` banner on Library/Settings only (60s rotation when
  resumed & idle); interstitial only on explicit Stage Exit (`>=2` exits & `>=60s`,
  disabled in `AD_FREE`, XR, desktop, PiP, overlay, lock).
- **Responsive Breakpoints (`Adaptive.kt`)**: Window-based (`LocalWindowInfo.current.containerSize`):
  compact (`<600dp`), medium (`600–839dp`), expanded (`>=840dp`), short-landscape
  (`<480dp` height landscape -> Library left rail), `>=900dp` two-column Editor,
  `>=1280dp` raised desktop/XR max widths, `DeviceCapabilities` XR/desktop/PiP gating.
