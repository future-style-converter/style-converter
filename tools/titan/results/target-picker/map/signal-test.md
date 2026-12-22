# Which cheap signals would have grouped the tests that past fixes really repaired?

**Short answer.** No cheap signal, alone or combined, both finds the right group and ranks it high.
Small precise groups (name family, near-equal score) are almost always one cause, but miss most of each cause.
Big groups (section, failing platforms) hold more of the cause, but it is a small part of the group.
Ranking groups by size (tests x platforms failing) did not beat chance consistently, and for wave 55 it would have put the withdrawn heading lane first.

Terms. *Cell*: one test on one platform. *Lane*: a planned group of tests given to one builder. *Fix unit*: the tests repaired by one
code change. *Veto*: a rule that fails a cell whatever its similarity score (ssim). *IR*: the converter's output document for a test.
Numbers for every signal, unit and wave: `signal-test.json` beside this file.

## 1. What was tested, and on how much evidence

I RAN a throwaway script over the "before" and "after" scores of four waves. The task expected only wave 55, which has 2 wins. The full
cell tables of three earlier waves are committed, so I used them too.

| wave | before -> after | failing tests / cells | renderer wins (cells / tests) | detail available for "before" |
|---|---|---:|---:|---|
| 52 | wave51-fix -> wave53-open | 332 / 733 | 89 / 49 | scores, most vetoes, tags; pair scores and reasons for part |
| 53 | wave53-open -> wave53-final | 291 / 637 | 13 / 6 | scores only |
| 54 | wave54-open -> wave54-final | 285 / 624 | 30 / 21 | scores only |
| 55 | wave55-open -> wave55-final | 270 / 594 | 2 / 2 | everything |

- wave53-open stands in for wave52-ship; `wave53-gate/_note.md` records 0 flips between them.
- All 147 flips I recomputed match `lane-history.json` exactly. **Unattributed flips: 0**, so noise plays no part here.
- Wave 52's 13 gains from corrected reference pictures are left out of the wins.
- Wave 56 cannot be tested: its only run has 1 of 30 sections, 0 flips and no lanes.
- A lane often holds several unrelated fixes, so I split lanes into **40 fix units**, using the plans and `docs/STATUS.md`. The
  split is my reading. 16 units cover more than one test (101 of 134 won cells); 24 cover a single test.

**Three limits apply to everything below.**
1. *Selection.* A group nobody worked on wins 0 cells. The data shows what past waves chose and won, not what a better choice would have
   won. "Low yield" can mean "untried".
2. *Borrowed fields.* For waves 53-54, `lossyReasons`, tags and IR come from the later run wave54-final; wave 52's IR and part of its
   reasons do too. The fixes themselves may have changed them, which can flatter those signals.
3. *Size.* Three waves with usable win counts, 16 multi-test units, and several units are siblings by name.

## 2. Grouping quality, waves 52-54 pooled

*Whole unit held*: multi-test units that fall entirely in one group. *Pairs*: same-unit test pairs placed together. *Purity*: median share
of the best group's tests that belong to the unit. *Top 10*: of 38 units, how many had their best group among the ten largest.
*Wins in first 100 cells*: take groups largest first until 100 failing cells are covered.

| signal | groups (wave 54) | whole unit held | pairs together | purity | top 10 | wins in first 100 cells, w52 / w53 / w54 |
|---|---:|---:|---:|---:|---:|---:|
| **chance** | | | | | | **12.1 / 2.0 / 4.8** |
| a. platforms failing | 7 | 9/16 | 45/75 | 0.03 | (all) | 9.9 / 2.3 / 3.9 |
| b. veto kind (wave 52 only) | 7 | 7/10 | 29/42 | 0.02 | (all) | 9.4 / - / - |
| c. section | 30 | 9/16 | 41/75 | 0.21 | 17/38 | 16.3 / 0 / 0 |
| d. name family | 218 | 4/16 | 20/75 | 1.00 | 6/38 | 6.2 / 0 / 10.8 |
| e. folder | 48 | 9/16 | 41/75 | 0.22 | 15/38 | 12.0 / 0 / 1.0 |
| f. same lossyReasons set (borrowed) | 37 | 8/16 | 42/75 | 0.03 | 33/38 | 11.3 / 3.9 / 3.8 |
| h. family + ssim within 0.02 | 256 | 2/16 | 10/75 | 1.00 | 4/38 | 17.8 / 0.3 / 6.3 |
| h. section + ssim within 0.003 | 254 | 3/16 | 18/75 | 1.00 | 3/38 | 30.2 / 0 / 0 |
| h. any test + ssim within 0.001 | 233 | 3/16 | 12/75 | 1.00 | 2/38 | 25.4 / 0 / 0.5 |
| j. same source-tag set | 106 | 5/16 | 27/75 | 0.43 | 13/38 | 30.0 / 6.0 / 2.0 |
| a + c. platforms + section | 87 | 6/16 | 32/75 | 0.40 | 7/38 | 13.3 / 0 / 0 |
| a + d. platforms + family | 235 | 4/16 | 17/75 | 1.00 | 4/38 | 11.3 / 2.2 / 9.0 |
| a + b2 + e. platforms, above/below bar, folder | 130 | 6/16 | 32/75 | 0.67 | 2/38 | 1.4 / 0 / 0 |
| c + f. section + reasons | 101 | 6/16 | 33/75 | 0.38 | 8/38 | 15.9 / 0 / 1.4 |

