# Teleprompter — next major release (v2) candidate feature list

Derived from the blueprint `plan.md` (especially §2.1–§2.11, §5 Phase 5, §9 Decisions)
cross-checked against the implemented-feature audit
`docs/compat/FEATURE_AUDIT.md`. The blueprint is a v1 plan; it has no separate v2
document, so this list is the set of blueprint features that are **explicitly deferred,
optional, or marked as later/future** and are therefore the natural v2 scope.

## A. Blueprint "future features" (§2.11 items 7–11) — core v2 candidates

| # | Feature | Blueprint reference | Current state | Notes / suggested priority |
|---|---|---|---|---|
| 1 | **External display / HDMI prompter** via Android Presentation APIs | §2.11 #7 | Only low-level secondary-display overlay support exists (`displayId`, "Studio" relaunch); no user-facing Presentation-mode prompter | **P0** — closest to shipped capability, strong creator use case |
| 2 | **Voice-follow scrolling** using on-device speech recognition | §2.11 #8, §2.5 "experimental later feature" | Not implemented | **P1** — experimental, gate behind a setting; needs offline model and battery/privacy disclosure |
| 3 | **OCR import from photos of printed scripts** | §2.11 #9, §2.3 (scanned PDFs need OCR, out of scope for v1) | Not implemented; blueprint says text PDFs only | **P1** — pairs with PDF import; on-device TextRecognizer |
| 4 | **Built-in front-camera preview/recording** | §2.11 #10, §9 decision 3 ("no built-in camera recorder in v1") | Not implemented; v1 uses any camera app via PiP/overlay | **P2** — large scope; camera + recorder + permissions + policy disclosures |
| 5 | **Cloud sync / remote control from another phone** | §2.11 #11, §9 decision 4 ("no cloud in v1") | Not implemented; local-only by design | **P2** — conflicts with local-first positioning; requires account/transport/privacy work |

## B. Deferred / optional v1 features promoted to v2

| # | Feature | Blueprint reference | Current state | Priority |
|---|---|---|---|---|
| 6 | **Folders and tags** for scripts; recent-scripts view | §2.1, §5 Phase 5 | **IMPLEMENTED (v2.0 group A)** — folders/tags in the data model, repository, library and editor; **Recent** filter + "Recently read" sort complete the recent-scripts view | P0 |
| 7 | **Reading templates** (presentation, YouTube intro, interview, news, rehearsal) | §2.1 | Not implemented | P1 |
| 8 | **Cue syntax + bookmarks/cue points + Cues tab** (`[pause]`, `[PAUSE 3]`, `[note]`, headings/bold emphasis, paragraph jump) | §2.2, §2.11 #3, §3 (Cues tab) | **IMPLEMENTED (v2.0 group B)** — parser, bookmarks, styled stage, Cues tab | P0 |
| 9 | **PDF import and PDF export** | §2.3 "Should-have", §2.4, §9 decision 2 (deferred), §5 Phase 5 | **IMPLEMENTED (v2.0 group C)** — bounded pure-Kotlin text extraction; `PdfDocument` export | P0 |
| 10 | **Display presets** (Studio, Outdoor, Beam Splitter, Presentation) and **per-script overrides** | §2.5, §2.11 #2 | Colour/font presets exist, but not named display presets | P1 |
| 11 | **Movable focus line / configurable focus position**, text outline/shadow, optional reading scrim, letter-spacing control | §2.5, §2.7 | Fixed focus line; edge fade exists; no outline/scrim/letter-spacing setting | P1 |
| 12 | **Configurable tap zones**, volume-key mapping, foot-pedal mapping, Bluetooth remote | §2.5, §2.11 #4 | Media-session transport and keyboard shortcuts exist; these mappings do not | P1 |
| 13 | **PiP auto-enter on Home**, overlay lock, overlay layout mode, hold-to-accelerate scrub | §2.8, §2.9, §2.6 | Not implemented (long-press reset and haptics are) | P2 |
| 14 | **Accessibility pass**: TalkBack semantics, font scaling, contrast, touch targets, focus states | §5 Phase 5, §6 | **IMPLEMENTED (v2.0 group D)** — semantics, live regions, 48dp targets, Large text toggle, WCAG contrast helpers; see group D below | P0 |
| 15 | **Revision history / script versions** ("revisions if useful") | §5 Phase 5 | Only 30-day trash/undo | P2 |
| 16 | **Splash screen / onboarding** | §5 Phase 5 | Not in the feature audit | P2 |

