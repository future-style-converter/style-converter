# Review: does the code do what the design says?

Written 2026-12-22 by a reviewer who built nothing. Read whole: DESIGN.md, DESIGN-AMENDMENTS.md, the six code files, the builders' notes
(the mutation tables only skimmed). No file of the tree was edited except this note. Experiments ran in a `mktemp -d` folder (`$S`).

**Answer: yes, for every number checked. No blocking difference. One should-fix and four minor items.**

## Numbers (ran)

I wrote a second program (Python, importing nothing from the tool) from DESIGN.md sections 2, 3 and 6: name family, traits, weights, joining,
counted, failing, tried, blank, per platform, why, share, at risk. It reads the saved run's manifests and documents directly.

| run | scored / failing / tests | documents | groups, mine and theirs | same members | rows that differ |
|---|---|---:|---|---|---:|
| wave55-final | 4096 / 592 / 269 | 1435 | 177, 177 | yes | 0 |
| wave54-final | 4096 / 594 / 270 | 1435 | 178, 178 | yes | 0 |
| wave55-open | 4096 / 594 / 270 | 1435 | 178, 178 | yes | 0 |

"Rows that differ" covers every group, and for at risk the exact list of cells. It does not cover rank numbers, `tied`, `linkedBy` or names.
(My first attempt matched documents to tests by a wrong file name and gave 209 groups; that was my mistake, fixed before this table.)

Five groups recomputed from the JSON cells (T = tried, B = blank; none is a worked example of the design):

| group | cells | counted | failing | tried | blank |
|---|---|---:|---:|---:|---:|
| first-letter-exclude-inline-child-marker +1 | .7361 .7363 .7551; .8311 .8346 .8466 | 2+2 = 4 | 6 | 0 | 0 |
| position-absolute-semi-replaced-stretch-button +2 | iOS .9783, And .9843 T; .4425, .4555 T; .4623, .4685 T | 1+1+1 = 3 | 6 | 3 | 0 |
| calc-in-media-queries | six times .9997 B | 1+1 = 2 | 6 | 0 | 6 |
| hyphenate-character | 002 web .9344 T, And .9249; 004 iOS .9477 T; 005 .9428 .9475 | 1+0+2 = 3 | 5 | 2 | 0 |
| gradient-powerless-hue-hsl +3 | iOS/And .943/.7542, .9445/.755, .935/.7013, .9334/.6991 | 1x4 = 4 | 8 | 0 | 0 |

All equal the table. At risk of two of them: `hyphenate-character` = 3+1+3+2+1 = 10 (001 and 003 are family members outside the group; the others are the
passing cells of the group's own tests); `position-absolute-semi-replaced-stretch-button +2` = 3 (web passes in each of its three tests). Both equal.

## Determinism (ran)

`rank wave55-final` twice with `--json` and `--html` into two folders: `diff -r` finds nothing (table, JSON, page). The library fed with tests, cells,
documents, components, traits and tried rows in 8 random orders: 8 of 8 identical outputs.

## Command line and refusals (ran, about 40 commands)

- Each section 7 message I triggered has the design's or the amendment's words, exit 2, empty stdout, one REFUSED line: subcommand, positionals, `--exp`, `--wave`,
  unknown/repeated/valueless flag, history flags, `--top` 0 and 1.5, file as run, run not found, no log, too few sections, incomplete, short captures,
  missing platform, no documents, tried file missing / wrong header, `--sections` missing, bad history file.
- Outputs: missing folder, symbolic link, inside the run, over the tried file, over the history file, a folder without write permission, the same path twice:
  refused, and `--json` is not left behind when `--html` is refused.
- NOT triggered by me, only read: uneven sections, 0 scored cells, unreadable manifest, one test in two folders, malformed note file, bad tried rows.
- `--partial` on a complete run changes nothing. `backtest` exits 0; its JSON equals `goldens.json`.

## Words, JSON, page (ran)

- Ten legend texts equal the design; `counted` has amendment F's extra words. The items after the legend come in the design's order.
  Rank 22 / 154 groups; 15 nothing drawn, 6 tagged shadow; 47 failed only by a rule.
- JSON: every field of section 6 present and none extra, on wave55-final, wave54-final, partial wave56-open and a made-up run with absent
  fields. Absent veto and blank fields are null and counted. Failing sums to 592.
- Page: no script, no `http`, no forbidden word in visible text, 324 of 324 pictures found, captions and the four TO DO lines as designed.
  I read its source; I did not open it in a browser.

## Findings

1. **should-fix, target-picker.mjs `placeOf`**: `--json $S/case.out --html $S/CASE.out` on this Mac (where the disk ignores letter case) exits 0, says nothing, and
   leaves only the page: the JSON is lost. The check compares names, so it misses one file under two spellings. Section 7 wants outputs settled before writing.
2. **minor, target-picker-print.mjs `headerLines`**: partial wave56-open says "2 of 30 planned sections are present" on line 1 and "1 of 30 planned sections" on line 2.
   One counts folders, the other counts sections with results; the reader is not told.
3. **minor, target-picker-print.mjs `unknownLines`**: the same partial run lists 26 tried cells as "not scored in this run (perhaps a renamed test)". They are missing because
   28 sections were not read. The hint sends the reader the wrong way.
4. **minor, target-picker.mjs `checkOutput`**: `--html` may overwrite a reference picture, which is an input of the page. Shown on a made-up tree in `$S`:
   exit 0 and the .png now starts with `<!DOCTYPE html>`. Someone must type that path, so it is unlikely.
5. **minor, the last line of the table**: "OPEN means only that no record was found". No output ever prints OPEN, so the word has no referent. The design prescribes
   the sentence, so this needs an amendment.

## The builders' recorded deviations

| from | deviation | judgement |
|---|---|---|
| A | extra checks (tests.list, unreadable manifest), one reason for an absent platform, other text for a log without `sections=` | harmless, stricter or truer |
| A | folders counted in one place, results in another | what a user sees: finding 2 |
| B-lib | tie rule, null blank keeps credit, null veto = unknown, rounding only in output, similarity null when alone | harmless; unknowns are counted and printed |
| B-back | tie-block share for "first 20", separate stream for wave 55, extra fields in history.json | harmless; the first two touch information numbers only |
| C | two history lines, extra legend words, rule words explained, eye line, legend and reasons on the page, extra refusals | harmless, helpful |
| C | PARTIAL reasons not in the JSON | harmless: `read.problems` holds the same facts |
| C | control characters shown as `?` | harmless |
| integrate | CLAUDE.md count not restamped, so the staleness check is red | known, waits for the user; not rerun by me |

## Tests (ran)

7 files: environment 1: 61 tests, 61 pass. Environment 2: 61 tests, 60 pass, 1 skipped.

## Not done, and one mistake of mine

- Environments 2b and 3, the full suite, Linux, the staleness check: not run.
- My first refusal script had two commands whose output path was inside the other session's folder (`--json` in its run wave55-final and in its
  `tools/wpt/refs`). The permission check blocked the whole script before anything ran, rightly: that folder is read only. I dropped both
  and used a made-up run in `$S`. So "output inside a saved run of the runs root" is only read in `checkJsonTarget`, not run.
- `$S` = `/var/folders/34/h7173byn5kb_lddtbn4hqt9w0000gn/T/tmp.MYkd0ghMOY` (programs `indep.py`, `shuf.mjs`, `schema.py`, `ref.sh`, `odd.mjs`) was left in place.

STATUS: COMPLETE
