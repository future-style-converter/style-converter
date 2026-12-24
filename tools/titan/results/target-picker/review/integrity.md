# Review: is the backtest result honest?

Reviewer that built nothing, 2026-12-22. "Backtest" = would the picker's order have found, in waves 52 to 54, more of the cells
those waves won than a random order. "Cell" = one test on one platform. Nothing in the tree was edited except this note.

**Answer: the arithmetic, the history file and the verdict are right and were produced by the rule fixed beforehand. Nothing blocks.
The documents tell less than DESIGN.md does about how much of the rule was already known to fit these waves.**

## 1. Constants and order of work

- Read in the code: 0.005 (as 50 units of 0.0001), 40, 0.6, 0.1, budget 150, 10,000 shuffles, seed 1, strict "greater than". All as fixed.
- The digests of the backtest, library and reader files today equal those B-back.md says it printed before its run. File times agree:
  library 00:49, reader 01:00, backtest 01:11:15, history 01:13:55, goldens 01:14:35. File times and notes can be forged and nothing is
  committed, so this is consistent evidence, not proof.
- B-back's five choices. I ran the other reading of each one that can move a number (on copies):

| choice | left open by amendment E? | other reading | verdict |
|---|---|---|---|
| 1. every round restarts from the picker's order | yes | keep shuffling: mean 28.5156, bar 45.25 | same |
| 2. closer than 1e-9 is equal | yes | no margin is that small (50/45, 14/10.29, 50/35.25) | same |
| 3. wave 55 has its own random stream | yes | not run; seeds 2 to 8 give bars 45 or 46, means 10.15 to 10.34 | same |
| 4. a block that crosses the budget gives its share | no: DESIGN 9.1 says it for the picker; only its use for single groups and random orders is inferred | gives nothing: 50/44, 14/10.10, 50/24. Whole: 50/46, 14/10.55, 50/39 | same |
| 5. tried cells that passed at the opening are left out | yes | read: the order asks `isTried` only for failing cells, so no effect | same |

## 2. The history file

- `make-history.mjs` into scratch: `cmp` says identical to the committed file (sha256 95126c16...).
- **733 is right.** Own count from `gate-cells-wave51-fix.json`: 921 cells are not marked as passing; 188 of them carry `scoreExcluded`
  with a null pass mark (168 in left-out tests, 20 single cells); 733 are left. Independent check, the scorer's own printed totals
  (`wave52-gate/score-open.txt`): (1379+1369+1369) - (1215+1089+1080) = 733.
- Wave 52: the 89 won cells were all failing before; all 89 pass in wave 53's opening table; none is among the 13 gains of
  `score-calib.json` (corrected reference pictures). Those 13 stay in as failing and not won.
- Waves 53 and 54: every fail-to-pass cell of the tables, and no other, is won (13 and 30).
- Known and harmless: 5 of those 43 wins (3 and 2) win back cells that wave 52's reference correction had made fail. They are renderer wins.

## 3. Information from after the wave

- Tried rows: `date < wave date`, strictly. Dates equal the git dates of the wave commits (10-07, 10-08, 10-10, 10-21). No leak.
  With no tried rows at all: 48.5/45, 12.5/10.30, 48.5/35.25, still passes.
- Documents: from `wave54-final`, after all three judged waves. Stated as a limit. How much it could matter: **the verdict rests on them.**
  Without documents (groups by name only) the picker wins 37 against a bar of 43, and rule 1 fails. This is the outer limit of the effect,
  not a measured leak: no run from before wave 52 is saved. Documents from `wave55-open` or `wave55-final` give identical traits for all
  334 tests and the same result, which says nothing about wave 52.

## 4. How firm is the pass

| variant | waves 52/53/54 | rule 1 | rule 2 | rule 3 | exit |
|---|---|---|---|---|---:|
| shipped | 36/0/14 | 50 > 45 | 14 > 10.29 | 50 > 35.25 | 0 |
| **reversed order** | 16.71/1.76/9.63 | 28.10, bar 45: fails | 11.39 > 10.31 | fails | 1 |
| alphabetical | 22/8/4 | 34: fails | 12 > 10.28 | fails | 1 |
| everything one tie | 18.21/3.06/7.21 | fails | fails | fails | 1 |
| no same-score credit | 16.25/0/14 | 30.25: fails | holds | fails | 1 |
| names only | 16/6/15 | 37, bar 43: fails | holds | holds | 1 |

- Not trivial: of 20,000 random orders 4.4% pass all three rules (4.9% rule 1, 43.9% rule 2, 22.5% rule 3). Rule 2 alone is weak:
  even the reversed order passes it.
- Rule 1 passes at 2.1% (random orders winning 50 or more). Waves 53+54: 26% of random orders win 14 or more.
- Taking away the wins of any one of three wave-52 groups makes rule 1 fail: `fractional-box-with-overflow-children-new` (12 wins: 38
  against 41), `display-p3-linear` (9: 41 against 42), `cssom-negative-setter-invalid` (8: 42 against 43).
- Other budgets (sensitivity only, not a proposal): 100, 120, 140, 160, 180 and 250 pass; 200 misses rule 1 (56 against 56).

## 5. Wording

| place | "fits known data" | wave 52 carries it, wave 53 = 0, 53+54 miss the 95-in-100 bar |
|---|---|---|
| note file, and so the `rank` table | yes | no: one line, "did better than chance" |
| `backtest` output | yes | per-wave numbers shown; the 14 against 20 is not printed |
| README.md of the results folder | yes | all three stated |
| GATE-TOOLKIT.md | yes | all three stated |

None claims more than a fit. Two gaps:

1. **What was known beforehand.** DESIGN.md section 9 says its author had read drafts' backtests of related rules on these waves. In
   `design/process.md` 8.1 a sibling rule, with the same 150-cell budget and the same waves, had scored 49.5 (random as good 2% of the time),
   and 12.5 against 10.2 on waves 53+54. So passing rules 1 and 2 was close to expected. `design/evidence.md` tried about 8 orders and 20
   grouping settings on these waves. The README and GATE-TOOLKIT.md say only that the rules came before the code and that the *grouping* was
   chosen on these waves. The same-score credit in the *order* came from them too, and without it the rule fails.
2. The one line most people will see (the table) does not say that one wave carries the result.

## Ran / only read / not done

- Ran: everything with a number above; `target-picker-backtest.test.mjs` in environment 1: 8 pass, 0 fail.
- Only read: design notes, builders' notes, B-back's mutation table.
- Not done: environments 2, 2b and 3; Linux; documents from before wave 52 (none saved); choice 3 with a shared stream.

STATUS: COMPLETE
