TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L7

# Wave 56, lane L7-web-small (branch wave56/L7)

Seven web-only units, one commit each, all built. No converter, wire, Android or iOS change.

## Proof for all units
- npx vitest run apps/web-harness runtimes/web: 143 files, 1749 tests pass on a machine that is not overloaded (see Corrections 7 for busy ones). tsc --noEmit clean for runtimes/web and apps/web-harness.
- Each unit's test was run with the fix removed and failed (U1, U2, U8: 1 of 15; U3: 1 of 2; U4: 1 of 38; U5: 5 of 6 on the final version; U6: 1 of 2, and its warning test 1 of 3).
- FULL CORPUS replay (run w56-l7-all in this tree): the wave56-open documents of all 30 sections drawn by this tree's web harness, 1435 of 1435 pictures
  compared pixel for pixel with wave56-open: 15 changed, all in carriers.json. This lane changes no extraction or converter code, so the documents are the same.
  It replaces the earlier 266-test sample (run w56-l7), whose trigger list missed first-letter-with-quote.
- Web probe run w56-l7-cc: border-color-currentcolor PASS 1.000 after the U5 rewrite.

## Web cells, wave56-open -> probe
| cell | before | after | unit |
|---|---|---|---|
| forms checkbox lr / rl | F .8468 / .8659 | P 1.000 | U1 |
| forms radio lr / rl | F .8574 / .8770 | P 1.000 | U1 |
| direction-upright-001 | F .9269 | P .9824 | U2 |
| hyphens-auto-001 | F .7606 | P 1.000 | U3 |
| abspos-016 | F .9043 | P .999 | U4 |
| border-color-currentcolor | F .9038 | P 1.000 | U5 |
| discard-multicol-003 | F .8901 | P 1.000 | U6 |
| ruby-text-decoration-01 | F .9467 | P 1.000 | U8 |
All ten predicted cells pass. Also changed:
- block-aspect-ratio-004 P .9719 -> P .999, -006 P .9716 -> P .999 (U4); plan listed them as must-not-move, they moved UP. -005, -007 identical.
- all-prop-001 P .9689 -> P .9822 (U2, must-not-move, moved UP: the digits are now in order; picture checked).
- direction-upright-002 F .7008 -> F .8983 (U8).
- first-letter-with-quote P .9999 -> P .9998 (U3; see Corrections: the new picture is what Chrome paints for the test page).
- discard 001/002/004 and semi-replaced-stretch-other: pixel-identical.

## Units
- U1-label / U2-bdo / U8-ruby: apps/web-harness/src/sdui/ComponentRenderer.tsx TAG_ALLOWLIST and INLINE_ALLOWLISTED_TAGS gain label; bdo; ruby, rb, rt.
  These tags apply in the gallery too, not only WPT mode; no committed non-WPT fixture carries them.
  REVERT: the three edit adjacent lines and the same pin test, so reverting one alone conflicts textually; delete that tag's two lines and its test case by hand.
  U1 restates the pin "inline-level tags OUTSIDE the allowlist": it now holds bdi only (label, bdo, rt left it on purpose).
- U3-lang: apps/web-harness/src/ui/WptDocumentLanguage.ts (new), applied by ui/App.tsx in ?wpt=1 and ?wptComposed=1. It REMOVES the attribute.
- U4-ratio-auto: runtimes/web/src/engine/sizing/AspectRatioValue.ts (autoFallback) + SizeApplier.ts. One pin restated (the {auto,w,h} shape now carries the keyword).
- U5-currentcolor: runtimes/web/src/engine/borders/ThreeDCurrentColor.ts (new), called at the end of _dispatch.ts.
  The brief's belief is right, but color-mix, rgb(from currentColor), light-dark and var() fallback ALL still paint grey in headless Chromium,
  so the pass substitutes the element's own declared Color. LIMIT: a colour that is only inherited keeps the keyword (console.warn); no corpus carrier.
- U6-discard: runtimes/web/src/engine/regions/ContinueDiscard.ts (new), ref set in renderer/NodeRenderer.ts only for a multicol box with continue: discard.
  Measures once after fonts are ready. LIMITS, all warned: bare text lines in an overflow column stay painted (discard-multicol-001, -002, -004); a child starting inside and running into an overflow column is kept; vertical / RTL boxes are warned and left.