## Recommended v2 grouping

1. **v2.0 — Script productivity:** folders/tags, cue syntax + bookmarks/Cues tab, PDF import/export, accessibility pass (#6, #8, #9, #14). Groups A–D are implemented, including the recent-scripts view.
2. **v2.1 — Pro display/control:** external-display Presentation prompter, display presets, movable focus line/outline/scrim, input mappings (#1, #10, #11, #12). **Implemented — see `docs/V21_FEATURE_STATUS.md`.**
3. **v2.2 — Experimental:** OCR import, voice-follow, built-in camera, cloud sync/remote (#2–#5, #13, #15, #16). Next tranche.

### Group A — folders and tags (implemented)

- Data: `app/src/main/java/com/accessoryTools/teleprompter/data/Script.kt`
  (`folder`, `tags`, sanitizers), `ScriptJson.kt` (v3 storage with v2 fallback),
  `ScriptFilter.kt` (combined folder/tag/search/favorites/sort filtering).
- Repository: `data/ScriptRepository.kt` (`setFolder`, `addTag`, `removeTag`,
  `listFolders`, `listTags`, `queryScripts`; atomic writes update the StateFlow).
- UI: `ui/library/LibraryScreen.kt` (adaptive filter bar, card labels, overflow
  actions, folder/tag-aware empty states), `ui/editor/EditorScreen.kt` (compact
  folder/tag row + menu), `ui/FolderTagDialogs.kt` (shared dialogs),
  `MainActivity.kt` (wiring).
- Tests: `app/src/test/java/com/accessoryTools/teleprompter/data/ScriptJsonTest.kt`,
  `ScriptFilterTest.kt`. User-facing labels and verification notes:
  `docs/V2_FEATURE_STATUS.md`.

### Group B — cue syntax, bookmarks and the Cues tab (implemented)

- Data/parser: `data/Cue.kt` (`Cue`, `CueType`, `parseCues`, `CueSummary`,
  safe handling of malformed markers), `data/Script.kt` (`Bookmark`,
  `sanitizeBookmarkLabel`, `bookmarkProgress`), `data/ScriptJson.kt`
  (v4 storage with v2/v3 read fallback).
- Repository: `data/ScriptRepository.kt` (`addBookmark`, `removeBookmark`,
  `updateBookmarkLabel`; atomic writes and StateFlow updates; duplicate, backup
  and restore carry bookmarks).
- Prompter: `prompter/PrompterMath.kt` (character-offset → seek math),
  `prompter/WordWrap.kt` (source-index mapping through wrapping),
  `prompter/CueStyledText.kt` (note dim/hide, bold and heading spans),
  `prompter/PrompterStage.kt` (styled visible-only renderer),
  `prompter/PrompterSession.kt` (cue parsing, pause timers, auto-resume,
  Play override, bookmark/cue seeking), `data/StageSettings.kt`
  (`notesHidden`).
- UI: `ui/editor/EditorScreen.kt` (Add bookmark at the text cursor, bookmark
  list with Jump/Rename/Remove, live cue summary), `ui/StageScreen.kt`
  (Cues tab, "Paused — cue" indicator), `MainActivity.kt` (wiring and script
  loading).
- Tests: `app/src/test/java/com/accessoryTools/teleprompter/data/CueParserTest.kt`,
  `ScriptBookmarkJsonTest.kt`, `prompter/CueSeekMathTest.kt`. Device evidence
  and exact UI strings: `docs/V2_FEATURE_STATUS.md` and
  `/home/ubuntu/v2-tests/cues/REPORT.md`.

### Group C — PDF import and export (implemented)

- Import: `data/PdfText.kt` extracts text from uncompressed and `/FlateDecode`
  (optionally ASCII85/ASCIIHex-wrapped) content streams using only the JDK/Kotlin
  standard library. Bounded by `MAX_IMPORT_BYTES` (25 MB), per-stream and total
  decoded-byte caps, a stream cap and an 8-second time budget. Password-protected,
  scanned/image-only, corrupted and oversized files get friendly
  `ScriptImportException` messages. `data/ScriptImporter.kt` dispatches
  `application/pdf` to this extractor; the import picker and both
  `ACTION_SEND`/`ACTION_VIEW` filters now accept `application/pdf`.
- Export: `data/PdfPagination.kt` (pure layout math) + `data/PdfExporter.kt`
  (`android.graphics.pdf.PdfDocument` + `Canvas.drawText`, A4 595x842 pt,
  title, footer with page numbers, word wrap and long-word breaking).
  `data/ScriptSharing.kt` adds SAF export and FileProvider-based PDF sharing.
- UI: **Export PDF** and **Share PDF** in the editor overflow and in every
  library card overflow/layout variant; no new buttons on compact phones.
- Dependency decision: `com.tom-roush:pdfbox-android:2.0.27.0` resolves from
  Maven and is Apache-2.0, but its AAR is 3.25 MB and its POM pulls
  `bcprov-jdk15to18` (9.34 MB), `bcpkix-jdk15to18` (1.02 MB) and
  `bcutil-jdk15to18` (0.68 MB) — about 14 MB of artifacts for a local-only
  extractor. That is not a reasonable footprint, so no new dependency was
  added. APK-size impact of group C: base debug 47,431,559 → 47,792,111 bytes
  (+360,552 bytes, +0.76%). Trade-offs and font limitations are listed in
  `docs/V2_FEATURE_STATUS.md`.
- Tests: `app/src/test/.../data/PdfTextTest.kt` (10 JVM cases),
  `PdfPaginationTest.kt` (6 JVM cases). Android `PdfDocument` rendering is
  covered by the documented on-device check in `/home/ubuntu/v2-tests/pdf/REPORT.md`.

### Group D — accessibility pass (implemented)

- Shared helpers: `ui/A11y.kt` (`a11yTouchTarget`, `a11yFontScale`, proper WCAG 2.1
  `contrastRatio` / `meetsWcagAa`, `presetContrastWarning`, `a11yLabel`,
  `a11ySemantics`, `a11yFocusRing`) with pure-function JVM coverage in
  `A11yHelpersTest.kt`.
- Semantics: descriptive labels for icon-only controls, context-aware card/menu
  actions, `heading()` on section/app/dialog titles, `liveRegion` + state
  descriptions for "Saved", "Playing"/"Paused — cue", cue countdown, search
  match counts, overlay/lock status and loading indicators; custom
  accessibility actions for stage tap zones, resize handles, ScrubControl
  edit/reset and the overlay drag handle.
- Touch targets: 48dp minimums on chips, text buttons, preset buttons, colour
  swatches, resize handles, font-delete and overlay-bar buttons across compact
  phone, folded foldable, tablet and desktop layouts.
- Font scaling: all app text remains in `sp`; Settings → **Large text** adds a
  1.25x multiplier on top of the system font scale through `LocalDensity`,
  clamped at 2.5x. The XR readable-at-distance 140sp ceiling in
  `PrompterStage.kt` is unchanged.
- Contrast: preset pairs are checked with WCAG AA (4.5:1 normal / 3:1 large)
  and unsafe custom combinations are visibly warned about on the stage.
- Focus: visible high-contrast focus rings, traversal groups for control
  clusters, no `indication = null` on focusable controls, and the existing
  `TrackDialogOpen` shortcut guard preserved on every dialog.
- Verification and evidence: `/home/ubuntu/v2-tests/accessibility/REPORT.md`;
  exact UI strings and limitations in `docs/V2_FEATURE_STATUS.md`.

## Explicitly out of scope for this branch

- Closed-testing bug fixes stay on `main`; this branch is for new major-release work only.
- No XR SDK / spatial panels were added in the baseline; XR remains a verified 2D panel. If spatial XR is wanted, it should be a dedicated follow-up with real XR hardware.
- Ad/consent behavior, store assets, and the existing desktop/XR compatibility layer are baseline features, not v2 work.
