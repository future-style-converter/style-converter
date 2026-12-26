TREE: $LAB/trees/L31-clamp-ellipsis

# Wave 58 — lane L31-clamp-ellipsis (audit findings A9.9, A9.10)

Branch `wave58/L31-clamp-ellipsis`, three commits on `campaign/wave58`:

| unit | commit | runtimes |
|---|---|---|
| U1-clamped-run | 93dc2c10 | Compose (wrapping and non-wrapping runs), SwiftUI (non-wrapping runs) |
| U2-unbroken-piece | c9bf2ffc | Compose, SwiftUI |
| U3-clamp-handoff | 24f4f4a5 | Compose, SwiftUI |

All three act in the composed capture only (the fixture baselines cannot move).
Pictures: css-overflow/line-clamp, 39 pages, replay against replay (mac.sh)
and device against wave57-final (droid.sh). "unlike" = pixels unlike the
reference, before -> after.

## U1-clamped-run

Wrong: css-overflow-4 §4.2 puts the block ellipsis at the end of the last line
before the clamp, hiding content of that line at soft wrap opportunities until
it fits. Compose ran that rule only when the pre-break had fired for another
reason, and never for `pre` / `nowrap` runs; elsewhere the platform's ellipsis
cut mid-word or drew none. SwiftUI returned a `pre` / `nowrap` run unchanged,
and `.lineLimit` draws no marker on a line that does not wrap.

Changed: new `ClampedRunLines` (Kotlin + Swift). Compose `PreBreakPipeline.preBreak`
asks it first: wrapping runs are folded by GreedyLineBreaker and cut by
`clampLines`; `pre` / `nowrap` runs have one line per newline, marker behind
the whole last line or alone. SwiftUI: the `pre` / `nowrap` half, in
PlaceholderLabel. `Clamp.followed` is added here (read only; U3 writes it).
Declines of a wrapping run under a drawn clamp, each logged once per reason
(`LineClamp` tag): right / center alignment (a cut run is drawn at its own
width), preserved spaces, dictionary hyphenation, an inline atom.

Pictures seen (ref | before | after):
- iOS 013, 014, 017: second line was the whole overlong text, now `…` alone as in the reference. unlike 2002 -> 778 each.
- Android 013, 014, 017: same, 2010 -> 1026. 016: `uncharacteristicall…` -> `…` alone, 1121 -> 674.
- Android 001: `room unc…` -> `room…`, 2088 -> 2026. 026: no marker -> `walked…`. 029, 030: `123 …` / `123-…` -> `123…` in both boxes.
- Android 004, 005, 006: third line `Line ..` -> `Line 3…` (the reference text). The count goes UP by about 60 (1330 -> 1392, 1391 -> 1451): the marker's glyph is now there but a little off the reference's; the picture is the better one.
- Android line-clamp-001, -004: no marker -> `Line 4…` (count +8, same reason).
- Android 032.tentative: red hanging boxes gone in box 1 and 3, markers drawn, 6883 -> 5938. On the first run box 2 (right aligned) was drawn at the left: wrong; the start-alignment decline fixes that (second run, below: 6032).
- iOS: 37 of 39 pages byte-identical or changed as listed here and under U2/U3; 002 differs by 4 pixels of value 1 (noise); its picture is WRONG before and after (a fourth line shown, no marker — see "Dropped / not built").
- Still wrong on Android although the clamp path runs for them (carriers, pictures unchanged): block-ellipsis-002, -003, -009 and line-clamp-005, -006, -007 (see "Dropped / not built").

Cells expected to pass: none promised. The pictures are right in the clamp; whether the cell crosses the bar depends on the rest of the page.
Pictures corrected: android 001, 004, 005, 006, 013, 014, 016, 017, 026, 029, 030, line-clamp-001, line-clamp-004; ios 013, 014, 017.

Risk: the greedy fold and Minikin can disagree on where a wrapping line ends; on a run where they do, the cut line differs from the lines above by a word. 032 box 3 is no longer justified once cut (reference: justified).

## U2-unbroken-piece

Wrong: a piece of a line with `white-space: nowrap | pre` made the paragraph
fold refuse the whole line (`member-prop:WhiteSpace`), so the line was drawn as
stacked blocks; the words of the piece and the clamp's marker were lost. An
empty `<wbr>` in a `pre` host cut the text in two boxes the same way.

