# Review: is the forward check a fair test of the picker, and does it say what it cannot show?

A wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform. "Rules a to d" are the
fixed rules of the check. This review does not propose to change them; it asks only for sentences and for care in use.

## Answer

The code applies the rules as written. The rules are a usable stop sign, not a clean test of the order. Two biases pull in opposite
directions and neither has its size stated. "Keep" can come from group size alone; "drop" is the usual result for an order
that is only as good as past practice. No document treats the wave-55 example as evidence.

## What was measured

**Size (flatters the picker).** Failing cells per group, from `rank` with the live tried file:

| run | first 20 groups | all other groups |
|---|---|---|
| wave55-open | 20 groups, 200 cells: 10.0 each, smallest 5 | 158 groups, 394 cells: 2.5 each, 16 groups have 4 or more |
| wave55-final | 20 groups, 200 cells: 10.0 each, smallest 5 | 157 groups, 392 cells: 2.5 each, 15 groups have 4 or more |

**The bar (counts against the picker).** From `map/lane-history.json`, the 13 past lanes won
0, 2, 9, 2, 1, 16, 6, 1, 6, 0, 1, 1, 0 = 45. The median is 1; two lanes won 25 of the 45. Only 39 were predicted cells: 3.0 a lane.
Four of those 39 were added to the plan while the fix was being built, so 35 were targets at planning time: 2.7 a lane. Four of the
45 passed with a picture that the wave's own review called wrong.

**Chance.** Lanes drawn at random, with replacement, from those 13 (200,000 rounds, seed 1), 6 picker and 4 other lanes:

| picker lanes are | "keep" comes out, all 45 wins as pool | 39 predicted wins as pool |
|---|---:|---:|
| the same as other lanes | 32 in 100 | 26 in 100 |
| twice as good | 72 in 100 | 73 in 100 |

This treats lanes as independent and the past as typical. It shows how coarse the check is. It is no forecast.

**Verdicts on made-up won files** (6 picker and 4 other lanes over two waves unless stated):

| case | picker | other | verdict |
|---|---:|---:|---|
| A. both win half their targets; 8 targets per picker lane, 2 per other lane | 4.00 | 1.00 | keep |
| B. picker lanes win 1 target in 5, other lanes win all 3 | 4.00 | 3.00 | keep |
| C. one picker lane wins 22, the other five win 0 | 3.67 | 3.00 | keep |
| D. one wave only, 6 and 3 lanes | 4.00 | 1.00 | keep, exit 0, with ONE WAVE ONLY |
| E. waves 97, 98 | 2.00 | 2.00 | drop |
| E. the same check, wave 98 left out and 99 given | 4.00 | 1.00 | keep, no remark about 98 |
| F. picker lanes win 3 of 3, other lanes nothing | 3.00 | 0.00 | drop |

## Ways it can flatter the picker

1. Size, as above. The check cannot tell the order from "take the biggest groups first".
2. A lane from a top group that finds nothing fixable while mining predicts nothing, becomes class `none` and leaves the count. The
   picker's worst suggestions can vanish this way. Seen with `forward class` on a real ranking.
3. The class says where a lane aims, not who chose it. A backlog lane that lands in a first-20 group counts for the picker.
4. Naming more cells costs nothing: missed targets are printed but not judged.
5. A cell in several lanes counts in each: on real runs (ranked on wave54-final, closed on wave55-final) three lanes naming the same
   two won cells got 6 wins. Lost cells do not count. So "harder to pass, not easier" is not true in every case.
6. The first wave's tried rows change the second wave's order, and a person writes them. Forgotten rows change which lanes count as
   picker lanes. (I had supposed that retries fall mostly to other lanes. The data does not show it: of the 34 tried cells that fail on
   wave54-final, 18 are in the first 20 groups.)
7. The people who choose the "other" lanes have seen the ranking. The check is not blind.
8. A left-out wave is not noticed. Whether to add a third wave is decided after the wins are known.

## Ways it can sink the picker unfairly

1. The bar counts wins nobody predicted; the check does not.
2. Case F: a lane can win everything it aimed at and still pull the average below the bar.
3. A reverted lane keeps its place with what passes, often 0, even when the revert had nothing to do with the choice of group.
4. A won cell counts only while it passes in the closing run. A target without a score there is not won.
5. Three picker lanes per wave gives exactly the six needed; one that becomes `none` or "other" leads to "not tested".

## What two waves can show

They can show that lanes aimed at the first groups won more cells per lane, this time. They cannot show that the order caused it, that
it beats plain size, that the groups have one cause, or that a third wave would agree.

## The README today

Said: people choose lanes; weak other lanes flatter; wins inside the first 20 prove nothing; only target cells count; small sample; commit
dates are the only proof of timing. Not said: size, dropped `none` lanes, aim against choice, free predictions, double-counted cells,
the left-out wave, the late choice of a third wave, tried rows, how coarse the result is, wrong pictures that pass.

## The example

README, both files in `notes/forward-example/` and the builder's note label it (illustration, or made-up data). A search of the markdown
and text files under `tools/titan`, `docs`, `.claude` and the root README found no place that counts it as evidence.

## Not done

No device run, no Linux, no test suite. The made-up won files test the verdict step only. The chance table rests on 13 past lanes.

STATUS: COMPLETE