Reading it:
- **Nothing beats chance in all three waves.** The good wave-52 numbers do not repeat.
- **Precise signals.** When two *won* tests shared a name family they had the same fix every time (all three waves). Not proof for unwon tests.
- **Coarse signals.** Section holds 41 of 75 pairs against 4% for random pairs, so it does carry information, but about four in five tests
  in the group are something else.
- **7 of the 16 multi-test units cross sections**: the 16-px frame clip (5 tests, 5 sections), the blank line drawn for a `<br>`
  (5 tests, 3 sections), the missing space between root elements (5 tests, 3 sections) and four others. No section, folder or family group
  can hold these.
- Veto results for waves 53-54 are thrown out: the vetoes of the cells that later won are not on record, so "unknown" gives the answer away.

## 3. Did group size predict wins? The wave 55 test

Rank when groups are sorted by failing cells (ties averaged). This is the only wave with full "before" data.

| signal (number of groups) | won: L2 containing block | won: L3 positioned parent | withdrawn: L1 iOS hyphen | withdrawn: L4 heading margin |
|---|---:|---:|---:|---:|
| section (30) | 9.5 | 14 | 6.5 | 4 |
| folder (48) | 6 | 24.5 | 15 | 3 |
| name family (210) | 189.5 | 19.5 | 16 | **1** |
| platforms + section (85) | 59 | 25.5 | 59 | 6 |
| platforms + family (225) | 200.5 | 17 | 200.5 | 3 |
| platforms + veto + section (142) | 126.5 | 29 | 126.5 | 3 |
| section + reasons (99) | 33 | 79.5 | 59 | 33 |
| veto kind (7) | 4 | 1 | 1 | 1 |
| divergence class (4) | 2 | 2 | 2 | 2 |

- By name family the withdrawn L4 group (`text-decoration-inset`, 9 tests, 21 cells) ranks **first**. It was also first before waves 53
  and 54, and has won **0 cells in four waves**, after planned flips in waves 54 and 55 that were held back or reverted.
  Size needs a history correction.
- Both wins were one cell each. One of them (L2) was the only failing test in its family.
- The largest groups were mostly never attempted (for example `block-max-height`, 19 cells), so this does not show they are bad picks.

Earlier waves, by platforms + family: hyphenate-character (wave 54, 9 cells) ranked 3.5 of 235, the linear P3 colour tests (wave 52, 9 cells)
7.5 of 270, two background-attachment tests (wave 53, 6 cells) 11 of 240. Most single-test units fell far down. So size finds a won
family when several siblings fail together, and little else.

**Platforms failing** as a multiplier has some support. Wins per failing test over the four waves: all three platforms 0.131, both phones
0.113, one phone 0.081. Per *cell* it runs the other way (4.4%, 5.7%, 8.1%). When a test failing on several platforms was won, all its failing platforms
flipped in 36 of 54 cases, so tests x platforms overstates even a successful fix.

## 4. Phones agreeing with each other

True pair scores exist for all tests only in wave 55, and for part of wave 52. As a stand-in I used "iOS and Android ssim within 0.005". Checked
on wave55-open, 103 of 108 tests it flags do agree by the real pair test, and it finds 103 of the 129 that agree.

| tests where both phones fail | wave 52 | wave 53 | wave 54 | wave 55 | all |
|---|---:|---:|---:|---:|---:|
| phones within 0.005: cells won / failing | 63/352 | 11/295 | 10/290 | 1/282 | 85/1219 (7.0%) |
| phones differ | 14/293 | 0/261 | 9/255 | 0/241 | 23/1050 (2.2%) |

Agreement went with a higher win rate in waves 52 and 53, and not in 54 (3.4% against 3.5%). It is useless as a *group* (108-134 tests in one pile)
but is the best-supported *weight* here. Real pair scores: wave 55 gives 1/337 against 0/186, too few to judge.

