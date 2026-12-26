TREE: $LAB/trees/L41-android-regressions-2

# Lane L41 android-regressions-2 (base wave58/join at 6714e36e9)

All eleven named pages were drawn first with the present join (droid.sh, per-test-ir of the trial run):
`pictures/all-eleven-present-join-sheet.png` (reference | wave57-final | present join). One page had a
cause in the code that could be fixed in general terms (U1). The others are listed under "Looked at, not changed"
with what the pictures show.

## U1-one-letter-syllable (Android), commit a98f6f659
- Page: css-text/hyphens/hyphenate-character-002, last word drawn "hy / phena / tion".
- Cause: unit L15 U8 (lists-text, `DictionaryCuts`: the runtime breaks the lines itself when the author's
  `hyphenate-character` is not Minikin's hyphen) relies on `MinikinDictionary.points`, the wave-57 walk that
  reads the platform's hyphenation points off its greedy line breaker. The walk lays the word out one pixel
  narrower than each found head. The head up to the point BEFORE a one-letter syllable, plus its hyphen, is
  exactly that limit and does not fit, so that point was stepped over (the file said so: "It still steps over
  a syllable of ONE letter"). hy-phen-a-tion came back as 2, 7; the fold had no break inside "phena", a line
  wider than the 4.5ch box.
- Changed: `runtimes/compose/.../typography/wrapping/MinikinDictionary.kt`: `ask` now only builds the
  platform breaker; the walk is the pure `walk(length, head, firstLine)`; new `oneLetterBefore` probes up to
  four boxes half a letter apart for the point at `end - 1` before the old step. Independent of the hyphen's
  advance (up to two letters). L15's unit keeps all it won.
- iOS twin: none needed. AutoHyphenation.swift asks CoreFoundation for each point; there is no such walk.
- Proof on the device (droid.sh, 12 documents): `pictures/hyphenate-character-002-ref-join-fix-probe.png`
  = reference | present join | with the fix | probe.
  - Probe (the same document with `hyphenate-character: "-"` and 5.2ch, which leaves the breaks to Minikin
    itself): "hy- / phen- / ation". So the platform list does hold the point after "phen".
  - With the fix: "hy / phen / a / tion". The line "phen" is the reference's again and nothing is wider than
    the box.
  - NOT like the reference: the line "a". Android's list is hy-phen-a-tion, Chrome's is hy-phen-ation, so
    "ation" (5ch in 4.5ch) is broken once more on Android. Pixels unlike the reference: wave57-final 4089,
    present join 2371, with the fix 2432. The count is 61 higher than the join's (one more line); the picture
    is right for the platform's dictionary and the overflowing line is gone. If the wave prefers the lower
    count, dropping this one commit restores the join's picture; nothing else depends on it.
  - Neighbours: the other ten documents with `hyphens: auto` in all sections of wave57-final
    (hyphenate-limit-chars-001, hyphens-auto-001, -010, -control, -inline-010, -last-word-001, -min-content,
    hyphens-out-of-flow-002, hyphens-punctuation-001, hyphens-span-002) are byte-identical to the join's own
    pictures (join1/dp2), `pictures/hyphens-auto-pages-with-fix-sheet.png`.
- Tests: new `MinikinDictionaryWalkTest` (3 tests, a stand-in greedy breaker; the points of the corpus word
  as the device probe shows them). RUN: passes with the fix; with the probe switched off
  (`if (false && oneLetterBefore(...))`) 2 of 3 fail ("the point before a syllable of one letter is found",
  "the hyphen's own advance does not matter"). `DictionaryCutsTest` still passes; its pin for this page uses
  the reference's points (2, 6) and is untouched.
- Blast radius: script = grep for `"Hyphens" ... "AUTO"` over every per-test-ir of wave57-final: 11 documents,
  all in css-text; `DictionaryCuts` runs only for composed WPT text with a dictionary, so no fixture baseline
  under tools/visual/baseline moves. carriers.json: android hyphenate-character-002 only.
- Risk: up to four more line-break calls per found point, once per word and language (cached).

## Looked at, not changed
- css-tables/baseline-empty-cell-001 (233 -> 265 here): now has the narrow empty cell (doubled right edge)
  exactly as the reference; the before picture lacked it. The count rises by the one column of the new
  edge standing 1 px beside the reference's. Not a regression (L7 tables, declared).
- line-clamp-001 / -004 / -005 / -006 / -007, block-ellipsis-022 / -026 / -027: the marker is U+2026 as the
  rules ask (`ClampCut`, `GreedyLineBreaker`); in the serif rows the device's serif face draws that glyph with
  tight dots, Chrome's Times draws it wide. A face difference, the missing ellipsis is there now.
- block-ellipsis-030: measured row by row. Reference: digits end at row 100 in both boxes. Android before:
  box 1 at row 100, box 2 (the plain "123…" box) at 101. Now: both at 101, pixel-identical to each other,
  which is what the page tests. Box 1 was 1 px higher before only because the stray U+1680 dash pulled in a
  fallback face with other line metrics. What remains is the plain monospace line standing 1 px below
  Chrome's, in both boxes, before and after the wave (not from L11's unit).
- filter-effects/backdrop-filter-backdrop-root-clip-path-2 (167312 -> 99340): the blue frame is the filter
  inverting the yellow page inside the clip-path area. The reference has none because `clip-path` makes the
  inline box a Backdrop Root (filter-effects-2 §2), so only the magenta may be sampled. The Android runtime
  has ONE backdrop root, the canvas (declared in BackdropModifier.kt and BackdropPassCoordinator.kt: the
  `backdrop-root-*` family is "not modelled"). The frame was a strip before only because the absolute box
  stood in the wrong place (L24 moved it to the right corner, declared as a lower score). Not built: a
  second recording per root is more than this lane's hour.
- css-text/hyphens/hyphenate-character-005: the reviewers' picture was made before L5 vertical-line was
  joined. With the present join (L5 U3, `margin-left: 10ch` in the own font) the word's lines start at
  x = 207 and 145 against the reference's 203 and 142 (before 187 and 125; reviewers' picture 187 and 125).
  The right ends are 9 and 17 px past the reference's because the device's Arabic face is wider. The
  joining form L25 U12 won is kept. 3645 -> 3668 by count.
- css-text-decor/text-decoration-skip-spaces-001: one row changes (y = 226): the underline is one pixel
  thicker, as thick as Chrome's (L12, declared). The big letters stood 3 px low before as well.
- css-text-decor/text-decoration-inset-011: lines right, the fallback Arabic face is wider and wraps a word
  earlier (L12, declared).
- css-view-transitions/element-with-overflow: the black square's lower edge is drawn 5 px lower, i.e. the
  relatively placed box is no longer cut (L2). The reference is a view-transition snapshot the extractor
  cannot give (L18 note); fails before and after.
- css-writing-modes/direction-upright-002: page 2018 px high against the reference's 954, before and after;
  L6 added the column backgrounds that the reference has (declared count rise). Not traced further.

## Dropped units
None started and dropped.

## Next wave
- Backdrop roots on the natives: an ancestor with clip-path / filter / opacity / mask / mix-blend-mode needs
  its own recorded image for pass B (backdrop-filter-backdrop-root-* family).
- The plain monospace line 1 px below Chrome's (block-ellipsis-029 / -030, both boxes).
- hyphenate-character-002 cannot match fully without Chrome's hyphenation list (hy-phen-ation).

STATUS: COMPLETE
