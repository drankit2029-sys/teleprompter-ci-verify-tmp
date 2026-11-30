# v2.0 feature status — group A: folders and tags

Implemented on the `next-major-release` copy in `/home/ubuntu/Teleprompter-v2`.
This document lists the new user-facing behaviour and the exact UI strings.
Unrelated v1 inventory entries remain in `FEATURE_INVENTORY.md`.

## Library

- **Folder selector** — a compact chip/button labelled **"Folder: All"** (or
  **"Folder: <folder>"** when filtered). Its dropdown offers **"All"**, every
  existing folder, and **"New folder…"**. It wraps on compact widths and is
  present in portrait, landscape and the short-landscape control rail.
- **New folder dialog** — title **"New folder"**, text field **"Folder name"**,
  section **"Assign script"** with script chips, buttons **"Create"** /
  **"Cancel"**. Creating a folder files the chosen script into it (folders are
  derived from scripts, so no empty orphan folders are stored).
- **Tag filter row** — chip **"All tags"** (clear option, selected by default),
  chips for existing tags, and **"+N tags"** which opens the rest of the tag
  list in a dropdown (also with **"All tags"**). When any filter is active a
  visible **"Clear filters"** chip resets search, favorites, folder and tag at
  once. Folder and tag filters combine with search, favorites and the persisted
  sort order.
- **Script cards** — compact labels **"Folder: <folder>"** and up to three
  **"#<tag>"** labels, plus **"+N"** when more tags are assigned.
- **Card overflow menu** — new items **"Move to folder…"** and **"Edit tags…"**
  alongside Duplicate / Share / Delete.
- **Move to folder dialog** — title **"Move to folder"**, current-folder line
  **"Current folder: none"** (or the name), field **"Folder name (blank = no
  folder)"**, section **"Existing folders"**, buttons **"Save"**,
  **"Clear folder"**, **"Cancel"**. Typing a new name creates that folder.
- **Edit tags dialog** — title **"Edit tags"**, section **"Tags on this
  script"** (tap a tag chip to remove it), field **"Add a tag"**, buttons
  **"Add tag"** / **"Done"**.
- **Empty states** — **"No scripts in this folder"** and **"No scripts with this
  tag"**, with a visible **"Clear filters"** action in the filter row. Existing **"No scripts yet"**,
  **"No favorites yet"** and **"No matching scripts"** states are unchanged.

## Editor

- Compact row above the title: **"Folder: All"** / **"Folder: <folder>"**,
  assigned tags as **"#tag"**, and an **"Edit folder/tags"** button. One line,
  ellipsised, so narrow phones keep the title and script fields on screen.
- Overflow menu items **"Move to folder…"** and **"Edit tags…"** open the same
  dialogs as the library. Changes are written straight through the repository
  and show up in the library immediately.

## Storage and compatibility

- `.tpscript` JSON is now **version 3** and writes `folder` and `tags`.
- Version 1/2 files without these fields load with `folder = null`,
  `tags = []`. Malformed values (wrong JSON type, control characters, blank
  strings, duplicates, over-long strings) are ignored or sanitized; a bad field
  never prevents a script from loading.
- Folder names are capped at 80 characters, tags at 48, with at most 12 tags
  per script and case-insensitive de-duplication.
- Duplicate, backup and restore carry folder/tags. All metadata writes use the
  existing temp-file + atomic-rename path and update the StateFlow.

## Recent-scripts view (completes #6)

- **Recent** filter pill in the shared filter strip (phone rail, compact phone
  and wide layouts). It keeps only scripts with `lastOpenedAt > 0` — i.e.
  scripts actually opened or presented — and switches the sort to
  **Recently read** (`lastOpenedAt` descending) when enabled.
- **Recently read** is a new `LibrarySort.RECENT` option in the Sort dropdown.
  Unopened scripts sort to the bottom when the filter is off.
- The Recent filter composes with search, Favorites, Folder and Tags, is
  included in **Clear filters**, and is reflected by the `Clear` pill.
