# Build note: C (command line, table, JSON, page)

Written 2026-12-22. Paths are relative to `tools/titan/`.

## State

Everything of the prompt is built. **One test is red on purpose: C11.** The committed backtest verdict (B-back) is "better than chance", while
`target-picker-note.txt` still holds the "NOT shown" ending that amendment C told this builder to commit. The integrator sets the real one (REQUEST 1).
On a copy with the other ending all 16 tests pass (ran, on local runs).

| file | lines |
|---|---:|
| `target-picker.mjs` (arguments, refusals, writing) | 159 |
| `target-picker-print.mjs` (table, legend, JSON, note texts, backtest text) | 259 |
| `target-picker-html.mjs` (the page) | 96 |
| `target-picker-note.txt` | 1 |
| `target-picker.test.mjs` (C1-C4, C7-C9, C14, C15) | 288 |
| `target-picker-page.test.mjs` (C5, C6, C10-C13, C16) | 189 |

Digests (sha256):

    fb56197a4f109938de77ef766e733674cc6a17cfe4372bf96f0adebbc01bf69e  target-picker.mjs
    965857dacf54d2b61d705bccfb320c6e3d0ff8bd7ef0157683137aad4c0ae9c7  target-picker-print.mjs
    70ea7da097b34a7d0c6632295596a7b74d3695cc59ea04170c19b1188fbaaa09  target-picker-html.mjs
    714b7ce5594cdebd1d2ce414720d699c452555d603334f5970a20fc0c0e6edc1  target-picker-note.txt
    d1ae9eaaa5989fb6275dfa6f10b646edd60af3b9e0546482449c359ad7e819de  target-picker.test.mjs
    d301cd4e120090e9f95a588dfbeb374270a721ed6cdd7d244089534e566fb6d2  target-picker-page.test.mjs


## The four environments (ran on these digests, both test files)

| env | # tests | # pass | # fail | # skipped |
|---|---:|---:|---:|---:|
| 1 local runs | 16 | 15 | 1 (C11) | 0 |
| 2 no runs, no Python | 16 | 14 | 1 (C11) | 1 (C12, no runs) |
| 2b CI Python | 16 | 14 | 1 (C11) | 1 (C12, no runs) |
| 3 camp-sim | 16 | 15 | 1 (C11) | 0 |

## The table on wave55-final against DESIGN.md section 4

`notes/table-wave55-final.txt` holds the output with the live tried file. A throwaway script compared whole lines, character by character: the
column header line, the `TARGET PICKER` line and rows 1 to 15 are identical to the design, and so is `share` of rows 1 to 3 (the design cuts it
for the others). That covers these columns, each row:

| rank | counted | failing | tried | blank | tests | web/iOS/And | score/veto/both | at risk | linked | group | same |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | 12 | 12 | 0 | 0 | 6 | 3/4/5 | 12/0/0 | 15 | name | css-break/borders | yes |
| 2 | 9 | 25 | 0 | 0 | 9 | 8/8/9 | 8/1/16 | 2 | mixed | css-break/block-max-height +1 | yes |
| 3 | 9 | 9 | 0 | 0 | 3 | 3/3/3 | 0/0/9 | 0 | mixed | css-view-transitions/auto-name-from-id-shadow +2 | yes |
| 4 | 8 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | mixed | css-position/position-absolute-root-element-flex +3 | yes |
| 5 | 8 | 8 | 0 | 0 | 3 | 2/3/3 | 0/8/0 | 31 | mixed | css-counter-styles/cssom/cssom-negative-setter +2 | yes |
| 6 | 7 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | name | css-lists/counter | yes |
| 7 | 7 | 9 | 0 | 0 | 3 | 3/3/3 | 2/6/1 | 6 | mixed | css-pseudo/first-letter-exclude-block-child-marker +2 | yes |
| 8= | 7 | 7 | 0 | 0 | 4 | 0/3/4 | 7/0/0 | 62 | name | css-ui/box-sizing | yes |
| 8= | 7 | 7 | 0 | 0 | 3 | 1/3/3 | 0/5/2 | 5 | name | css-values/attr-style-sharing | yes |
| 10 | 6 | 16 | 4 | 0 | 6 | 4/6/6 | 14/0/2 | 8 | name | css-writing-modes/ch-units-vrl | yes |
| 11 | 6 | 7 | 0 | 0 | 5 | 1/3/3 | 0/3/4 | 56 | name | css-sizing/aspect-ratio/abspos | yes |
| 12 | 6 | 6 | 0 | 0 | 2 | 2/2/2 | 3/0/3 | 0 | mixed | css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element +1 | yes |
| 13 | 5 | 21 | 8 | 1 | 9 | 3/9/9 | 19/0/2 | 30 | name | css-text-decor/text-decoration-inset | yes |
| 14 | 5 | 12 | 0 | 0 | 4 | 4/4/4 | 12/0/0 | 0 | mixed | css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional +3 | yes |
| 15= | 5 | 6 | 0 | 0 | 3 | 0/3/3 | 4/0/2 | 9 | name | css-contain/contain-content | yes |

