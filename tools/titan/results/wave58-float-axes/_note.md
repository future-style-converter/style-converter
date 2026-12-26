TREE: $LAB/trees/L42-float-axes

# Wave 58, lane L42-float-axes

NO COMMIT. All twelve pages of this lane were already right on both natives in the joined tree
before anything was changed. The task text and "next wave" items 4 and 5 of
wave58-floats/_note.md describe the lane tree of L8 alone, not the join.
Branch wave58/L42-float-axes stands at 3f53a0c8c (wave58/join when the tree was made; the join has
moved on since, to ef6b4a339 at 07:10), tree clean. Everything below was measured at 3f53a0c8c.

## Proof (untouched joined tree)

Documents of trees/trial/tools/titan/runs/w58-trial. "Before" is the lab's stored baseline
(iOS: Mac replay of the unchanged code; Android: wave57-final).
Numbers: pixels unlike the reference, before -> joined tree.

| css-grid/abspos/grid-abspos-staticpos-align-self-... | ios (replay) | android |
|---|---|---|
| rtl-last-baseline-001, -002 | 144 -> 0 | 144 -> 0 |
| rtl-last-baseline-003, -004 | 138 -> 0 | 138 -> 0 |
| vertWM-last-baseline-001, -002 | 168 -> 0 | 168 -> 0 |
| vertWM-last-baseline-003, -004 | 144 -> 0 | 144 -> 0 |
| img-last-baseline-001 | 488 -> 0 | 248 -> 0 |
| img-last-baseline-002 | 480 -> 0 | 224 -> 0 |
| last-baseline-001 | 168 -> 0 | 168 -> 0 |
| last-baseline-002 | 144 -> 0 | 144 -> 0 |

The lab counts a pixel only above a difference of 48. A second comparison without a threshold
gives 0 different pixels for all 24 pictures. Both sheets were opened, the Android one also
enlarged: two boxes side by side, the item in the second box where the reference has it.
iOS is the Mac replay, not a simulator capture. No SSIM was computed.

## What made them right (read in the code, not proved by removing the commits)

- Side by side: d98cf489b, L30 U8, shape D of RootFloatForest (`isFloatsOnly`). Two property-less
  roots that hold only left floats give their floats to the body's row. Its size rule `hasOwnSize`
  has no Direction condition and accepts a vertical WritingMode when both sizes are lengths: that is
  the rule proposed for this lane. RootFloatCarrier (shape E) is only used when it takes a longer
  run than shape D, so its refusal does not decide these pages.
- The overflowing item: 431e0ec94, L6 U1, AbsposGridArea: an absolute box at the last baseline may
  pass the start edge of its grid area.

## Why RootFloatCarrier was not widened

Scan of all 1435 documents: a page-level box whose only child is a left float with its own
Direction or WritingMode exists only in the same eight pages (two boxes in each), and shape D
already takes them. The change would move no picture, so it could not be proved. The refusal is still
narrower than CSS: a carrier with inherited styles (for example `<ol>`) around an rtl float would
stay stacked. No corpus page has that shape.

## Tests

None added or run (no fix). Shape D's tests use only the horizontal, left-to-right
last-baseline-001 document; no RootFloatForest test pins shape D for the rtl or vertical pages.

## For the next wave

Drop items 4 and 5 of wave58-floats/_note.md and any backlog line made from them. The backlog
draft, 59.48, still says "The small box of the last-baseline pages stands 2 to 12 px low": for these
twelve pages that is no longer so on either native.

STATUS: COMPLETE