Changed: new `UnbrokenMembers` (Kotlin + Swift), one line each in the two
renderers' rewrite chains. The piece's spaces become U+00A0 and its
declaration is removed, so the fold takes it. An empty `<wbr>` of a host that
itself declares `nowrap` / `pre` is dropped and the neighbouring texts joined.

Pictures seen:
- iOS 027: no marker -> `walked…` (the count 2497 -> 2502 is glyph noise; the text is the reference's). iOS 031: `gathering,` -> `gathering, walked into the room  …`, 1735 -> 1566. iOS 015.tentative: -> `…` alone, 2002 -> 778.
- Android 027: no marker -> `walked…`. Android 031: `walked into the room  …` drawn, 2085 -> 2025.
- Android 015.tentative: -> `…` alone, 2010 -> 1026 (second run).

Pictures corrected: ios 015.tentative, 027, 031; android 015.tentative, 027, 031.
Radius: the three pages only (census over the 1435 wave57-final documents; `<wbr>` members exist in 015 only).

## U3-clamp-handoff

Wrong: a clamp whose lines are in block children only capped the height: right
lines, no marker (012).

Changed: new `ClampHandoff` (Kotlin + Swift), one line each in the rewrite
chains: the first block with content gets the clamp, with `followed` when
content stands behind it, and draws the marker by U1's rule
(`clampLines` cuts a run that exactly fills the clamp when followed).

Pictures seen: 012 on both: `…ellipsis here` -> `…ellipsis…`, iOS 1325 -> 1198, Android 1528 -> 1426. 011 (the other carrier: must show no marker) unchanged on both.
Pictures corrected: ios 012, android 012.

## Late changes, seen on the second Android run

- Start-alignment decline (in U1): 032 box 2 is right aligned again with the platform's ellipsis (as before the wave, red hanging box still there); boxes 1 and 3 keep their markers. 6883 -> 6032.
- `<wbr>` drop (in U2): Android 015.tentative now shows the marker alone on line 2, 2010 -> 1026.
- All other pages identical to the first Android run.

## Tests: what was run, what was seen failing

Run green in the corrections pass: the four Kotlin classes below (47 tests with
PreBreakPipelineTest; l31/kt3.log) and the three Swift classes (14 tests,
TEST SUCCEEDED; l31/sw3.log). Seen failing: the Kotlin ones, by the lane's
checker (ClampedRunLines call removed: every ClampedRunLinesTest except "a run
that fits its clamp" and "a kept line that needs a break inside a word", plus
the rewritten pin; `resolve` answering its argument: all three ClampHandoffTest
and the 015 / 027 / 031 UnbrokenMembersTest) and, for the two tests added in
the corrections, by me (see Corrections). The Swift classes were NOT seen
failing (rule 20). The one-line change that must make each fail:
- Kotlin `typography.wrapping.ClampedRunLinesTest` — delete the `ClampedRunLines.lines(...)?.let { return ... }` call in `PreBreakPipeline.preBreak`; the "right or center" test: pass `startAligned = true` inside `ClampedRunLines.soft`.
- Kotlin `PreBreakPipelineTest.theClampAloneFiresAndPlacesTheMarker` (rewritten pin, was `theClampAloneNeverFires`) — same deletion.
- Kotlin `typography.inline.UnbrokenMembersTest` — `UnbrokenMembers.resolve` returns its argument.
- Kotlin `typography.inline.ClampHandoffTest` — `ClampHandoff.resolve` returns its argument; the marker test: do not pass `clampFollowed` on in `preBreak`.
- Swift `ClampedRunLinesTests` — `ClampedRunLines.hard` returns nil.
- Swift `UnbrokenMembersTests` — `UnbrokenMembers.resolve` returns nil.
- Swift `ClampHandoffTests` — `ClampHandoff.resolve` returns nil; the marker test: `exactlyFull = false` in `GreedyLineBreaker.clampLines`.

## Dropped / not built

- 022 (host text stacked with an inline-block): the line count needs layout. Lane L11's ClampCut counts it from the document.
- Hosts whose clamped lines are spread over own text plus a block child or `<br>` members (the clamp element has text AND runs, so neither U1's run rule nor U3's handoff owns it). Still wrong, not traced by this lane, pictures opened after the corrections:
  - line-clamp-005, -006, -007, both natives: the right lines, no marker behind `Line 3` / `Line 5` (the host has runs and one block child).
  - block-ellipsis-002 (three `<br>` members): Android shows three lines without the marker; the Mac replay shows a FOURTH line and no marker.
  - block-ellipsis-003 (one child run), Android: the third line is cut through its glyphs, no marker.
  - block-ellipsis-009 (`<br>` + child run), Android: a fourth line shown, no marker.
  - In general the lines of a second or later block: their share of the clamp is known only after layout; they keep the height cap, no marker.
  (023 no-ellipsis, 024 empty-string marker and 028 soft hyphens have no children at all and their clamps are drawn right: they were named here by mistake.)
- SwiftUI wrapping runs: already cut by the existing pre-break (`drawnClamp`); nothing to add. iOS 001, 016, 026, 029, 030 unchanged and right in the clamp.
- Right / center aligned wrapping runs on Android (032 box 2): keep the platform's ellipsis; needs the cut run drawn at the box width.

## For the merge / next wave

- Lane L11 (ClampCut) removes LineClamp where it bakes the marker into the text: my three mechanisms are then inert on those elements (no clamp to read). Both lanes add lines to the Compose `.let` rewrite chain and the Swift `body` chain; mine sit right behind `TableCaptionWrapper.resolve` (Kotlin) and before the FieldsetBox branch (Swift). Order between the two lanes' rewrites does not matter.
- Lane L10 edits InlineRunFold / InlineRunFlow / InlineSpanRing: not touched here. If L10 makes the fold accept `white-space` members itself, UnbrokenMembers' nowrap/pre half becomes redundant (not harmful).
- Fixture baselines: none move (capture-gated).

## Corrections (after the independent check)

All six reported defects reproduced; none was wrong. Folded into the unit commits (autosquash).

1. U1, false "seen failing" headers (must-fix): text only. ClampedRunLinesTest.kt now states what the checker saw; ClampedRunLinesTests.swift (and the other two Swift classes) say "Run green here, not seen failing". The two other Kotlin headers were brought in line too.
2. U1, silent declines (must-fix): `ClampedRunLines.lines` now logs every decline once per reason (`warnOnce(reason)`: preserved spaces, dictionary hyphenation, an inline atom, right / center alignment). Note text above corrected.
3. U3, wrong list of what is still wrong (must-fix): census confirms 023 / 024 / 028 have no children; the pictures of 002, 003, 009 (Android), 002 (Mac replay) and line-clamp-005/-006/-007 (both) opened and are wrong as the checker says. "Dropped / not built" rewritten; U1's picture list now says those carriers stay wrong.
4. U3, false decline log on SwiftUI (minor, fixed): `ClampHandoff.resolve` returns without logging when the first block already carries `LineClamp`, both twins. Reproduced: "no plain block" 1 line in mac2/draw.log, 0 in mac3/draw.log.
5. U3, out-of-flow siblings counted as content behind the first block (minor, fixed): `outOfFlow` (Position absolute / fixed, Float not none) left out of `followed`, both twins. New test "012 - a second block out of the flow is no content behind the first" (Kotlin + Swift); Kotlin seen failing with the filter removed.
6. U2, a piece can still break at a hyphen (minor, fixed): `mode` refuses a piece holding a hyphen or dash (not U+2011), U+00AD, U+200B, a CJK / Hangul or South-East Asian letter (`breaksWithoutSpace`), with a log line; the stacked drawing stays for it. New test "a piece that can break without a space is left alone" (Kotlin + Swift); Kotlin seen failing with the refusal removed.

Proof of the corrections:
- Kotlin: `:runtime:testDebugUnitTest` on ClampedRunLinesTest, PreBreakPipeline*, UnbrokenMembersTest, ClampHandoffTest: 47 tests, BUILD SUCCESSFUL. With the two new guards removed: exactly the two new tests fail (47 completed, 2 failed).
- Swift (Catalyst): ClampedRunLinesTests, UnbrokenMembersTests, ClampHandoffTests: 14 tests, 0 failures. No Swift mutation tried.
- Picture lab, all 39 pages of css-overflow/line-clamp: mac.sh and droid.sh after the corrections are byte-identical, picture by picture, to the lane's last runs (39 of 39 each): the corrections move no corpus picture, as expected (no corpus page has an out-of-flow sibling or a hyphen in a nowrap piece).
- carriers.json: unchanged (same carriers; no picture moved).

What the next wave needs: the hosts with own text plus `<br>` / block members under a clamp (002, 003, 009, line-clamp-005/-006/-007), cause not traced; 022; right / center aligned wrapping runs on Android; Swift mutations of the three classes.

STATUS: COMPLETE