The tried lines differ from the design's sample only in the source: the file holds the path from the repo root (amendment F7).
"Order below rank 22 means little: 154 groups count 3 or fewer." and 15 nothing-drawn, 47 only-by-rule tests come out as designed.

Other saved runs (ran): wave54-final and wave55-open are read, 178 groups each; wave56-open and wave35-webmap are refused in one line; wave56-open
with `--partial` starts with `PARTIAL: ...`. The page of wave55-final was opened in a headless browser: 180 of 180 pictures of the first ten groups loaded, and
I looked at two screens of it. I judged the layout only, not whether the groups hold.

## Backtest subcommand on the committed history (ran)

Exit 0, the three rules hold (50.00 over 45.00; 14.00 over 10.29; 50.00 over 35.25), the numbers of `goldens.json`. No grouping, ordering or
backtest code was touched by this builder.

## Each test shown to fail (ran on a copy; an unchanged copy, with the matching note ending, was 16 of 16 before and after)

| test | change on the copy | result | red tests (tests run) |
|---|---|---|---|
| C1 | drop the blank column | RED | C12, C1, C2 (16) |
| C1 | reasons kept in the JSON | RED | C1 (16) |
| C1 | --top cuts the JSON too | RED | C12, C1 (16) |
| C1 | time of writing in the JSON | RED | C1 (16) |
| C1 | passing cells counted in tried lines | RED | C1 (16) |
| C2 | delete one legend row | RED | C2 (16) |
| C2 | one legend word changed | RED | C2 (16) |
| C3 | argument check accepts everything | RED | C3 (16) |
| C3 | plan flags not refused by name | RED | C3 (16) |
| C3 | rank accepts two runs | RED | C3 (16) |
| C3 | top 0 accepted | RED | C3 (16) |
| C3 | file as run not refused by name | RED | C3 (16) |
| C3 | --html target not checked | RED | C3 (16) |
| C3 | flag name not put right | RED | C3 (16) |
| C3 | over-an-input check dropped | RED | C3 (16) |
| C3 | two outputs on one path accepted | RED | C3 (16) |
| C3 | unwritable file not checked | RED | C3 (16) |
| C3 | history not checked | RED | C3 (16) |
| C3 | JSON written before the checks of --html | RED | C3 (16) |
| C4 | messages merged | RED | C4 (16) |
| C4 | PARTIAL line dropped | RED | C4 (16) |
| C4 | PARTIAL not first | RED | C4 (16) |
| C5 | web cells dropped from the JSON | RED | C5, C10, C12 (16) |
| C5 | failing total counts passing cells | RED | C5, C12, C1, C4 (16) |
| C5 | group blank counts wrong | RED | C5, C12, C1 (16) |
| C6 | "expected" in the legend | RED | C6, C2 (16) |
| C6 | "%" on the page | RED | C6 (16) |
| C6 | "likely" in the partial sentence | RED | C6, C4 (16) |
| C6 | "probability" in the backtest | RED | C6 (16) |
| C7 | default to no history | RED | C3, C7 (16) |
| C7 | HISTORY NOT READ line dropped | RED | C7 (16) |
| C8 | naive main check | RED | C8 (16) |
| C9 | process.exit | RED | C9 (16) |
| C10 | escaping skipped | RED | C6, C10 (16) |
| C10 | quote not escaped | RED | C10 (16) |
| C10 | links not encoded | RED | C10 (16) |
| C10 | absolute links | RED | C10 (16) |
| C10 | missing pictures not counted | RED | C10, C1 (16) |
| C10 | missing picture silent | RED | C10 (16) |
| C10 | reference picture left out | RED | C10, C1 (16) |
| C10 | a TO DO line dropped | RED | C10 (16) |
| C10 | blank shown as FAIL | RED | C10 (16) |
| C10 | near-bar mark dropped | RED | C10 (16) |
| C10 | tried mark dropped | RED | C10 (16) |
| C10 | rule words dropped | RED | C10 (16) |
| C11 | note swapped | RED | C11 (16) |
| C11 | wrong waves in the note | RED | C11 (16) |
| C12 | 0.60 to 0.50 | RED | C11, C13, C12, C1 (16) |
| C13 | exit code always 0 | RED | C13 (16) |
| C13 | fewer shuffles | RED | C13 (16) |
| C14 | any note accepted | RED | C14 (16) |
| C14 | 16 of 15 accepted | RED | C14 (16) |
| C14 | third line accepted | RED | C14 (16) |
| C14 | missing note file ignored | RED | C14 (16) |
| C15 | eye line ignored | RED | C15 (16) |
| C16 | a blank-unknown count left out | RED | C16 (16) |
| C16 | a zero count printed | RED | C16, C1 (16) |
| C16 | control characters kept | RED | C16 (16) |
| C12 | largest list in rank order only | RED | C12 (16) |
| C12 | order floor 3 | RED | C12, C1 (16) |
| C1 | printed rows repeated in the largest list | RED | C12, C1 (16) |
| C1 | sum of history cells per source line lost | RED | C1 (16) |

