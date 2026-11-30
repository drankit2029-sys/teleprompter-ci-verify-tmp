Teleprompter v2.0.0 — Refined Neobrutalist Redesign Changelog
Drop-in Files (app/src/main/java/com/accessoryTools/teleprompter/)
File in Drive
	Target Path in Project
	TeleprompterTheme.kt
	app/src/main/java/com/accessoryTools/teleprompter/ui/TeleprompterTheme.kt
	LibraryScreen.kt
	app/src/main/java/com/accessoryTools/teleprompter/ui/library/LibraryScreen.kt
	EditorScreen.kt
	app/src/main/java/com/accessoryTools/teleprompter/ui/editor/EditorScreen.kt
	SettingsScreen.kt
	app/src/main/java/com/accessoryTools/teleprompter/ui/settings/SettingsScreen.kt
	StageScreen.kt
	app/src/main/java/com/accessoryTools/teleprompter/ui/StageScreen.kt
	BannerAdSlot.kt
	app/src/main/java/com/accessoryTools/teleprompter/ads/BannerAdSlot.kt
	

All public Composable signatures, MainActivity.kt call sites, Neo.* symbol names, accessibility labels, and dialogs remain 100% source-compatible—no changes to MainActivity.kt are required.


________________


What Changed
1. TeleprompterTheme.kt — Unified Refined Neobrutalist Design System
* Single accent palette: Replaced the clashing teal (#00C2C8) and neon magenta (#FF00FF) accents with a cohesive Warm Paper (#FBF9EE) + Ivory (#FFFDF7) + Ink (#161616) + Bold Yellow (#FFE033) palette, plus Neo.SoftSurface (#F0EDDC), Neo.SubtleBorder (#D6D2BE), and Neo.Danger (#D03030). Kept Neo.Teal and Neo.Magenta as mapped aliases so existing references (e.g., A11y.kt) compile without changes.
* Consistent rounded shapes: Upgraded NeoShapes from harsh 0.dp squares to 6 / 8 / 12 / 14 / 18 dp rounded corners across cards, chips, buttons, and dialogs.
* Refined NeoPanel: Updated default borders from 3.dp to 2.dp, offset shadows from 4.dp to 3.dp, and added cornerRadius: Dp = 12.dp so the offset shadow cleanly matches the rounded card silhouette.
2. LibraryScreen.kt — Full Home Screen UX & Visual Overhaul
* Removed border soup & reclaimed vertical space: Dropped the heavy bordered yellow TELEPROMPTER header box and merged the two stacked bordered control/filter cards into a clean header directly on Neo.Paper, a full-width search bar, and a single horizontally scrollable filter chip strip.
* Consolidated creation into + New FAB + Bottom Sheet: Replaced the top + New script, Import, and Paste buttons with a tactile yellow + New FAB opening a ModalBottomSheet with Blank script, Paste from clipboard, and Import file rows—freeing a full row above the fold and eliminating search hint truncation.
* Keyboard-friendly search & clear button: Added a trailing clear (×) icon inside NeoSearchBar and automatically collapsed the top header (and paused the bottom ad slot) when search is focused so results stay visible above the keyboard. Eliminated the sticky-header overlap during scroll.
* Single filter & sort strip: Combined Favorites, Folder (including New folder…), inline Tags (+N tags dropdown), Sort (Recently edited / Title / Newest first), and Clear into one scrollable row with yellow active pills.
* Cleaner ScriptCard hierarchy:
   * Tapping anywhere on the card opens the editor (removing the redundant Edit text button on populated cards).
   * Prominent yellow Present button appears only on scripts with words; empty drafts (0 words) show a subtle muted Edit pill and italic empty-draft hint.
   * Folder and tag metadata now render as compact rounded Neo.SoftSurface pills.
   * Preserved all 7 overflow actions (Move to folder, Edit tags, Duplicate, Share, Share PDF, Export PDF, Delete with Undo snackbar) and short-landscape left-rail + wide-screen adaptive grid layouts.
3. EditorScreen.kt — Matching Clean Chrome
* Replaced the heavy 3.dp-bordered yellow EDIT SCRIPT top bar with a calm Neo.Paper header, a 1.dp Neo.SubtleBorder divider, and a rounded 2.dp-bordered back button.
* Replaced the 4-sided 3.dp-bordered bottom bar with a clean Neo.White bar with a subtle top divider and a rounded, 2.dp-bordered yellow Present button.
* Softened inner bookmark list borders and StatsCard dividers to Neo.SubtleBorder.
4. SettingsScreen.kt — Matching Clean Chrome + Copy Fix
* Replaced the heavy 3.dp-bordered yellow SETTINGS top bar with the same calm Neo.Paper header + rounded bordered back button + subtle bottom hairline.
* All SettingsCard sections automatically inherit the upgraded rounded NeoPanel.
* Bonus copy fix: Added PDF to the AboutCard supported formats summary (TXT, Markdown, HTML, DOCX, ODT, RTF, PDF, and clipboard text.).
5. StageScreen.kt — Crisp Rounded Floating Panels
* Updated TopChrome from a harsh yellow 3.dp-bordered bar to a clean floating Neo.White bar with a rounded 2.dp Neo.Ink border (MaterialTheme.shapes.large).
* Fixed .border(3.dp, Neo.Ink) on StagePanel, CuePauseIndicator, and overlay badges to pass the matching rounded shape (2.dp border), eliminating square borders drawn over rounded surfaces.
* Styled PanelResizeHandle and VerticalPanelResizeHandle as clean rounded pill grips.
6. BannerAdSlot.kt — Sleeker Ad Container
* Replaced the heavy 4-sided 2.dp black box with a warm-tinted surface (#F4F1E1) and a subtle 1.dp top HorizontalDivider, trimming vertical height and reducing visual clutter when loading.