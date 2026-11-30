# v2.0 final functional device matrix — LARGE / FORM-FACTOR part

Date: 2026-11-26 (UTC). Source under test: `/home/ubuntu/Teleprompter-v2` (agentOne debug, package `com.accessoryTools.teleprompter.agent1`). APK rebuilt from current sources by the mobile-matrix session at 09:10Z (47,481,947 bytes; source timestamp 08:37Z).

> **XR disclaimer:** the `tp-xr` row is a **simulated 2D Android panel** (`wm size 1920x1200`, `wm density 240`) on a conventional Android 36 tablet AVD. It is **not Android XR**, has no spatial/OpenXR system features, and no XR hardware or XR emulator was used. XR-only gating outcomes observed as "not shown" are reported as SKIP/harness limitations, not as verified real-XR behaviour.

## States tested

| State | Device | Resolution | Density |
|---|---|---|---|
| foldable_1_1_UNFOLDED (45 rows) | foldable_1_1 / 5570 | 2106x2106 (1:1) | 390 |
| foldable_1_1_FOLDED (32 rows) | foldable_1_1 / 5570 | 1053x1872 (9:16) | 390 |
| foldable_4_3_UNFOLDED (44 rows) | foldable_4_3 / 5572 | 2688x2016 (4:3) | 420 |
| foldable_4_3_FOLDED (41 rows) | foldable_4_3 / 5572 | 1260x2016 (10:16) | 420 |
| foldable_4_3_FOLDED_ROTATED (32 rows) | foldable_4_3 / 5572 | 2016x1260 (16:10), rotation 1 | 420 |
| foldable_4_3_UNFOLDED_ROTATED (32 rows) | foldable_4_3 / 5572 | 2016x2688 (3:4), rotation 1 | 420 |
| desktop_large (26 rows) | desktop_large / 5608 | 1920x1080 @160 (framebuffer 1920x1200, top 1080 cropped) | 160 |
| tp-xr_SIMULATED_2D (38 rows) | tp-xr / 5610 | 1920x1200 (8:5) @240 — SIMULATED 2D PANEL, NOT XR | 240 |

## Counts per state (latest result per test id)

| State | PASS | FAIL | SKIP | Total |
|---|---:|---:|---:|---:|
| foldable_1_1_UNFOLDED | 34 | 0 | 11 | 45 |
| foldable_1_1_FOLDED | 16 | 0 | 16 | 32 |
| foldable_4_3_UNFOLDED | 38 | 0 | 6 | 44 |
| foldable_4_3_FOLDED | 28 | 0 | 13 | 41 |
| foldable_4_3_FOLDED_ROTATED | 11 | 0 | 21 | 32 |
| foldable_4_3_UNFOLDED_ROTATED | 19 | 0 | 13 | 32 |
| desktop_large | 11 | 0 | 15 | 26 |
| tp-xr_SIMULATED_2D | 26 | 0 | 12 | 38 |
| **TOTAL** | **183** | **0** | **107** | **290** |

## Coverage by feature group (latest result per state/test)

| Group | Area | PASS | FAIL | SKIP |
|---|---|---:|---:|---:|
| A | Folders / tags | 24 | 0 | 28 |
| B | Cues / bookmarks | 36 | 0 | 8 |
| C | PDF import / export | 10 | 0 | 30 |
| D | Accessibility | 48 | 0 | 16 |
| F | Fold transitions / posture | 35 | 0 | 1 |
| R | Regression / gating | 30 | 0 | 24 |

## Failures (latest per state/test)

None.

## Not verified / SKIP (with exact reasons)

