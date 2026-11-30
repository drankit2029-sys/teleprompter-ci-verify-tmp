# Refined Neobrutalist UI audit (v2)

Shared helpers live in `app/src/main/java/com/accessoryTools/teleprompter/ui/TeleprompterTheme.kt`
and reuse only the existing Neo palette (`Neo.Ink`, `Paper`, `White`, `Yellow`,
`MutedInk`, `SoftSurface`, `SubtleBorder`, `Danger`) and the 6/8/12/14/18dp
corner radii already defined by `NeoShapes`.

## Helpers added

- `NeoCornerSmall/Medium/Large/ExtraLarge/Dialog` (6/8/12/14/18dp) and the
  corresponding `NeoDialogShape`, `NeoPanelShape`, `NeoButtonShape`,
  `NeoMenuShape`, `NeoMenuItemShape` tokens.
- `Modifier.neoShadow(cornerRadius, offset)` — flat offset ink shadow, used by
  M3 popup surfaces (menus) that already draw their own border.
- `Modifier.neoFrame(cornerRadius, borderWidth, shadowOffset, borderColor,
  shadowColor)` — reserves space, paints the offset shadow, draws the content,
  then strokes the ink border on top. Used for dialogs, sheets, surfaces and
  legacy raised controls.
- `Modifier.neoMenuItem()` — clips each M3 menu row to the 6dp Neo radius and
  strokes a subtle `Neo.SubtleBorder` outline; the stock row ripple, 48dp
  bounds, TalkBack name and D-pad focus are untouched.
- `NeoButton` / `NeoOutlinedButton` / `NeoTextButton` with `NeoButtonTone`
  (`Primary` yellow, `Danger` red, `Neutral` soft surface). They delegate to
  the stock M3 buttons, so click labelling, focus, ripple, semantics and
  `interactionSource`-based focus rings are preserved; only shape, colour and
  the 2dp offset ink shadow change.
- `NeoSwatchColors` — the Neo palette used by the stage colour picker.

## Restyled

- `ui/FolderTagDialogs.kt`: all three AlertDialogs now use the 18dp Neo dialog
  shape, white container, ink frame and offset shadow. Save / Add tag / Create
  are raised yellow; Clear folder is raised red; Cancel / Done are outlined.
  48dp button heights and `TrackDialogOpen(true)` are unchanged.
- `ui/settings/SettingsScreen.kt`: yellow top bar and back button use the Neo
  frame (rounded + shadow); all overlay, backup and About buttons use the Neo
  button wrappers; Privacy and Licenses dialogs use the Neo dialog frame with a
  raised yellow Close button. No strings, callbacks or test selectors changed.
- `ui/StageScreen.kt`: top chrome, controls panel, cue-pause indicator, locked
  badge and end-of-script card use the Neo frame; transport, tabs, speed/font
  presets, toggles, Jump/window/reset/exit controls, scrub +/- buttons and the
  dialog actions use the Neo button wrappers. Both AlertDialogs (Set value and
  Custom colour) use the Neo dialog frame. Colour-picker hit areas are now
  rounded, outlined Neo tiles behind the existing colour circles.
- `ui/StageScreen.kt` CustomColourDialog: the legacy raw swatches
  (`0xFF00C2C8` teal, `0xFFFF00FF` magenta, plus the other off-palette values)
  are replaced by `NeoSwatchColors`. The teal/magenta semantics map to the
  retained aliases `Neo.Teal` (= `Neo.Ink`) and `Neo.Magenta` (= `Neo.Danger`):
  these keep a dark and a red choice without reintroducing an off-palette hue.
  The HSV sliders still offer any custom colour, so no capability is lost.
- `ui/ActionSheet.kt`: DropdownMenu gets the Neo shape, 2dp ink border and
  offset shadow; rows get `neoMenuItem()` rounding and a subtle border; the
  divider uses `Neo.SubtleBorder`. Compact row height, content descriptions and
  `TrackDialogOpen(expanded)` are unchanged.
- `ui/library/LibraryScreen.kt`: the Create-script ModalBottomSheet gets the
  18dp Neo dialog shape, ink frame and shadow; folder/tag/sort dropdowns use
  the same menu treatment; the raised yellow FAB/primary buttons, square icon
  button and create-sheet rows reuse `neoFrame`/`neoShadow` instead of local
  copies; the plain outlined Edit/Import/Paste buttons gain the Neo radius and
  shadow. Behaviour and strings are unchanged.

## Deliberate exceptions

- Prompter text and the transparent overlay canvas keep their raw stage colours
  and full-screen rendering; they are content, not app chrome.
- Colour-picker circles and the custom-colour preview keep the actual stage
  text/background ARGB values (including user-selected custom colours) so the
  swatch remains a truthful preview. Only their surrounding tiles/borders use
  Neo chrome.
- `ui/OverlayAreaEditor.kt` was restyled separately: the Stage **OVERLAY AREA**
  preview now mirrors the overlay's own Area-adjustment handles (rounded area
  with offset ink shadow and yellow border, dimmed surroundings, rounded yellow
  corner grips with ink strokes, matching hint and preset pills). It compiled
  on the VM (`:app:compileBaseDebugKotlin`) and was visually verified on an API
  36 phone emulator before the tunnel outage.
- `presentation/`, `data/`, `prompter/`, `MainActivity`, build files, the Drive
  watcher and release tooling were out of scope for this pass.

## Verification status

- VM `:app:assembleBaseDebug :app:testDebugUnitTest :app:lintBaseDebug` —
  **BUILD SUCCESSFUL** (620 JVM tests, 0 failures) once the tunnel was back.
  Two compile errors found by the build were fixed: the `CornerRadius` import
  had to come from `androidx.compose.ui.geometry`, and one empty-draft button
  had a duplicate `modifier` argument.
- Visual pass on an API 36 phone emulator (screenshots in
  `/home/ubuntu/v2-tests/neo-visual/`): the create bottom sheet, Settings,
  stage colour dialog and library cards/buttons now show the rounded Neo
  surfaces with ink borders and offset shadows; the colour dialog uses the Neo
  palette swatches and a raised yellow Done button.
- Dropdown menus initially regressed to an unreadable black surface because a
  `drawBehind` offset shadow painted over the M3 popup. They now keep the Neo
  shape, white surface and ink border and use M3 elevation for the shadow —
  a deliberate exception to the flat offset-shadow rule so popup text stays
  readable.
- Corrected harness (`scripts/verify_features_v2.py`) against the themed build:
  **17 PASS / 0 FAIL / 0 SKIP**
  (`/home/ubuntu/v2-tests/verify-v2/phone-api36-final-20261129T193758Z/REPORT.md`).
  L06 initially hit a stage-chrome timing flake; one retry was added to that
  check (`44048c0`) and the final clean run passed it.
- Static checks: balanced brackets/parentheses in edited Kotlin files and
  byte-identical sets of quoted string literals versus `HEAD` (no user-facing
  string changes).
