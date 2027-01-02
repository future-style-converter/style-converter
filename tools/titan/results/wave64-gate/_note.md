# Wave 64, gate notes

## Opening device run: skipped

The base is `wave63-final`, which measured 82d5b9eec. Wave 63 landed on dev as 71834a24d. No app, converter, page reader, capture script
or scoring rule differs between the two: eleven files do, all docs, records, Swift tests, the name of the run of record and one tooling test.
No browser, compiler or library was upgraded in between.

## First closing run: three cells lost, replaced

`wave64-final` (corpus half only, code ef7f081c0) gained nothing and lost three cells:

| cell | platform | cause |
|---|---|---|
| `css-ui/box-sizing-007`, `-008` | Android | pictures directly in the body now stand in a line of boxes; that line counted a negative side margin once too few, took 4 px for a space of 4.5 px, and asked a picture with only a height for the width of its file |
| `CSS2/floats-clear/adjoining-float-new-fc` | iPhone | a margin that had met the top of its container was counted again when the box below cleared a float |

Seen in the same run without a lost cell, and repaired: margins on table cells (`CSS2/css21-errata/s-11-1-1b-006`, both phones), an
absolute box in a table counted as a row (the same page, Android), words cut in a box with a negative margin and a layer with
`z-index: -1` drawn over the words (iPhone).

**Why the drawings before the run did not show it.** The plan said that no Android picture changes. The script that drew the
scored pages on Android took the descriptions of `wave63-final` when it found no new ones. It now stops instead.

The fixture half of that run was stopped. Nothing of it is used: `wave64-ship` is the run of record, both halves, with the
repaired code.

## Before the second run: drawn again with the repaired code

With the new descriptions, on web, on the Mac and on an Android emulator (code 0d9bd9260):

- 172 scored pages (48 of the 50 with another description, see the end, and every page with lists, floats, columns or grids that the repairs
  can touch) against `wave63-final`: web 0 and Android 0 pictures differ. iPhone: 36 differ by more than one shade. Nearer to the
  reference: `css-display/display-contents-dynamic-fieldset-legend-001`, `css-pseudo/first-letter-with-preceding-new-line`,
  `css-text-decor/text-decoration-inset-007`, `-008`, `-011`, `css-writing-modes/direction-upright-001`. A little further:
  `text-decoration-inset-orthogonal-block-001`, `css-writing-modes/baseline-with-orthogonal-flow-001`. The others are soft edges,
  shadows and controls, which the Mac draws a little differently from the simulator.
- 577 pictures of wave 63's samples: none further from Chrome. 226 older samples and ordinary pages: iPhone 0 differ, Android 7:
  three ordinary pages and four samples, named in `../wave64-unseen/_note.md`.
- The gap between boxes in a line is now as wide as the space of the font. Android's own font has a narrower one than Arial, so
  such a gap can be 1 px narrower than in Chrome (s065, u043, b64, gallery-14).

**The late repairs were checked too**, by two readers who had not written them (read only). Five findings, drawn on nine pages
before anything was changed (`../wave64-unseen/line-samples-2.json`; three of the pages showed other, older faults): two were real faults of the late repairs and are repaired (a box
slightly wider than its line counted its margins twice on Android; a pulled link lost its width on the iPhone), one was an older
fault, two were not faults. The first version of the Android repair moved a picture in `box-sizing-007` and `-008`; the
redraw of the 172 pages showed it, and the version that ships leaves all Android and web pages as they were.

**And the whole change once more before the pull request**, by three readers (read only), each point then tried by one who wanted to
refute it. Three points were true and are repaired after the device run:

- Android: a box turned by `rotate(180deg)` or flipped, with a negative side margin, in a line: it or its neighbour stood 10 px too far to
  the right (`../wave64-unseen/line-samples-3.json`, drawn before and after). The version before the wave had most of it too.
- A page one screen high did not scroll to the end of its last block when a media block for *other* screens makes that block
  `position: fixed`; on the iPhone also when it is hidden by default and shown by a media block. Tests on both phones.
- `html { height: fit-content }` with `body { height: 100% }` gave an invalid size. Test.

**The device run was not repeated for these.** Of the 1435 descriptions of the run none has a negative side margin and a transform on one
box; no scored page gives `<html>` a height in a word; and a test picture never asks how far a page scrolls. Drawn again with the last
code: the 180 unseen samples, 172 scored pages and 226 older samples and ordinary pages, 2212 pictures in all; none differs.

## The run of record: `wave64-ship`

Code 20cefab72, 30 of 30 sections on the first attempt. Compared picture by picture with `wave63-final` (sha1 of all 1435 pictures per
platform): web 0, iPhone 0 and Android 1 differ. So the 36 iPhone pages listed above differ only between the Mac and the
simulator, "nearer" and "further" included: none of them is a gain or a loss of this wave.
The one Android picture is `css-text-decor/text-decoration-inset-025`: blank before and after (every pixel transparent), now 9340
px high, before 9339. It failed before and fails now.

**The closing read-out says FAILS, and that stays.** The score rules R1 to R5 hold. The control that compares all pictures and
descriptions with the plan does not: it found two descriptions and one picture that the plan had not named.

- `css-color/color-layers-no-blend-mode` (`inline-block` boxes directly in the body) and `css-view-transitions/html-becomes-fixed`
  (`html` with `position: fixed`): 50 descriptions have another form, the plan named 48 of them (and one, `css-ui/appearance-progress-bar-002`,
  that has none). Both changes are what the wave is for. Their pictures are the same bytes as in `wave63-final` on all three platforms.
  They had changed in the first closing run too; its control was not read when the plan was corrected, so they were also missing
  among the 172 pages drawn before this run.
- `css-text-decor/text-decoration-inset-025` on Android: the blank picture above.

The plan was not edited after the run. Next time the list of changed descriptions is taken from the control of the run that was replaced.

The fixture half exits 0 on all ten files at the first pass; no baseline was refreshed, no ledger line touched.