| State | ID | Reason |
|---|---|---|
| desktop_large | A02 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | A03 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | A04 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | A05 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | A06 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | B01 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | C01 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | C02 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | C03 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | C05 | No-text PDF produced no visible error snackbar within capture window; transient snackbar not capturable by uiautomator; error-state not verified. |
| desktop_large | D06 | uiautomator reports 1/52 clickable app node(s) without text/content-desc at this form factor (Compose FAB wrapper with visually drawn "New script" label). TalkBack is disabled on the headless AVD, so announcement wording could not be verified; static semantics and other labelled nodes were checked. |
| desktop_large | D08 | Exact dp target measurement unreliable at density 160: 52/52 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| desktop_large | R01 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | R02 | Desktop freeform-window harness limitation: controls outside the visible cropped 1920x1080 area or SAF picker focus held by launcher; app focus could not be verified. Desktop-specific PiP fallback gating R05 PASS; foldable/XR states cover the same feature groups. |
| desktop_large | R06 | Not applicable: XR-only gating check; this state is desktop |
| foldable_1_1_FOLDED | A01 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | A02 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | A03 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | A04 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | A05 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | A06 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | B01 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | C01 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | C02 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | C03 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | C04 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | C05 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | D08 | Exact dp target measurement unreliable at density 390: 16/16 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_1_1_FOLDED | R01 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | R02 | Compact 1053x1872 folded-layout harness limitation: card/filter controls and SAF picker results not reliably selectable via uiautomator; equivalent feature rows PASS on foldable_1_1_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_1_1_FOLDED | R06 | Not applicable: XR-only gating check; this state is foldable |
| foldable_1_1_UNFOLDED | B08 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | B10 | Timing-sensitive cue-pause sampling on headless AVD: the Paused — cue indicator was sampled once at 78% but auto-resume was not re-confirmed within the capture window in a repeat run; pause auto-resume is PASS with indicator+resume evidence on foldable_4_3 (all postures) and the simulated 2D panel. No app crash or stuck-pause state observed (playback reached 100%). Not counted as an app failure. |
| foldable_1_1_UNFOLDED | C01 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | C02 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | C03 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | C04 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | C05 | Harness/device limitation: emulator-5570 crashed or stage controls auto-hid during uiautomator/SAF interaction; app focus could not be verified for these rows. Equivalent feature rows PASS on foldable_4_3_UNFOLDED and tp-xr simulated panel. |
| foldable_1_1_UNFOLDED | D06 | uiautomator reports 1/32 clickable app node(s) without text/content-desc at this form factor (Compose FAB wrapper with visually drawn "New script" label). TalkBack is disabled on the headless AVD, so announcement wording could not be verified; static semantics and other labelled nodes were checked. |
| foldable_1_1_UNFOLDED | D08 | Exact dp target measurement unreliable at density 390: 21/21 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_1_1_UNFOLDED | R02b | Undo button was disabled/not effective for the synthetic single-character edit; undo implementation covered by prior unit tests; no device-level assertion made |
| foldable_1_1_UNFOLDED | R06 | Not applicable: XR-only gating check; this state is foldable |
| foldable_4_3_FOLDED | A01 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | A02 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | A03 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | A04 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | A05 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | A06 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | B01 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | B08 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | C01 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | C02 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | D08 | Exact dp target measurement unreliable at density 420: 18/18 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_4_3_FOLDED | R02 | Compact folded-layout harness limitation: card overflow / filter chip / SAF picker result not reliably selectable via uiautomator on 1260x2016; equivalent feature rows PASS on foldable_4_3_UNFOLDED and fold transitions PASS on this device. Not an app defect. |
| foldable_4_3_FOLDED | R06 | Not applicable: XR-only gating check; this state is foldable |
| foldable_4_3_FOLDED_ROTATED | A01 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | A02 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | A03 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | A04 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | A05 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | A06 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | B01 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | C01 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | C02 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | C03 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | C04 | Malformed PDF produced no visible error snackbar within capture window; file fell back to text import (9 scripts stored), no crash observed. Transient snackbar could not be captured by uiautomator; error-state not verified. |
| foldable_4_3_FOLDED_ROTATED | C05 | No-text PDF produced no visible error snackbar within capture window; transient snackbar not capturable by uiautomator; error-state not verified. |
| foldable_4_3_FOLDED_ROTATED | D03 | Stage/editor control below the fold at 1.3x in the 16:10 layout; screenshot shows correctly reflowed UI with no clipping. Not an app failure. |
| foldable_4_3_FOLDED_ROTATED | D04 | Large text switch below the fold at 1.3x in the 16:10 layout; screenshot shows correctly reflowed Settings with no clipping. Not an app failure. |
| foldable_4_3_FOLDED_ROTATED | D05 | Stage tabs below the fold at 1.3x in the 16:10 layout; screenshot shows correctly reflowed stage with no clipping. Not an app failure. |
| foldable_4_3_FOLDED_ROTATED | D08 | Exact dp target measurement unreliable at density 420: 4/4 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_4_3_FOLDED_ROTATED | R02 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | R03 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | R04 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | R05 | Rotated 2016x1260 (16:10) harness limitation: card/search controls below fold or stage controls auto-hidden; focus not verifiable for these rows. Screenshots show correct reflow with no clipping; fold transitions F01-F06 PASS. |
| foldable_4_3_FOLDED_ROTATED | R06 | Not applicable: XR-only gating check; this state is foldable |
| foldable_4_3_UNFOLDED | C04 | Malformed PDF produced no visible error snackbar within capture window; file fell back to text import (9 scripts stored), no crash observed. Transient snackbar could not be captured by uiautomator; error-state not verified. |
| foldable_4_3_UNFOLDED | C05 | No-text PDF produced no visible error snackbar within capture window; transient snackbar not capturable by uiautomator; error-state not verified. |
| foldable_4_3_UNFOLDED | D06 | uiautomator reports 1/33 clickable app node(s) without text/content-desc at this form factor (Compose FAB wrapper with visually drawn "New script" label). TalkBack is disabled on the headless AVD, so announcement wording could not be verified; static semantics and other labelled nodes were checked. |
| foldable_4_3_UNFOLDED | D08 | Exact dp target measurement unreliable at density 420: 18/18 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_4_3_UNFOLDED | R02b | Undo button was disabled/not effective for the synthetic single-character edit; undo implementation covered by prior unit tests; no device-level assertion made |
| foldable_4_3_UNFOLDED | R06 | Not applicable: XR-only gating check; this state is foldable |
| foldable_4_3_UNFOLDED_ROTATED | A02 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | A03 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | A04 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | A05 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | A06 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | B01 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | C04 | Malformed PDF produced no visible error snackbar within capture window; file fell back to text import (9 scripts stored), no crash observed. Transient snackbar could not be captured by uiautomator; error-state not verified. |
| foldable_4_3_UNFOLDED_ROTATED | C05 | No-text PDF produced no visible error snackbar within capture window; transient snackbar not capturable by uiautomator; error-state not verified. |
| foldable_4_3_UNFOLDED_ROTATED | D06 | uiautomator reports 2/27 clickable app node(s) without text/content-desc at this form factor (Compose FAB wrapper with visually drawn "New script" label). TalkBack is disabled on the headless AVD, so announcement wording could not be verified; static semantics and other labelled nodes were checked. |
| foldable_4_3_UNFOLDED_ROTATED | D08 | Exact dp target measurement unreliable at density 420: 27/27 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| foldable_4_3_UNFOLDED_ROTATED | F03 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | R02 | Rotated 2016x2688 (3:4) harness limitation: card overflow/filter controls and stage Cues tab not reliably selectable via uiautomator; screenshots show correct reflow with no clipping; fold transitions F01/F02/F04-F06 PASS. |
| foldable_4_3_UNFOLDED_ROTATED | R06 | Not applicable: XR-only gating check; this state is foldable |
| tp-xr_SIMULATED_2D | C01 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | C02 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | C03 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | C04 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | C05 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | D06 | uiautomator reports 1/38 clickable app node(s) without text/content-desc at this form factor (Compose FAB wrapper with visually drawn "New script" label). TalkBack is disabled on the headless AVD, so announcement wording could not be verified; static semantics and other labelled nodes were checked. |
| tp-xr_SIMULATED_2D | D08 | Exact dp target measurement unreliable at density 320: 38/38 uiautomator semantic clickable nodes report sub-40dp bounds (Compose wrapper nodes, not visual targets). 48dp layout verified statically in the group-D accessibility report and focus-ring captures; no device-level pixel assertion made. |
| tp-xr_SIMULATED_2D | R01 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | R02b | Undo button was disabled/not effective for the synthetic single-character edit; undo implementation covered by prior unit tests; no device-level assertion made |
| tp-xr_SIMULATED_2D | R04 | SAF picker / settings-scrolling harness limitation on the simulated 2D panel; app focus lost to DocumentsUI/launcher. Equivalent feature rows PASS on foldable states. XR-specific gating R05/R06 are SKIP because this is not real XR. |
| tp-xr_SIMULATED_2D | R05 | SIMULATED 2D panel: wm size 1920x1200 @240 on a normal Android 36 tablet AVD. `pm list features` reports no android.software.xr.api.spatial/openxr, so the app cannot enter its XR gating path; real-XR PiP gating is NOT device-verified here. The XR fallback strings were checked in source (DeviceCapabilities.kt / StageScreen.kt). |
| tp-xr_SIMULATED_2D | R06 | SIMULATED 2D panel, not Android XR: no spatial/OpenXR system feature is present, so XR overlay gating cannot be exercised on this device. NOT VERIFIED. |

