# Check of lane L7-lines-lists (wave 59)

Checker run 2026-12-26, 15:53 to about 16:45. Tree: (lost with the restart) trees/L7-lines-lists (HEAD 9dfe7a478), left clean.
All scratch is in (lost with the restart) check-L7-lines-lists/.

Words used here:
- "replay": the Mac drawing of the SwiftUI runtime (`mac.sh`). It is not the simulator.
- "device": the recorded simulator picture of wave58-final.
- "own documents": 18 documents I made from corpus documents (`gen.py`, folder `ir/per-test-ir/`), each with a Chrome page that says the same (`html/`), drawn by hidden Chrome at the reference geometry (358 px wide, 16 px picture margin, Inter, line-height 1.25).

## Result in one table

| unit | verdict | what I ran |
|---|---|---|
| U1 hyphen points (iOS) | DEFECT | 16 own words, Chrome / base / lane. Two words that were right are wrong now. |
| U2 raised letter | HOLDS | Android carriers redrawn, numbers equal the note; 5 sup/sub pages unchanged. Code read on both sides. |
| U3 line strut | HOLDS | 5 own documents on both natives against Chrome: 4 exact, two struts on one line not handled on either (as before). |
| U4 marker ends line | HOLDS | Chrome measured: empty inside item is as wide as `1.` without the space (13.34 px), `'x '` marker 8 px, disc 22 px. Twins equal. 8 cssom pages unchanged on Android. |
| U5 item fills its list (iOS) | HOLDS | Full replay: no other list page changes; picture opened. |
| U6 baseline row, replay and rule | HOLDS | Rule checked in Chrome on 48 size / line-height / font cases, 0 differences. Own documents: 30 of 30 underline rows on Chrome's row (base code: 17 of 30 off by 1 or 2). |
| U6 on the simulator | NOT-CHECKED | Cannot be run. Reading plus a logging build: see "U6 on the simulator" below. Open risk. |
| U7 root margin fraction (iOS) | HOLDS | Own headings h1, h2, h4, h5, h6, short h3, two h3: the line below is on Chrome's row in all seven (base: h5 and the double h3 one row off). |
| U8 monospace baseline (Android) | HOLDS | Carrier redrawn 11820 -> 5069 as in the note; test passes with the corpus present. No own counter-example (my Chrome has no pinned monospace font). |
| U9 heading root end (Android) | HOLDS | Six own headings on Chrome's row. Two headings in a row: one row high now (was one row low). |
| U10 exact font size (iOS) | HOLDS | Probe test, 84 font / size cases: drawn width equals the measured width (within the 1 px ceiling), no extra wrap. Own wrap document: every line breaks where Chrome breaks. |
| Swift suite with the corpus | HOLDS | 3069 tests with wave58-final copied in: 1 skipped, 1 failed (BackgroundImageURLTests cache identity, not lane code). |

## Must fix

### U1: a word whose rest was broken like Chrome now overflows unbroken

`GreedyLineBreaker.split` no longer looks up the rest of a cut word (`!word.isRest`). The Mac's dictionary gives some whole words only their first point: `international` -> [2], `extraordinary` -> [2] (asked before every index, `hy3.swift`), while the rests have points (`ternational` -> [3, 5, 9]). Before the lane the rest was looked up and broke; now it overflows.

Executed (4.5ch box, `hyphens: auto`, same shape as hyphenate-character-002):

| word | Chrome | base code | lane |
|---|---|---|---|
| international | in / ter / na / tion / al | in / ter / na / tion / al | in / ternational |
| extraordinary | ex / tra / ordi / nary | ex / tra / ordi / nary | ex / traordinary |
| communication | com / muni / cation | com / muni / cati / on | com / muni / ca / tion |
| responsibility | re / spon / sibil / ity | re / spon / sibi / l / ity | re / spon / si / bili / ty |
| representative | rep / re / sen / tative | rep / re / sen / tati / ve | rep / re / sen / ta / tive |
| strengths | strengths | stre / ngth / s | strengths |
| understanding | un / der / stand / ing | un / der / stan / d / ing | un / der / stand / ing |