An earlier round found one gap (a passing cell's history counted in the `tried:` lines stayed green); C1 now has such a cell.

## Differences from the design, and choices where it is silent

1. The history line is two lines: the sentence of amendment F6 word for word, then `21 failing cells marked tried.` (from section 4).
2. Legend `counted`: the extra words of amendment F are added after "Not a prediction", separated by semicolons.
3. One line explains the three rule words (presence, colour, coverage) under `Failed only by a rule` and on the page. Not in the design.
4. `renderHtml` also takes `note` and `eyeLine`, so the page carries the backtest note like the table, and it also returns `pictures` (the total).
   The page also shows the legend and every history row with its reason.
5. `Nothing to pick` and the partial sentence replace rows, legend and lists; the unknown counts and the last line stay.
6. `n of m pictures not found` is printed whenever `--html` is given, also when n is 0. m counts four pictures per test on the page.
7. PARTIAL reasons are not a field of the JSON (the schema has none): `partial` and `read.problems` hold the same facts. In the JSON,
   "history not read" is `"history": null`.
8. A malformed second line of the note file has its own message: `target-picker-note.txt: line 2 is not "Groups were checked by eye: <n> of 15 held."`.
9. Extra refusals: `--html` equal to `--json`, an existing output that is not writable or not a regular file, an empty output path.
10. Control characters in names are printed as `?` in table and page. The JSON keeps them.
11. Extra tests: C13 (backtest subcommand), C14 and C15 (note file), C16 (unknown counts). C3 checks the note file through C14, inside the test
   process, because no flag can name another note file.
12. `--tree-root` without `--html` is accepted and has no effect.

## REQUESTS

1. Integrator: replace line 1 of `target-picker-note.txt` by `Backtest on waves 52-54: the order did better than chance (a fit to known data, not proof).`
   C11 turns green with it (shown on a copy). The saved `table-wave55-final.txt` still shows the old line; re-create it if it is to be quoted.
2. Integrator: 16 tests here, in two files, for the stamped counts. Exclude lines in `code-paths.txt` for `target-picker.mjs`,
   `target-picker-print.mjs`, `target-picker-html.mjs` and `target-picker-note.txt`.
3. No defect found in the reader, the library or the backtest.

Not run: CI, Linux, the full tooling suite, doc-staleness-check.sh.

STATUS: PARTIAL — C11 is red until the integrator sets the real note line (REQUEST 1); everything else is done and proven
