Teleprompter 2.0.0 — Source-Verified UX Flow
Package: com.accessoryTools.teleprompter · Version: 2.0.0 (versionCode 2) · Min/Target SDK: 28 / 37 · Architecture: Local-first Jetpack Compose Android app (single MainActivity, Compose NavHost).
1. Entry Points & Top-Level Navigation
The app opens directly into the Library with no account, login, or onboarding wizard. External share and open-with intents bypass the Library and land directly in the Editor.
Routes (MainActivity.kt)
Route
	Screen
	Entry Sources
	library (start destination)
	LibraryScreen
	Launcher (ACTION_MAIN), back from Editor/Settings, Stage exit or process-death recovery
	editor/{scriptId}
	EditorScreen
	Library New script, script card Edit / tap, or incoming ACTION_SEND / ACTION_VIEW intent
	stage
	StageScreen
	Library card Present, Editor Present, or overlay Studio / notification tap (EXTRA_OPEN_PROMPTER)
	settings
	SettingsScreen
	Library header Settings button
	External Intents (AndroidManifest.xml, MainActivity.kt:753–784)
* ACTION_SEND (plain text via EXTRA_TEXT): Creates a new local script from shared text and navigates straight to editor/{scriptId}.


* ACTION_SEND (EXTRA_STREAM) & ACTION_VIEW (content://): Imports a file in TXT, MD, HTML, PDF, DOCX, ODT, RTF, or .tpscript (application/octet-stream), saves it locally, and opens editor/{scriptId}.
Startup & Consent (MainActivity.kt:153–160)
1. On onCreate, ConsentManager.gather(this) runs Google UMP consent checks.


2. Once consent is ready (and !BuildConfig.AD_FREE), InterstitialAds.preload(this) preloads the Stage-exit interstitial.


3. A MediaSession is registered for Bluetooth/headset/media remote transport controls (MainActivity.kt:1177–1235).
2. Library Screen (LibraryScreen.kt)
Layout Modes (Adaptive.kt, LibraryScreen.kt:354–960)
* Phone portrait (width < 600 dp, non-short):


   * Collapsing top chrome (over 260 dp of scroll):


      1. Yellow TELEPROMPTER header banner with local script count and Settings icon button.


      2. Single-line Search field (hint ellipsizes) + square yellow + New script button (remains pinned at the top after collapse).


      3. Import and Paste buttons side by side.


      4. Folder dropdown chip (Folder: All) + Tag chips (All tags, 1 inline tag chip on compact width, +N tags dropdown when more exist, and Clear filters when any filter/search is active).


   * Scroll-driven collapse: Chrome height shrinks continuously in direct proportion to scroll offset over 260 dp with no snap threshold or timer, leaving only Search + New script pinned.


   * Inside the scrolling list: A compact strip with the Favorites toggle chip and Sort dropdown scrolls with the script cards.


* Short phone landscape (isShortLandscape, height < 480 dp): Fixed scrollable left control rail (Search, Favorites, Sort, Folder/Tags, Import, Paste) beside an adaptive card grid (minSize = 232 dp).


* Tablets / Foldables / Desktop / XR (width >= 600 dp): Fixed header, toolbar, and filter bar (no progressive collapse) above a multi-column adaptive card grid (up to 3 inline tag chips in the filter bar).


* Bottom ad slot: BannerAdSlot is docked at the bottom of the Library scaffold (LibraryScreen.kt:313).
Library Actions, Filters & Menus
* New script: Creates a blank draft (autosaved) and opens editor/{scriptId}.


* Import: Opens Android's multi-file document picker (TXT, MD, HTML, DOCX, ODT, RTF, PDF; legacy .doc is explicitly rejected with a guidance message). Shows result or error snackbar (Imported 1 script / Imported N scripts).


* Paste: Reads clipboard text into a new script and shows "Pasted script from clipboard" or "Clipboard is empty" snackbar.


* Search: Case-insensitive substring match across script title and content (ScriptFilter.kt:45–47).


* Favorites: Toggles favorites-only filtering (persisted).


* Sort (ScriptFilter.kt:50–54):


   * Updated (LibrarySort.UPDATED): Recently edited first (default).


   * Title (LibrarySort.TITLE): Alphabetical, case-insensitive.


   * Created (LibrarySort.CREATED): Newest created first.


   * Recently read (LibrarySort.RECENT): Last opened/presented first (`lastOpenedAt`), not last edited. Selecting the **Recent** filter switches to this sort automatically.


* Recent filter: Shows only scripts that have actually been opened or presented (`lastOpenedAt > 0`); composes with search, Favorites, Folder and Tags, and is cleared by **Clear**.


* Folder filter dropdown (LibraryScreen.kt:1539–1560): All, each existing folder name, and New folder… (opens NewFolderDialog).


* Script card elements (LibraryScreen.kt:1628–1888):


   * Title, favorite heart toggle, metadata (word count, estimated read time, relative date), folder label + up to 3 tag labels (+N indicator if more), 2-line preview, Present button, Edit button, and overflow (⋮) action sheet.


   * Card overflow menu (7 items): Move to folder → MoveToFolderDialog, Edit tags → EditTagsDialog, Duplicate, Share (plain text), Share PDF, Export PDF (SAF document creator + "PDF exported" snackbar), Delete (immediate removal with Undo snackbar).


* Empty states (EmptyLibrary): Distinguishes between an empty library (offers New script, Import, Paste) and an active filter/search with zero matches (offers Clear filters).
3. Editor Screen (EditorScreen.kt)
Layout & Bars
* Top bar (EditorTopBar): Back arrow (saves before navigating back), Undo, Redo, and overflow (⋮) action sheet.


* Overflow menu (8 items, EditorScreen.kt:746–753):


   1. Find/replace (toggles FindReplaceCard and focuses the Find field)


   2. Share text


   3. Share PDF


   4. Move to folder (MoveToFolderDialog)


   5. Edit tags (EditTagsDialog)


   6. Export MD (divider before)


   7. Export TXT


   8. Export PDF (Note: Script deletion is only available from the Library card overflow menu, not from the Editor.)


* Main editing area (EditorColumn):


   * Folder/tags summary row (Folder: <name or All> + tags) with an edit button that opens MoveToFolderDialog (EditorScreen.kt:470–471, 532–533).


   * Title and Script text fields with autosave and keyboard-adaptive bottom padding (WindowInsets.ime).


   * Wide-screen two-pane layout: On wide windows, StatsCard (word/character/read-time stats), BookmarkCueCard, and FindReplaceCard sit in a side column beside the text editor.


* Bottom bar (EditorBottomBar): Primary Present button (saves pending changes before opening stage; shows error snackbar if preparation fails).
Editing Features, Cues & Bookmarks
* Undo / Redo: Word-boundary and 350 ms debounced history stack (MAX_HISTORY = 100, capped at 2 MB).


* Find & Replace (FindReplaceCard): Live match count (capped at 999), Replace (first/current), and Replace all.


* Cue syntax (Cue.kt):


   * [pause] — short pause (default 1 s).


   * [PAUSE n] (case-insensitive, n = 1–60 seconds) — timed auto-pause.


   * [note] ... — inline speaker note (extends to end of line; dimmed by default on Stage, or hidden when notesHidden is enabled).


   * # Heading (# through ###### at line start) — heading cue.


   * **bold** (single-line) — emphasized text cue.


* Bookmarks & Cues card (BookmarkCueCard): Collapsed by default showing cue/bookmark counts; expands to show:


   * Add bookmark → AlertDialog (pre-filled "Bookmark N", anchored at current cursor/selection offset; deleting the anchored text removes the bookmark).


   * Per-bookmark actions: Jump (moves cursor to anchor), Rename (AlertDialog), and Remove.
4. Stage / Presentation Screen (StageScreen.kt)
Stage Viewport, Gestures & Overlays
* Top chrome (TopChrome): Script title/status, Lock button, Exit button (plus an XR notice banner "XR focus stage · system overlay / PiP unavailable" on XR devices).


* Viewport gestures (StageScreen.kt:220–256):


   * Single tap: Toggles control chrome visibility (when unlocked).


   * Vertical drag + inertial fling (when paused & unlocked): Smoothly scrubs script position.


   * Mouse wheel / trackpad scroll (when paused & unlocked): Scrubs script position.


   * Long-press anywhere (when locked): Unlocks controls (LockedBadge shows "Locked · hold anywhere to unlock").


* State overlays:


   * CountdownOverlay: Full-screen countdown (3s or 5s); tapping anywhere cancels the countdown.


   * CuePauseIndicator: Shows "Paused — cue" with remaining auto-resume seconds at [pause] / [PAUSE n] markers.


   * EndOverlay: Appears at script end when Loop at end is off and stage is unlocked; offers Replay and Exit.


* Resizable control panel (StagePanel): Bottom sheet on portrait phones or side panel on wide/landscape screens, with a draggable resize handle (PanelResizeHandle / VerticalPanelResizeHandle). Contains a Progress scrubber, Transport row (Play/Pause/Cancel countdown + Restart), and 5 tabs:
The 5 Stage Tabs (StageScreen.kt:113–1566)
Tab
	Controls & Verified Ranges / Defaults
	Playback
	Speed slider (40–260 WPM, step 5, default 140 WPM), Speed presets (100, 120, 140, 160, 180, 220 WPM), Countdown (Off / 3s / 5s, default 3s), Loop at end toggle, Keep screen awake toggle.
	Text
	Text size (18–100 sp, step 2, default 46 sp), Line spacing (1.00×–2.00×, step 0.05, default 1.34×), Side margins (8–80 dp, step 2, default 28 dp), Font picker (10 built-in styles + custom .ttf/.otf files from app fonts directory), Weight (Regular / Medium / Bold), Alignment (Center / Left / Right).
	Look
	Text color presets (Warm white, White, Amber, Mint, Ink) filtered for ≥0.35 luminance contrast against background + Custom RGB/hex dialog (CustomColourDialog); Background presets (Black, Charcoal, Navy, Forest, Paper) + Custom dialog; Focus line (20%–80%, default 30%); Edge fade (0%–100%, default 72%); Mirror ↔ and Mirror ↕ toggles; Adaptive contrast toggle.
	Window
	Picture-in-picture button (gated by pipSupported && !isXr), Transparent overlay / Stop overlay button (gated by !isXr), Keep screen awake toggle, live overlay status text, Reset position, Exit stage, and embedded OverlayAreaEditor (visual bounds editor for the floating overlay).
	Cues
	Hide [note] text toggle (notesHidden), tappable Bookmarks list (jumps to bookmark), and tappable Cues list (jumps to any pause, note, heading, or bold marker).
	

* Direct numeric entry: Tapping a ScrubControl value opens an AlertDialog ("Enter <label>") to type an exact number (StageScreen.kt:1734–1766).


* Stage exit behavior (MainActivity.kt:649–686, 1010–1022):


   * Always saves per-script StageSettings and playback progress, unlocks controls, and pauses playback (unless overlay is running).


   * Exit button (onExit): Calls InterstitialAds.maybeShow(activity) before popping the back stack (returns to Library or Editor depending on where Stage was opened).


   * System Back key (BackHandler): Uses exitStageWithoutAd (never shows an interstitial).


   * Process death recovery: If PrompterSession.scriptId == null on restore, navigates back to library.
5. Transparent Overlay & Picture-in-Picture
Overlay Launch & Permission Chain (MainActivity.kt:472–551, 688–740)
Overlay can be launched from Stage → Window tab or Settings → Transparent overlay:


1. XR check: If !capabilities.showOverlayEntry (XR), shows a toast and stays on the in-app stage.


2. Draw-over-other-apps (SYSTEM_ALERT_WINDOW): If not granted, shows the "Draw over other apps" disclosure AlertDialog (Continue opens system overlay settings; Not now cancels).


3. Notifications (POST_NOTIFICATIONS, Android 13+): Requests runtime notification permission for the foreground service.


4. Adaptive contrast (MediaProjection, optional): If Adaptive contrast is enabled, shows the "Screen capture for adaptive contrast" disclosure AlertDialog explaining on-device-only brightness sampling:


   * Continue: Launches system MediaProjection consent. If declined or unavailable, degrades gracefully to manual high-contrast colors with a toast.


   * Use manual colors: Starts the overlay immediately without screen capture.
Overlay UI, Control Bar & Notification (OverlayControlBar.kt, PrompterOverlayService.kt)
* Script overlay (PrompterOverlayView): Transparent, touch-passthrough floating text window positioned inside the user's configured OverlayArea.


* Floating control bar (OverlayControlBar.kt:155–260):


   * Row 0: Drag handle (⋮⋮), Play / Pause, Restart, magenta Stop.


   * Row 1: Speed − (-10 WPM), Speed + (+10 WPM), Area / Done (toggles live touch-resizing of the script overlay bounds), Studio (returns to Teleprompter app), and AUTO badge (shown when MediaProjection adaptive contrast is active).


   * Auto-collapse: After 2.0 s idle (2.2 s after drag), animates (200 ms) into a compact draggable TP square that snaps to the nearest horizontal screen edge (140 ms). Tapping TP expands the bar back.


* Foreground notification (PrompterOverlayService.kt:1086–1128):


   * Tapping opens the Stage.


   * Action buttons: Play/pause, Stop capture (shown only while MediaProjection is active; demotes service to manual colors), and Stop (tears down overlay).
Picture-in-Picture (MainActivity.kt:174–260)
* Entered from Stage → Window → Picture-in-picture (hidden on XR or devices without FEATURE_PICTURE_IN_PICTURE).


* Hides all Stage chrome so only scrolling text fills the PiP window.


* Exposes 3 native Android PiP RemoteAction buttons (not OverlayControlBar):


   1. Play / Pause (ACTION_TOGGLE_PLAY)


   2. Restart (ACTION_RESTART)


   3. Resize (ACTION_CYCLE_PIP_SIZE — cycles through 5 aspect ratios: 9:16, 3:4, 1:1, 4:3, 16:9).
6. Hardware Keyboard, Volume Keys & Media Remote Controls (MainActivity.kt:1050–1235)
Active on StageScreen whenever no text input or dialog has focus:


Input
	Action
	Space, Enter, Numpad Enter, DPAD Center, Button A, Media Play/Pause, Headset Hook
	Toggle Play / Pause
	DPAD Left, Media Rewind, Media Previous
	Seek backward (-5 s key / -15 s MediaSession)
	DPAD Right, Media Fast Forward, Media Next
	Seek forward (+5 s key / +15 s MediaSession)
	DPAD Up, Volume Up
	Increase speed (+5 WPM)
	DPAD Down, Volume Down
	Decrease speed (-5 WPM)
	Page Up / Page Down
	Increase / decrease font size (±2 sp)
	R, Button B
	Restart from beginning
	M
	Toggle horizontal mirror
	L
	Toggle stage lock
	Media Stop
	Pause playback
	7. Settings Screen (SettingsScreen.kt)
Reached via the Library header Settings button. Displays a scrollable column of 4 cards plus a bottom BannerAdSlot:


1. Reading defaults (ReadingDefaultsCard):


   * Speed slider (40–260 WPM).


   * Text size slider (18–100 sp).


   * Adaptive contrast switch (enables MediaProjection brightness sampling for overlay).


   * Large text switch (~25% additional text scaling on top of system font scale).


1. Transparent overlay (OverlayCard):


   * Shows live status (permission required / granted / running with manual colors / running with adaptive contrast; or XR notice when unsupported).


   * Buttons: Grant permission, Start overlay, or Stop overlay.


2. Backup and restore (BackupCard):


   * Back up: Exports whole library to teleprompter-backup-YYYYMMDD-HHmm.zip via Android SAF.


   * Restore: Imports a .zip backup via SAF, merging scripts and skipping exact duplicates; shows "Restored N scripts" snackbar.


3. About (AboutCard):


   * Version info and supported formats summary (minor code note: SettingsScreen.kt:477 omits PDF from its description text even though ScriptImporter.kt:56 supports PDF).


   * Buttons: Privacy policy (opens external URL), Ad privacy options (shown only when ConsentManager.privacyOptionsRequired is true), Privacy summary (AlertDialog), and Licenses (AlertDialog).
8. Data, Persistence & Accessibility
* Local storage: Scripts are stored in app-private storage as versioned .tpscript JSON files containing text, metadata, folder, tags, bookmarks, playback progress, and per-script StageSettings. android:allowBackup="false" keeps private scripts local unless explicitly exported.


* Sanitization: Out-of-range or NaN settings values are clamped via StageSettings.sanitized(); malformed cue markers are ignored safely.


* Exports: Plain text (.txt), Markdown (.md), paginated PDF (.pdf via PdfExporter), and whole-library .zip backup.


* Accessibility (A11y.kt, DialogFocus.kt): TalkBack content/state descriptions, polite live regions for overlay status, custom accessibility actions on the stage (Toggle controls, Unlock controls, Cancel countdown), keyboard focus tracking across dialogs, Large text (+25%) override, and 48 dp minimum touch targets (compact layouts use 40–44 dp where needed).
9. Ads & Privacy Policy Behavior (ads/)
* No accounts, analytics, or cloud sync—all scripts stay on-device.


* Banner ads (BannerAdSlot.kt, AdConfig.kt): Shown in Library and Settings (60 s refresh interval); disabled during backup/restore and never shown on Editor or Stage.


* Interstitial ads (InterstitialAds.kt, InterstitialGate.kt): Shown only when leaving Stage via the Exit button, subject to minActions = 2 exits and minIntervalMs = 60,000 ms cooldown. Suppressed on system Back, active overlay, PiP, locked stage, XR, desktop, or AD_FREE builds.
10. Form-Factor Behavior Matrix (Adaptive.kt, DeviceCapabilities.kt)
Form Factor
	Library Layout
	Stage & Overlay / PiP Behavior
	Phone portrait (width < 600 dp)
	Progressively collapsing chrome (260 dp); Favorites + Sort inside scrolling list
	Bottom control panel; Overlay & PiP available; Interstitials allowed
	Phone landscape / short (height < 480 dp)
	Fixed scrollable left control rail + adaptive grid (minSize = 232 dp)
	Side control panel; Overlay & PiP available; Interstitials allowed
	7" / 10" tablet (width >= 600 dp)
	Fixed header, toolbar & filter row; multi-column grid
	Wide two-column Editor & Stage panels; maxStageTextWidthDp = 2400
	Foldable
	Fixed chrome when unfolded; collapses when folded < 600 dp
	Adapts dynamically to LocalWindowInfo container resize on fold/unfold (no dedicated FoldingFeature hinge/posture API)
	Desktop / Chromebook (FEATURE_PC)
	Fixed header, toolbar & filter row; mouse-wheel scroll supported
	Interstitials disabled (!isDesktop); Overlay not gated off (crossAppOverlaySupported = !isXr); PiP depends on system FEATURE_PICTURE_IN_PICTURE flag
	Android XR (xr.api.spatial / openxr)
	Fixed header, toolbar & filter row
	Both Overlay and PiP gated off; Interstitials disabled; XR notice shown on Stage & Settings; maxStageTextWidthDp = 2400
11. v2.1 Display & Controls (StageScreen.kt, SettingsScreen.kt, presentation/)
* Stage → Look: **Display preset** chips (Studio, Outdoor, Beam splitter, Presentation), **Letter spacing** scrub, and **Focus line**, **Text outline**, **Reading scrim** toggles. The focus *position* remains the existing **Focus line** percentage scrub.
* Stage → Window: **External display** launches the Presentation controller. With no external display it shows a disconnected message and **Find display** / **Stop presenting**.
* Settings → Display & controls: **Default display preset**, **Volume keys** (Speed/Seek/Off), **Tap on stage** (Show/hide controls, Play/pause, Scrub by tap position), **Foot pedal / remote** (Play/pause, Seek forward, Speed up).
* Input actions resolve through pure `InputMappings.kt` functions; D-pad, keyboard and the dialog focus guard are unchanged.
* `.tpscript` JSON is version 5, adding `stage.displayPreset`, `focusLine`, `textOutline`, `readingScrim` and `letterSpacingEm`; older versions load with safe defaults.