- Persisted sort preference accepts the new key (`recent`) and falls back to
  `LibrarySort.UPDATED` for older installs.

## Verification

- `./gradlew :app:assembleBaseDebug`, `./gradlew :app:testDebugUnitTest`
  (aggregates all five debug flavors), `./gradlew :app:lintBaseDebug` — PASS.
- Device and foldable evidence: `/home/ubuntu/v2-tests/folders-tags/REPORT.md`.

# v2.0 feature status — group B: cues, bookmarks and the Cues tab

Implemented in `/home/ubuntu/Teleprompter-v2`. Exact user-facing strings are
listed below; v1 behaviour is unchanged.

## Editor

- Compact row above the script field shows the live cue summary: **"Cues: N"**
  plus **"Pause 4s"**, **"Note 2"**, **"Heading 1"**, **"Bold 2"** when present
  (or **"· none detected"** when no markers are found).
- Card **"BOOKMARKS & CUES"** with a saved count (**"0 saved"** / **"1 saved"**),
  a second live summary line, and button **"Add bookmark"**.
- **"Add bookmark"** opens dialog **"Add bookmark"** with field **"Label"**,
  buttons **"Add"** / **"Cancel"**. The bookmark is stored at the current text
  cursor, or at the start of the current selection (the selected text is offered
  as the default label). Each row shows the label, **"Character <offset>"** and
  buttons **"Jump"**, **"Rename"**, **"Remove"**.
- Rename opens **"Rename bookmark"** with field **"Label"** and buttons
  **"Save"** / **"Cancel"**. **"Jump"** moves the editor cursor to the bookmark
  and focuses the script field.

## Prompter stage

- Cue syntax: `[pause]` pauses for 1 second; `[PAUSE n]` (1–60) pauses for n
  seconds; `[note] text` is dimmed; `# Heading` renders larger and bold;
  `**bold**` renders with bold weight. Marker tokens themselves are not shown.
- While a pause holds playback, a yellow indicator reads **"Paused — cue"**
  with the remaining seconds (**"1s"** / **"3s"**) and button
  **"Play now"**. Playback resumes automatically; **"Play"** always overrides a
  pause immediately.
- Cues tab toggle **"Hide note text"** switches note payloads between dimmed
  (default, off) and hidden (on). The setting is saved per script.
- Malformed markers (`[PAUSE 0]`, `[PAUSE 61]`, `[PAUSE abc]`, unclosed `**`,
  a `#` that is not at line start, unknown bracket tokens) are ignored safely.

## Control panel

- Tabs, in order: **"Playback"**, **"Text"**, **"Look"**, **"Window"**,
  **"Cues"**.