## 5. Near misses against deep failures

Renderer wins, four waves added together (a cell still failing is counted again in each wave).

| score before | failing | won | rate | w52 | w53 | w54 | w55 |
|---|---:|---:|---:|---:|---:|---:|---:|
| 0.95 or more (veto only) | 466 | 40 | 8.6% | 39/139 | 0/109 | 0/109 | 1/109 |
| 0.94 to 0.95 | 277 | 30 | 10.8% | 22/85 | 0/66 | 7/66 | 1/60 |
| 0.93 to 0.94 | 136 | 12 | 8.8% | 5/34 | 2/36 | 5/35 | 0/31 |
| 0.90 to 0.93 | 462 | 19 | 4.1% | 9/133 | 0/114 | 10/113 | 0/102 |
| 0.80 to 0.90 | 574 | 19 | 3.3% | 11/158 | 2/142 | 6/140 | 0/134 |
| below 0.80 | 673 | 14 | 2.1% | 3/184 | 9/170 | 2/161 | 0/158 |

- Near misses (0.93 to 0.95) gave 42 of 134 wins (31%), veto-only cells 40 (30%), cells below 0.93 gave 52 (39%).
- Near misses were won about three times as often per cell as cells below 0.93 (10.2% against 3.0%). Part of that is choice: wave 52 had a miner
  aimed at them. In wave 53, 9 of 13 wins came from below 0.80. **A weight, never a filter.**
- Weights learned on wave 52 did **not** carry over. Ranking single tests by them won 0 and 0.5 cells in the first 100 of waves 53 and 54
  (chance 2.0 and 4.8). Veto-only cells won 28% in wave 52 and 1 of 327 since.

## 6. Were stable failures won less often?

| wave | failed in every earlier table I have | other failing cells |
|---|---:|---:|
| 53 | 10 won of 629 (1.6%) | 3 of 8 |
| 54 | 28 of 619 (4.5%) | 2 of 5 |
| 55 | 2 of 591 (0.3%) | 0 of 3 |

Yes on paper, but it means nothing for ranking: the "other" cells are mainly passes lost when wave 52 corrected reference pictures, soon repaired, and 98-99% of failures
are stable. Of 162 web cells already failing in wave35-webmap, wave 52 won 18.

## 7. Most promising untried signal: what is in the converted document

I compared failing tests by the property names, keyword values and tags in their IR, with rare ones weighing more (borrowed, post-fix IR).

| wave | won tests that have a fix-mate | a fix-mate among the 5 nearest | expected by chance | same, ignoring name siblings |
|---|---:|---:|---:|---:|
| 52 | 33 | 25 | 1.3 | 15 of 26 (chance 1.0) |
| 53 | 5 | 4 | 0.1 | 2 of 5 (0.1) |
| 54 | 17 | 12 | 1.0 | 3 of 13 (0.7) |

This links tests across different names well above chance, without needing a hand-written shape. It still misses fixes in the test page frame: 0 of 5 for the frame clip.
One feature, a `<br>` tag, marks all 5 blank-line tests and all 4 hyphenate-character tests: 34 failing tests, 81 cells, 16 of wave 54's 30 wins.
But it is only 53rd of 375 features by size, so **finding it by size alone would fail**. I noticed it knowing the answer. Similar neighbours in the same section are partly
section again; I did not separate the two.

`notApplicableTags` are a weak version of the same idea: a shared tag covers 5 of 5 blank-line tests, but 43 failing tests carry it. A shared
`lossyReasons` label covers whole units in a few cases (3 of 3 counter-style setters, with 18 tests carrying the label) and none of several others, because 125-154
failing tests have no reason at all.

## 8. What the evidence supports

**Supported**
- Do not present group size x platforms as a forecast. It is a ceiling.
- Build groups at more than one level: name family or near-equal scores as a tight core, IR similarity to add members from other sections.
- Do not use section, platform pattern, veto kind or divergence class as the group itself; use them as columns or splits.
- Carry history. Without it the size ranking puts a twice-failed group on top.

**Weakly supported (one or two waves)**
- Raise groups where the phones agree. Raise near misses mildly.

**Not supported**
- Any numeric win probability. Any claim that big untouched groups are good or bad. Any claim that near misses are easy.

**Untested**
- Real pair agreement and vetoes before a productive wave; divergence class for grouping (wave 55 has no multi-test unit).
- IR from *before* a productive wave. Where the picture differs (ink position, frame overflow), which might have found the frame-clip unit.
- Effort per lane. Whether an untouched large group shares one cause.

The honest next test is forward: save the picker's ranked groups before the next wave, then compare.

STATUS: COMPLETE