## For the next wave
- A borders pass for inherited colour would need the renderer to hand the inherited colour down; not worth it without a carrier.

## Corrections
1. U3, first-letter-with-quote (must-fix). The carrier was missing: true, added. "Wrong glyph": NOT confirmed. It is the same closing quote, 0.4 px further right.
   - Cause: `<q lang="en">` in a page without a language has the root's language on its quote marks and English on its text. Chrome shapes the two apart, so the
     kerning between c and the quote is lost. The reference file is one plain text run ("<span>, abc, quote"), so it keeps the kerning.
   - Evidence: Chrome 155 on the TEST page itself with the reference styles, compared from the first letter to the closing quote: the lane's picture is pixel-identical
     to it, wave56-open's is not (wave56-open equals the reference file's rendering). Text width 42.02 px for the test page, 41.63 px for the reference page.
   - Decision: not narrowed. The only gate that keeps this cell still is "leave English on when some element declares a language", which is a wrong language for the page.
     Cost: 0.0001 on one passing cell, under the 0.002 rule. If the coordinator wants zero movement, that per-canvas gate is the way.
2. U3, a real defect found while tracing it: the unit wrote `lang=""`, which Chrome does not treat like a missing attribute (`<q>` without its own lang: 42.02 px
   against 41.63 px). No test page has an empty attribute, so clearDocumentLanguage now removes it. No corpus document carries such a q today.
3. U3, counter-styles-009, -201 and disclosure-styles were listed as U3 movers: WRONG, withdrawn. They change only because a short probe page holds fewer tests than the
   full section: on the same short page they are pixel-identical with and without U3, and in the full-section replay they do not move.
   LESSON: compare a webprobe.sh subset with the same subset at base, or replay full sections; a subset against wave56-open can show moves that no code made.
4. U3 test: now renders the real App on the wire of hyphens-auto-001 and of the q in first-letter-with-quote. With App.tsx reverted it fails (hy: 'en' instead of null).
5. U6: discardOverflowColumns warns when the box is still wider than itself after the pass. Seen in headless Chrome for discard-multicol-001, -002, -004 and not for -003.
   Limit written in the file header. Test on the seven lines of discard-multicol-001 fails without the warning. (capture.log keeps console errors only, so the
   warning shows in the browser console, not there.)
6. Re-run: vitest apps/web-harness runtimes/web 143 files, 1749 tests pass; tsc clean. Probe w56-l7-fix: hyphens-auto-001 1, first-letter-with-quote .9998,
   discard-multicol-001..004 .9946 / .9942 / 1 / 1, all pass.
7. U3 test was unstable on a busy machine (checker, must-fix). Confirmed at the old HEAD f43ddfdd: with 8 full web runs side by side both cases hit the 5 s default
   limit in all 16 of those runs. Two causes: importing the whole App twice does not fit in 5 s then, and one act() was trusted to cover fetch and render.
   - Now: waits until both components are in the page (vi.waitFor, 30 s), 120 s per case, always unmounts. The fresh import per case stays: the skin reads the URL at
     module load. Asserted values unchanged. Test file only; no runtime or harness code changed for U3.
   - The checker's "hy rendered: null" did not appear by itself here; delaying the test's fetch by 300 ms produces it: old test 2 of 2 fail, new test 2 of 2 pass.
   - 10 runs in a row on the final commit pass: 7 without extra load, 3 with 6 full vitest runs alive before and after (load average 62, 79, 114; 11 to 14 s each).
     The file also passed inside all 18 of those full runs.
   - Still fails with the fix removed: App.tsx call removed -> hy 'en'; attribute emptied instead of removed -> hy ''.
   - Left alone, seen only under that overload (8 or 6 full runs at once), always a time limit and never a wrong value: ComposedRootSeparatorWire (not this lane's;
     4 of the 18 runs), LabelChrome.raster (not this lane's; 2 of 18), and U6's first test (3 of the 16 runs at the old HEAD, 0 of 18 now, its code is unchanged).
8. U6 warning reworded: it says the box still overflows sideways after the pass and names text lines or a straddling child as POSSIBLE causes. Same condition, no
   picture change; its test fails when the warning is removed. carriers.json unchanged and still true.
   Commits are still seven; new ids U3-lang 362f6741, U6-discard 77228e5c.

STATUS: COMPLETE