- Cues tab sections: **"BOOKMARKS"** with each bookmark label and a
  **"Jump"** button (empty state: **"No bookmarks yet. Add one in the editor at
  the text cursor."**), and **"CUES"** with hint **"Tap a cue to seek. Pause cues
  resume automatically; Play overrides them."** Each cue row shows its label,
  pause duration or note text, a percentage, and a **"Jump"** button. Additional
  cues beyond 40 are summarised as **"+N more cues"**. When no cues are found:
  **"No cues detected in this script."**

## Storage and compatibility

- `.tpscript` JSON is now **version 4** and writes a `bookmarks` array
  (`id`, `label`, character `offset`, `progress`) plus `stage.notesHidden`.
- v1/v2/v3 files without these fields load with `bookmarks = []` and
  `notesHidden = false`. Malformed entries are dropped or sanitized; one bad
  field never prevents a script from loading.
- Duplicate, backup and restore carry bookmarks. All metadata writes use the
  existing temp-file + atomic-rename path and update the StateFlow.

## Verification

- `./gradlew :app:assembleBaseDebug`, `./gradlew :app:testDebugUnitTest`
  (335 tests, 0 failures), `./gradlew :app:lintBaseDebug` — PASS.
- Device and foldable evidence: `/home/ubuntu/v2-tests/cues/REPORT.md`.

# v2.0 feature status — group C: PDF import and export

Implemented in `/home/ubuntu/Teleprompter-v2`. Exact user-facing strings are
listed below; v1 behaviour is unchanged.

## Import

- The **Import** button / toolbar now offers **`application/pdf`** in the
  system file picker, and both share-in and "open with" accept PDF files.
  File-name-derived titles, duplicate handling, multi-file import and the
  existing snackbar messages (**"Imported 1 script"** /
  **"Imported N scripts"**) are unchanged.
- Text is extracted from text-based PDFs with the bounded pure-Kotlin parser in
  `data/PdfText.kt` (Tj/TJ/'/"/T*/Td/TD/Tm/ET operators, literal and hex strings,
  uncompressed and FlateDecode streams, optional ASCII85/ASCIIHex wrappers).
- Friendly failure messages:
  - **"This PDF is password-protected. Enter its password before importing."**
  - **"This PDF has no readable text; scanned PDFs are not supported."**
  - **"This file is not a valid PDF."** (empty file / bad header)
  - **"The selected file is too large to import."** (>25 MB or internal caps)
  - **"This PDF took too long to read. Try a smaller or simpler file."** (8 s budget)
- No new permissions, no network calls, nothing downloaded at runtime.

## Export / sharing

- Editor overflow: **"Share PDF"** (share sheet via FileProvider) and
  **"Export PDF"** (system SAF file picker, `application/pdf`), alongside the
  existing **"Share text"**, **"Export Markdown"** and
  **"Export plain text"** items. Success: **"PDF exported"**; failure:
  **"Export failed: <reason>"**.
- Library card overflow (portrait, landscape and short-landscape rail):
  **"Share PDF"** and **"Export PDF"** alongside Move to folder…, Edit tags…,
  Duplicate, Share and Delete. PDF export uses the current saved script text;
  no new card buttons, so compact phones are not crowded.
- Generated PDFs are real A4 documents (595x842 pt) with the script title, a
  footer containing the title and **"Page N of M"**, and paginated body text.
  Lines wrap on measured width and over-long words are broken so nothing is
  clipped on narrow pages.

## Limitations

- Import: CID/Type0 fonts needing a `/ToUnicode` CMap, object streams, LZW,
  DCT/JPX/CCITT (image) streams and encrypted PDFs are not decoded. Such
  documents report the "no readable text" or password message. Complex fonts
  may extract as mojibake. PDFs with no text (scans) are deliberately
  unsupported; OCR import remains a later v2 item.
- Export: `Canvas.drawText` relies on system font fallback. It does not perform
  complex-script shaping (Arabic joining, ligatures); RTL-dominant lines are
  reordered with `BidiFormatter` for visual order, and rare glyphs may render
  as a missing-glyph box.

## Verification

- `./gradlew :app:assembleBaseDebug`, `./gradlew :app:testDebugUnitTest`
  (415 tests, 0 failures across five debug flavors), `./gradlew :app:lintBaseDebug`
  — PASS.
- Device, generated-PDF import and export evidence: `/home/ubuntu/v2-tests/pdf/REPORT.md`.

# v2.0 feature status — group D: accessibility pass

Implemented in `/home/ubuntu/Teleprompter-v2`. These are user-visible behaviour
and exact strings; the detailed verdict table is
`/home/ubuntu/v2-tests/accessibility/REPORT.md`.

## Semantics and TalkBack

- Every icon-only control has a meaningful name: **"Back"**, **"More script
  actions, including export and share"**, **"Settings"**, **"Add <title> to
  favorites"** / **"Remove <title> from favorites"**, **"More actions for
  <title>"**, **"Remove font <name>"**, **"Decrease <setting>"** /
  **"Increase <setting>"**, **"Open script"**. Decorative icons keep
  `contentDescription = null`.
- Headings are exposed on **"SETTINGS"**, **"EDIT SCRIPT"**, **"READING
  DEFAULTS"** / other settings cards, **"BOOKMARKS & CUES"**, **"SCRIPT
  STATISTICS"**, **"FIND AND REPLACE"**, stage section titles, dialog titles and
  **"OVERLAY AREA"**.
- Live status regions announce **"Save status: Saved"** / **"Saving…"** /
  **"Save failed"**, **"N matches"**, **"Paused — cue"** with the remaining
  seconds, **"Playing"** / **"Paused"** on the transport and overlay bar,
  **"Locked"**, overlay status, script count, empty-state changes and loading
  spinners.
- Gesture-only actions are exposed to TalkBack: stage tap to show/hide controls,
  long-press to unlock, panel resize, ScrubControl value **"Tap to edit"** and
  **"Reset to default"**, overlay drag handle **"Move controls"**.
- Switch/slider rows are merged into a single labelled node with an on/off or
  unit-bearing state description; colour swatches expose their choice and
  selected state instead of only colour.

## Focus and traversal

- All focusable controls have visible high-contrast rings; no focusable control
  uses `indication = null`. Control clusters use traversal groups so the order
  follows the visual layout (top bar → content → card actions → bottom bar).
- The dialog-focus guard (`TrackDialogOpen`) is preserved on every dialog, so
  keyboard shortcuts and media keys never hijack typing.
- Find and replace from the editor menu moves focus into the Find field on both
  narrow and wide layouts. The "Jump" bookmark action attaches its
  `FocusRequester`, so it returns focus to the script field correctly.

## Touch targets

- Chips, text buttons, preset buttons, colour swatches, resize handles,
  font-delete buttons, ScrubControl `−`/`+` and overlay-bar buttons have at
  least a 48dp hit area. The short-landscape rail, folded foldable, tablet and
  desktop layouts keep their responsive widths; only heights/hit padding grew.

## Font scaling and contrast

- All text is declared in `sp`; the app reflows at 1.3x and 2.0x system font
  scale without clipping on the verified phone, foldable and desktop captures.
- Settings → **Large text** (default off) adds a 1.25x multiplier on top of
  system scaling, clamped at 2.5x total. Combined with the system slider this
  covers readers who need more than the platform maximum.
- Preset text/background pairs are checked with WCAG 2.1 contrast (4.5:1 normal
  text, 3:1 large text). Unsafe preset pairs are filtered as before and the
  custom-colour editor shows **"Low contrast: choose a lighter text colour or a
  darker background"** when the chosen combination fails AA.
- The XR readable-at-distance ceiling of **140sp** in `PrompterStage.kt` is
  unchanged; global text scaling does not raise that cap.

## Remaining limitations

- The transparent-overlay control window is intentionally
  `FLAG_NOT_FOCUSABLE`. Its TalkBack nodes and custom actions work, but
  hardware-key/D-pad focus still depends on window-manager focus routing;
  notification actions remain the guaranteed keyboard-free fallback.
- Fine drag/resize gestures are supplemented by accessibility actions and
  preset chips, but exact pixel placement still requires touch/mouse input.
- TalkBack verification used `uiautomator dump` and `dumpsys accessibility`
  plus screenshots; no live TalkBack speech engine was available headlessly,
  so announcement wording is verified from semantics metadata, not audio.
- Very long custom script titles and extremely narrow freeform windows can
  ellipsise labels; action names include the full title in the accessibility
  name so meaning is preserved.

# Post-matrix fixes (C4 / D3 / D3b / A9)

Applied after the final v2.0 mobile matrix (`/home/ubuntu/v2-tests/matrix/MOBILE_RESULTS.md`).
The four feature groups and the v1 compatibility layer are unchanged; no new
runtime dependency was added.

## C4 — PDF export → re-import round trip (major, all devices)

- `data/PdfTextMarker.kt` defines a bounded metadata comment:
  `%TeleprompterText:1:<base64 of the original UTF-8 script text>`.
- `data/PdfExporter.kt` appends that comment **after `%%EOF`**. This changes no
  page object, xref entry or `startxref` offset, so external viewers render the
  exported PDF exactly as before; the comment is ignored by normal PDF readers.
- `data/PdfText.kt` checks for the marker after the header/encryption checks
  and prefers it over the Type3 subset-font content streams. Ordinary text
  PDFs still use the existing bounded extractor. The payload is capped at
  64 KiB of UTF-8 text, truncated on code-point boundaries; malformed, empty,
  over-long or non-line-start markers are ignored and parsing falls back to
  the content streams. No text is decoded from untrusted marker data.
- JVM coverage: `PdfTextMarkerTest` (round trip with Unicode/newlines, bounded
  truncation, malformed marker handling) plus the `PdfTextTest` fallback cases.

## D3 / D3b — unlabeled interactive node (minor, tablets)

The node reported at the bottom-right was the library's **New script** FAB:
Compose exposes it as a clickable `android.view.View` whose child `Button` has
no text. `ui/library/LibraryScreen.kt` now gives the FAB an explicit
`contentDescription = "New script"`, matching the already-labelled card
**More actions** control. The library dump now reports zero unlabeled
interactive app nodes at 1.0x and 1.3x on both phone and tablet-7.

## A9 — stale list position after Clear filters (minor, phone)

`LibraryScreen` remembered the grid/scroll state across a complete item-list
replacement. After swiping through a filtered list and reaching an empty
state, clearing filters left the grid at the old offset, so only the last card
was visible until relaunch. A `LaunchedEffect` keyed on the filter/sort state
now resets `rememberLazyGridState` and the large-font `rememberScrollState` to
the top whenever the list is replaced. Both seeded cards are present and
reachable immediately after Clear filters on a 360dp phone.

## Verification

- `./gradlew :app:assembleBaseDebug`, `./gradlew :app:testDebugUnitTest`
  (470 tests across five debug flavors, 0 failures) and
  `./gradlew :app:lintBaseDebug` (0 errors; one pre-existing InlinedApi
  warning) — PASS.
- Device re-run on owned emulators `tp-phone` (5612) and `tp-tab7` (5614):
  C4 round trip on both, D3/D3b at both font scales on tablet-7 (plus phone
  control), A9 on phone, and a normal external text PDF import on both — all
  PASS. Evidence and report: `/home/ubuntu/v2-tests/fixes/REPORT.md`.

# Release-build WorkManager startup crash fix (2026-11-26)

## Root cause

- `grep -R androidx.work app/src/main` returns no matches: the app never uses
  WorkManager. It enters the build only transitively (ads SDK).
- WorkManager's `androidx.work.WorkManagerInitializer` was registered by library
  manifest merging as an App Startup initializer in the release APK. App Startup
  therefore created WorkManager before `MainActivity`.
- With `minifyEnabled true` / R8 full mode, Room's consumer rule
  (`-keep class * extends androidx.room.RoomDatabase`) preserves the name of
  `androidx.work.impl.WorkDatabase_Impl` but not the no-arg constructor that
  Room instantiates reflectively with `getDeclaredConstructor().newInstance()`.
  Startup then threw
  `RuntimeException: Failed to create an instance of androidx.work.impl.WorkDatabase`,
  reproduced exactly on a fresh `tp-phone` emulator with the pre-fix release APK.

## Fix

- `app/src/main/AndroidManifest.xml`: added `androidx.startup.InitializationProvider`
  with `tools:node="merge"` and removed **only** the `androidx.work.WorkManagerInitializer`
  meta-data with `tools:node="remove"`. FileProvider and every other entry are
  untouched; App Startup still runs EmojiCompat, ProcessLifecycleOwner and
  ProfileInstaller initializers.
- `app/proguard-rules.pro`: added the minimal `-keepclassmembers` rule for
  `androidx.work.impl.WorkDatabase_Impl`'s no-arg constructor so a later
  transitive WorkManager call cannot hit the same R8 defect.
  Minification remains enabled; no shrinker workaround was used.

## Verification

- Production AdMob IDs from `LAUNCH.md` plus the upload keystore in
  `keystore.properties`: `./gradlew :app:assembleBaseRelease :app:lintBaseDebug`
  PASS (0 lint errors, 1 pre-existing InlinedApi warning). Final release APK
  SHA-256 `c4541a6ee51bf1d876d488710ffde758aa4992c83c3c3e3626f8b1ad33766dbe`,
  signed with the Nexdert upload key (certificate SHA-256
  `d0451682f64deff350cdbc9807d62a9306775d781fb0c01e6a2cce35fc911a2a`).
- Merged `baseRelease` manifest: zero `WorkManagerInitializer` occurrences;
  the other three initializers and the FileProvider remain.
- Fresh headless `tp-phone` emulator on port 5618 (1080x1920): pre-fix APK
  reproduced the exact crash; final APK installed, launched, rendered the
  library and editor with no crash buffer entries. Two 1080x1920 PNGs and the
  full log evidence are in `/home/ubuntu/v2-tests/phone-crash-fix/`.
- Caveat: verification was on an emulator. The physical USB phone was not
  available to this task and will be checked by the user with the final APK.

# Editor/UX fixes reported from the physical phone (2026-11-26)

Implemented in `/home/ubuntu/Teleprompter-v2`. Evidence:
`/home/ubuntu/v2-tests/editor-ux/REPORT.md`.

## Compact bookmarks card

- **BOOKMARKS & CUES** is collapsed by default: one 48dp title row with a
  **Show / Hide** toggle and one 48dp summary row
  (`"<N> saved · Cues: <summary>"`) with an **Add** action that stays reachable.
- Tapping the summary or toggle expands a scrollable, 200dp-capped list. The
  **Jump**, **Rename** and **Remove** actions and the empty state
  ("No bookmarks yet — add one at the text cursor.") are preserved with 48dp
  targets and TalkBack labels/state descriptions.
- Expansion is remembered per script for the app session (returning to the same
  script restores it; a different script starts collapsed).

## Anchored bookmarks

- `Bookmark` now stores a verbatim `anchor` window of up to 40 characters
  (20 before / 20 after the offset, so bookmarks at end-of-text are anchored
  too) plus `anchorEndOffset`, the caret's position inside that window. Older
  v3/v4 files with no anchor still load with empty metadata.
- Every repository write (`saveScript`, `updateScript`, autosave, folder/tag,
  progress, etc.) funnels through one reconciler: a still-present anchor
  re-locates the bookmark at its new index (nearest occurrence wins); a deleted
  anchor drops the bookmark; legacy bookmarks without an anchor survive with a
  clamped offset.
- JSON remains version 4 and adds `anchor`/`anchorEndOffset`; write caps are
  applied on load and save, so malformed values never block a script.

## IME-aware caret scrolling

- The editor uses `WindowInsets.ime` / `imePadding()` on the Present bar (so it
  stays visible above the keyboard), the live `TextFieldState` selection and
  text layout, the text field's own scroll state, and a scroll state on the
  compact editor column.
- `caretClearanceScrollDelta` (pure helper in `ui/A11y.kt`, JVM-tested) returns
  only the pixels needed to keep the caret 64dp above the visible IME; zero when
  the keyboard is hidden, when the caret is already clear, or when the geometry
  is unmeasurable. The extra scroll is undone when the IME closes.

## Compact vertical overflow menus (reverted from action sheets)

- Per user request the short-lived two-column `ModalBottomSheet` action grid is
  gone. Editor and library overflow are back to the **original vertical
  `DropdownMenu` list** — one column of `DropdownMenuItem` rows, not tiles.
- The list is compact: 40dp row slots (12sp labels, dense 12/2dp content
  padding), 320dp maximum height and a scrollable menu body, so all rows fit a
  360dp phone without covering the screen. Stock M3 items keep their 48dp
  logical click bounds; the original leading icons (editor Find/Share/Share
  PDF, library Share/Share PDF/Delete) and the editor separator above the
  export group are retained.
- Editor order: **Find/replace, Share text, Share PDF, Move to folder, Edit
  tags, Export MD, Export TXT, Export PDF**. Library order: **Move to folder,
  Edit tags, Duplicate, Share, Share PDF, Export PDF, Delete** — the v2 folder
  and tag actions plus the PDF actions are all preserved. TalkBack names,
  `TrackDialogOpen` guard and D-pad/keyboard row focus are unchanged.
- The compact bookmark card, IME-aware caret scrolling, bookmark anchor
  reconciliation and overlay bar redesign remain intact.

## Verification

- `./gradlew :app:assembleBaseDebug`, `:app:testDebugUnitTest` (520 JVM tests,
  0 failures), `:app:lintBaseDebug` — PASS (re-run after the menu revert).
- Emulator `tp-phone` port 5630 (1080x1920 @480dpi): collapse/expand, per-script
  state, anchor deletion, caret with IME open at 1.0x/1.3x.
- Emulator `tp-phone` port 5634 (1080x1920 @480dpi): vertical-list toolbar and
  card menus, 40dp row pitch, 320dp cap, editor scroll to the last action,
  Tab/D-pad focus; evidence in `/home/ubuntu/v2-tests/menu-revert/REPORT.md`.

# v2.0 feature status — transparent overlay control bar redesign

Implemented in `/home/ubuntu/Teleprompter-v2` (`overlay/OverlayControlBar.kt`,
`overlay/PrompterOverlayService.kt`). The floating script window, notification
fallbacks, overlay area editor and XR/form-factor gating are unchanged.

## Expanded bar layout

- On any display whose **short side is below 430dp** (phones, including 16:9
  landscape) the expanded window is now a **two-row, four-column weighted grid**
  instead of one fixed-width row. Row 1: drag handle, Play/Pause, Restart,
  **Stop** (magenta). Row 2: −, +, Area, Studio. Every action therefore stays on
  screen at 320dp, 360dp, 411dp and in 16:9 landscape.
- Cell width is `clamp((screen width dp − 24)/4, 48dp, 64dp)`; each button keeps a
  **48dp minimum touch target**, 52dp row height, and word labels sized 10–11sp
  (18sp for the −/+ symbols) so nothing is ellipsised or clipped.
- Tablets, desktop and XR keep the original single expanded row (58dp buttons,
  13sp labels, `AUTO` badge). The `AUTO` badge stays hidden on compact screens.
- Studio and Stop now also carry state descriptions in addition to their
  existing names/keyboard+D-pad activation; all eight controls remain focusable
  and activatable with Enter, D-pad centre, Space or gamepad A.

## Dynamic window sizing and smooth transitions

- Control window layout params are **width = WRAP_CONTENT, height =
  WRAP_CONTENT**. The service measures the bar with unconstrained measure specs
  and re-syncs the window whenever its natural size changes.
- Idle collapse delay: **2000 ms** for taps/button presses, **2200 ms** after a
  drag (per-interaction configurable in `noteControlInteraction(delayMs)`).
  Area-adjust interaction suppresses collapse and restarts the timer on Done.
- Collapse and expand: **200 ms**, `DecelerateInterpolator(1.5f)` (gentle
  FastOutSlowIn-like easing). Alpha, scale, window width/height and position are
  interpolated together; the final wrap-content commit matches the last frame,
  so there is no alpha or visibility snap. `refresh()` self-heal and the
  prepare/expand helpers never alter a frame owned by a running animator.
- Collapsed-square snap-back: **300 ms** hold at the drop point (no jump), then
  **140 ms** `DecelerateInterpolator(1.5f)` ease to the nearest edge with no
  overshoot.

## Verification

- `./gradlew :app:assembleBaseDebug`, `:app:testDebugUnitTest` (520 JVM tests,
  0 failures), `:app:lintBaseDebug` — PASS.
- Emulator `tp-phone` port 5632 (1080x1920 @480dpi): expanded grid fully visible
  at 360dp, 320dp, 411dp and 16:9 landscape; Stop and Studio taps verified;
  collapse completes ~2.2 s after the last interaction (2.0 s idle + 0.2 s
  fade); snap-back holds then eases in ~440 ms. Evidence and timings:
  `/home/ubuntu/v2-tests/overlay-bar/REPORT.md`.
