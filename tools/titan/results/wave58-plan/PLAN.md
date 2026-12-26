# Wave 58 plan

Goal set by the owner on 2026-12-26: fix everything that can be fixed, in about seven hours, with every model at work.

- **Base run:** `wave57-final`. The opening device run was left out on purpose: between commit 9310feb8, the code that run
  measured, and dev 9a5c2210 only tests and two tool scripts changed (`git diff --stat 9310feb8 9a5c2210`), and the changed
  tool answers the same on all 47235 WPT pages. A new run would measure the same code.
- **Ranking:** `target-picker-rank.json`, made on `wave57-final` before the lanes were chosen. The lanes cover the whole
  queue of `docs/BACKLOG.md` (58.1 to 58.42), so the order decided only who starts first.
- **Models:** builders are Opus 5.6, Fable 5.2 (the hardest layouts), Sonnet 5.6 and Haiku 5.5 (well described small work).
  Every lane is checked by another model than its builder.
- **New this wave:** builders see real Android pictures (one private emulator) and Mac-drawn iOS pictures before the device run.
- **New this wave:** a full audit of all 1434 tests on all three platforms, two readers each, for pictures that pass and are wrong.
- **Gate:** one full device run on the joined tree, every changed picture looked at, repairs, then the closing run and the fixture net.
  A lost cell stops the ship until its cause is found. No threshold, reference or baseline is lowered.

| lane | builder | queue items |
|---|---|---|
| L1-page-lift | opus | 58.4; the backdrop-filter-fixed-clip bullet of 58.35 (fixed boxes hoisted above later siblings); from 58.37: 'Boxes that should escape a clip', 'Static position of an absolute box inside an inline', 'iOS, a relative box is 100 px too low' |
| L2-android-heights | opus | 58.1, 58.2, 58.3, 58.23, and the first bullet of 58.39 (OutOfFlowOnlyBox, parents shorter than their child cut it) |
| L3-nested-columns | fable | 58.13 |
| L4-column-rows | opus | 58.14, 58.9, 58.11, the gray column rule in 58.12, the 'Columns' bullet of 58.40, and the balance-grid-container bullet of 58.34 (layout only) |
| L5-vertical-line | fable | 58.15 |
| L6-vertical-tables | opus | 58.21, 58.10, and from 58.37 'The orange frame of a vertical grid' and 'A selected list drawn as five options'; the VerticalFlexAxes remark in 58.40 |
| L7-tables | opus | 58.22, 58.6, the 'Tables' bullet of 58.40 |
| L8-floats | fable | 58.16, 58.17, and the between-float-and-text bullet of 58.34 |
| L9-generated-boxes | opus | 58.18, 58.28, 58.30 |
| L10-inline-members | fable | 58.20, and from 58.35 backdrop-filter-inline-positioning and backdrop-filter-backdrop-root-clip-path-2 (inline boxes stacked as blocks); from 58.25 text-decoration-decorating-box-001 |
| L11-first-letter | opus | 58.24 |
| L12-underlines | opus | 58.25 without decorating-box-001; the 'Text' bullet of 58.40 |
| L13-borders-zoom | sonnet | 58.7, 58.8 including dashed outlines |
| L14-margins | opus | 58.27, the third bullet of 58.39, 58.5, backdrop-filter-border-radius-change from 58.35, the 'Margins' bullet of 58.40 |
| L15-lists-text | opus | 58.38, 58.36, and from 58.37: the counter that starts again in every parent, second line after an inside marker, hyphenate-character, the gap after the minus sign, hanging-scrollable, text lines cut after a transition, the 1 px strip of the link colour |
| L16-colours-bold | opus | 58.29, and from 58.37 'Bold and slanted words in a plain sentence lose their style' |
