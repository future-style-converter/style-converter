# wave 63, lane rtl: a sticky box in a right-to-left block

Branch wave63/rtl, one commit (899a915dd). Files: `tools/titan/bidi-sticky-block.mjs` (new, the rule), its test, `bidi-bake.mjs` (`planBidiBake`), one log line in `extract-fixture.mjs`. No runtime file.

## U1 sticky-in-a-right-to-left-block

What was wrong. `bidi-bake.mjs` runs on every page with Hebrew or Arabic letters, `dir`, `direction: rtl` or `unicode-bidi`.
`selectBakeRoots` takes the outermost block with such text ("root"). `planBidiBake` then gives EVERY box inside a root `boxProperties`: `position: absolute` and the px Chrome measured at rest.
That overwrites `position: sticky`. A box that is itself the root keeps its `position`, which is why a bar right under the body always worked and one in a wrapper never did. An English page is hit too: a block with one Hebrew word of its own around a sticky box (r10).

What changed. `leaveStickyBlocks`: a root with a sticky box anywhere strictly inside is no root; its whole block stays as written. A root that is itself the sticky box, and all other roots, are baked as before. The log line says it ("left as written").

Why this way. Three ways drawn on the same 18 pages:
- as it was: the box leaves the page on all three platforms.
- split (keep the chain of the sticky box, bake the parts beside it one by one): sticky mostly right, but the fixed sizes stand in a flow with other letters: r12@300 the text stands 88 px too low on both phones and 0 -> 2170 solid on web; r02 iPhone 16 -> 1049.
- leave the block out (taken): web is Chrome to the pixel on all 18 pages at every position (0/0) except d05, which has no sticky box in effect and did not change.

Numbers (different pixels / solid), scrolled:
| page | web | iPhone | Android |
|---|---|---|---|
| s115@300 | 25160/23940 -> 0/0 | 25160/23940 -> 91/0 | 25160/23940 -> 203/29 |
| k047@300 | 16404/15704 -> 0/0 | 16500/15704 -> 211/4 | 16549/15712 -> 311/29 |
| c10@300 | 12877/11882 -> 0/0 | 12877/11882 -> 170/3 | 12877/11882 -> 353/19 |
| c10@0 | 2000/1764 -> 0/0 | 2157/1764 -> 170/3 | 2335/1782 -> 353/19 |

At rest the pages got better too, most of all on Android: the bake puts each piece of a line at Chrome's px, but Android's Hebrew and Arabic letters are wider, so pieces lay over each other and ran out of their boxes (r01, r02, r05, r06, r09, r14). `(11)` in an Arabic line had both brackets the same way round on both phones (r08); justified text and `text-overflow: ellipsis` were lost (q05, q10). All right now.

Proof
- 1435 scored tests: read by this branch, converted, split, `diff -rq` per section against `per-test-ir` of wave62-final: 31 sections, 1435 = 1435 documents, 0 differ. 19 of the tests are baked, none has the new log line.
- The 30 ordinary pages, reader's output with and without the rule: 60 files the same. No page has a sticky box and right-to-left text together (only library-hebrew is right-to-left, and it was refused before already: an underline).
- Test `bidi-sticky-block.test.mjs`: 6 tests, 4 red with the rule switched off, one of them a page in a real browser. No old pin changed.
- `node --test tools/titan/*.test.mjs`: 3076, 0 failures, 61 skipped. `spec-cite-validate`: green.
- Drawn on web, iPhone and Android and looked at beside Chrome: s115, k047, c10, 14 pages of my own (r01 to r14: article, flex, grid, table with `th` and with `thead`, bar at the bottom, nested bars, list heads, box in an English page, absolute badge, floats, side insets, body direction), 9 of the 10 pages of harder things (q01 to q10; q03 by numbers only, did not change) and 6 of 7 with tables and scroll areas (t01 to t07; t02 by numbers only).

## What stays wrong, and what a runtime needs
Things the fixed places used to hide in such a block. All were already so on every right-to-left page the bake refuses (underline, `::before`, `<bdo>`), none is about sticky:
- Android `text-align: left` in a right-to-left block goes right (q05): `TypographyExtractor.extractTextAlign` maps `left` to `TextAlign.Start` and `right` to `End`. Needs `Left` and `Right`; look at the scored pages first.
- iPhone `rotate()` in a right-to-left block turns the other way, and the move goes left (q04): 62.65 of the backlog, now seen in a picture. Before the change the box was wrong as well (too high and too far down).
- iPhone `text-indent` in a right-to-left paragraph of several lines is lost (q05). Seen in the picture, cause not looked for.
- Android: the text of an `<input>` in Hebrew has its letters in the wrong order, and the field is lower than Chrome's and starts left (q09). Before: right order, also at the left. The iPhone was wrong there before and is right now.
- Android breaks some lines elsewhere (wider letters): r05, r12, q02, q06. Its own text layout, no overlap any more.

Not touched, same before and after:
- t01, t03: a Hebrew cell in an English table (the cell is its own root): the word stands about 16 px too low on both phones, also in a sticky head. An absolute child of a cell is counted from the middle of the cell instead of its padding edge. The head itself sticks.
- A sticky bar that is itself the root stays baked: on Android its text stands some px too far right (r14, k047 black bar), as in every baked block.
- The bake is worse than no bake for ordinary right-to-left text on Android and, for brackets and justified text, on the iPhone. Leaving more blocks out changes scored documents, so it needs a wave of its own.

STATUS: COMPLETE