Nine more words are the same in all three. So the unit repairs the nonsense cuts (`cati/on`, `stan/d`, `stre/ngth/s`) and breaks two words that were right. Pictures: `hyph-sheet.png`, `hyph-sheet2.png` (Chrome | base | lane).

Repro: `bash W59/mac.sh <lane tree> out hy-stems.txt check-L7-lines-lists/ir` and the same with the shared checkout as the tree; documents `ir/per-test-ir/wpt__zz__hyph.json`, `hyph2`, `hyph3`.

Where: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/GreedyLineBreaker.swift, `split` (the `!word.isRest` guard), with `WordBreakOpportunities.tail`.

## U6 on the simulator (the question of the task)

What the code does: `LineBaselineLayout` reads the first baseline of the label, and when it rounds to another row than Chromium's and is less than 2 px away, moves the label so that the baseline is exactly Chromium's local row. It only runs in WPT capture (pinned boxes).

What I measured with a logging build on the replay (one log line added to `placeSubviews`, removed again):
- The measured value is plain layout arithmetic: rounded ascent plus half of (line height minus rounded ascent and descent). 25 px in 31.25: 24.625. 24 px in 30: 23.5. 32 px in 40: 31.5. 16 in 20: 16.0. 10.72 in 13.4: 10.2. That is Chromium's value before its floor, so the step fires wherever that half-leading has a fraction of a half or more.
- Nothing in this arithmetic depends on the Mac. Same font file, same picture scale 1. So I expect the same measured values on the simulator, and the step to fire there on the same labels, the about 35 "replay only" pages included (step -0.625 on every 25 px list item, -0.5 on 24 px in 30 and on the 84 px dotted lines).
- The note says "on the device nothing should move on them", because the device already shows them right. That does not follow: the device shows the right row from the same fractional baseline, so the two draw a fractional baseline differently. Proof that they differ: in armenian/css3-counter-styles-007 and cambodian-159 the replay of the base code has list items 0, 1, 4, 5, 8, 9 ... one row low and items 2, 3, 6, 7 ... right, a cycle of four that is exactly the fraction of 31.25 px added up; the device has all of them right (table from `all/cap`, macbase and the device pictures, in the session log; rerun with the script in this report's folder).

What follows:
- A label whose box starts on a whole pixel gets a whole-pixel baseline after the step. Every way of rounding draws that on Chromium's row. Safe.
- A label whose box starts on a fraction (list items 2..n of every 31.25 px list, everything below a root margin that U7 now keeps fractional, such as the 19.92 px of an h2 in counter-list-item) still has a fractional baseline after the step, 0.625 px higher than before. If the simulator cuts fractions off where the Mac rounds them, items 2 and 3 of every four go one row HIGH on pages that pass today. If it rounds like the Mac, nothing visible changes.
- Which of the two the simulator does cannot be told from the pictures I have: the 25 px lists, 24 px in 30 and the 84 px lines point to cutting off, text-decoration-inset-009 (31.5, bold) and first-line-line-height-001 (17.5, monospace) point to rounding.

How sure: the rule itself is right (Chrome probe, own documents). That it leaves the about 35 pages untouched on the simulator is NOT established; I would not put it above even odds for the list pages. Probe on the simulator before the gate: armenian/css3-counter-styles-007 (look at items 3, 4, 7, 8), block-ellipsis-003, text-decoration-dotted-001, counter-list-item. Font files are not the risk: the Mac has no Inter of its own, the replay registers the app's files.

## Should know

1. U6 and U7 on the simulator: see above. The replay cannot answer it.
2. U9 (Android): two headings one after the other. The gap between them is corrected by both, so the page below stands one row high (own document head-x2: underline at 182, Chrome 183; without the unit it would be 184). The corpus has no such page.
3. U3: two struts on one line are not taken on either native (own document strut-two: text at row 19, Chrome 83). Same as before the lane.
4. U10 covers the label's own font only. `ScriptFallbackFonts.font(for:size:)`, `TypographyApplier` (declared face), `ListMarkerSymbol` and `UAWidgetView` still call `.custom(name, size:)`, which rounds: a CJK or Armenian run inside an 18.72 px heading is still drawn at 19 px and measured at 18.72. Not new, but the commit title says more than the code does.
5. U10 for a reader with another text size: untested and untestable on Catalyst, as the note says. On the default size the simulator takes the new path.
6. U2 (Android): the removed "named limitation" comment said the raise is wrong for a host in system serif or monospace and for script-fallback faces. That is still so: `DocumentFontTypefaces.ascentEm` answers for fonts of the document only, every other face still gets Inter's ascent. The new comment ("that of the face the paragraph is drawn in") says more than the code does.
7. `UABlockMargin.swift` says "The Kotlin harness table still rounds". After U9 `rootStackMargin` no longer does (only `uaBlockMargins` does). Stale by one commit.
8. Full replay of the final code, my own run: 102 pictures change (note: 108). Eight of them are not in carriers.json and are noise of the replay (gradients, appearance, backdrop-filter-clip-rect, nth-child-of-attr-largedom: identical to the device before and after). No carrier is missing.
9. Worse in the replay than the base replay: line-clamp-001 to -004 (28 to 40 pixels), discard-multicol-003 (6), display-inline-dynamic-001 (4), contain-content-004 (1). The note names the first four and display-inline-dynamic-001. Opened line-clamp-002: first line on Chrome's row, the Mac's serif lines are 33 px apart, the device's 32.
10. Android carriers redrawn by me: text-decoration-color 15778 -> 5214, hanging-punctuation-block-bound-001 11820 -> 5069, boundary-shaping-002 735 -> 366, -006 432 -> 364, marker-text-matches-armenian 843 -> 117, name-case-sensitivity 2131 -> 1842; 21 other pages unchanged (counter-list-item, inherit-computed-001, counter-reset-increment-overflow-underflow, block-ellipsis-030 and -007, inset-005, subelements-002 and -003, scope-pseudo-element, hyphenate-character-002, 8 cssom pages, armenian-006 and -007, cjk-decimal-004). Equal to the note.
11. Kotlin tests of the lane (LineStrutTest, ListMarkerEmptyItemTest, ListMarkerSuffixGapRowSeamTest, SystemFaceLineTest, InlineSpanContentTest, ShiftedSpanLineGrowth*, HeadingRootEndTest, UaBlockMarginsTest) pass with the corpus copied in. The whole Compose suite with the corpus was not run (rule 16).
12. I did not remove fixes to see the tests fail: the note says for every unit that this was seen.
13. No scratchpad path, no stray file, no test-specific branch in the diff. Test names of corpus pages appear in comments and test fixtures only.

## Files in this folder

- `gen.py`, `ir/per-test-ir/`: own documents. `html/`, `chrome/`: Chrome pages and pictures. `shot.mjs`, `p.html`, `p.mjs`: Chrome probes.
- `cmp.py`: rows of long lines and ink boxes, Chrome against a native picture. `tri.py`: pixels unlike the reference for device, base replay, lane replay. `sheet.py`: four-column picture sheets (`s1.png`, `s2.png`).
- `all/`: full replay of the final code; `tri-all.txt`, `score-ios.txt`: its numbers. `zz/`, `zzbase/`, `hy/`, `hybase/`: own documents, lane and base. `watch-*/draw.log`: the logged baselines. `droid/`, `droid2/`: Android pictures.
- `widths.txt`: the font width probe. `swift-all.log`, `kotlin-focus.log`: test runs.
