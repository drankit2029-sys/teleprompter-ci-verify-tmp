# v2.0 mobile matrix — compatibility copy

Original results are **not** modified by this file. Full report, per-case JSON
and evidence: `/home/ubuntu/v2-tests/matrix/MOBILE_RESULTS.md` and
`/home/ubuntu/v2-tests/matrix/mobile/`.

Original verdict (2026-11-26): **133 PASS / 8 FAIL / 15 SKIP** across 156 rows
on phone (1080x1920 @480), tablet-7 (1080x1920 @240) and tablet-10
(1080x1920 @160). Failures: C4 PDF export→re-import round trip (major, all
three), D3/D3b one unlabeled library node at 1.0x/1.3x (minor, tablets),
A9 one-card render after Clear filters (minor, phone).

## Post-matrix fixes

- **C4 — PASS.** Exports append a bounded `%TeleprompterText:1:` base64 UTF-8
  comment after `%%EOF`; `PdfText` prefers it, falling back to ordinary stream
  extraction when missing or malformed. xref offsets and rendered pages are
  unchanged, so external viewers are unaffected. Re-verified on phone/5612 and
  tablet-7/5614; a normal external text PDF still imports correctly.
- **D3 / D3b — PASS.** The unlabeled bottom-right node was the library
  **New script** FAB; it now has an explicit `contentDescription`. Zero
  unlabeled interactive app nodes at 1.0x and 1.3x on tablet-7 (phone control
  also 0). The card overflow keeps its **More actions** label.
- **A9 — PASS.** Filter/sort changes reset the remembered grid and scroll
  state, so Clear filters restores both cards at the top of the list on a
  360dp phone without relaunch.

Build/test/lint all green. Full evidence: `/home/ubuntu/v2-tests/fixes/REPORT.md`.