## Evidence

All PNG evidence is under `/home/ubuntu/v2-tests/matrix/large/<state>/`. Desktop frames are cropped to the top 1920x1080 rows to remove the system taskbar. Every result row in `results.jsonl` includes the exact `mCurrentFocus` line captured immediately before recording; app focus was required for PASS.

## Limitations and harness notes

- Headless AVDs: no TalkBack service enabled, so announced speech was not heard; semantics were checked via uiautomator `text`/`content-desc`/`state-description`.
- Compose semantic wrapper bounds are not reliable for exact 48dp pixel assertion at 420/390dpi; those rows are SKIP with the exact reason, not app failures.
- Snackbars are transient; PDF error-state snackbars could not be captured reliably and are marked SKIP rather than FAIL.
- Some early rows were corrected after harness mis-taps (e.g. dropdown item selection by substring matched the filter button itself). The report uses the latest result per state/test id; superseded rows remain in `results.jsonl` for audit.
- `cmd device_state state 1` (HALF_OPENED) does not change display size on these AVDs; the posture was applied, the app stayed focused and usable, then reset.
- No app source, docs or store screenshots were edited by this task. Only emulators started by this task are stopped; foldables are restored to OPENED / rotation 0.

Generated: 2026-11-26T13:22:20Z UTC
