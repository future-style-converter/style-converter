# Wave 64: samples nobody who wrote code had seen

| set | samples | file | verdicts | which letter was the new version |
|---|---:|---|---|---|
| first | 120 | `samples.json` | `judged-first.json` (s) | `key-1.json` |
| second | 60 | `samples-2.json` | `judged-first.json` (u) | `key-2.json` |

Pages whose `<html>` or `<body>` arranges, sizes or centres its content, written without looking at the code; drawn on both
phones with the code before the wave and with the code after the planned work; shuffled by `blind.py`; judged beside Chrome
by readers who did not know which version was new.

| right, before any repair from the sets | iPhone before | iPhone after | Android before | Android after |
|---|---:|---:|---:|---:|
| first set, 120 | 32 | 100 | 31 | 101 |
| second set, 60 | 17 | 48 | 16 | 47 |
| both, right or only a few px off | 51 | 154 | 51 | 157 |

These first checks are the fair numbers. No page was worse than before. Later repairs used the same samples.

Web was not read by eye. Samples with no clearly different pixel beside Chrome: first set 35 before, 105 after the planned work,
118 with the last code; second set 18, 54 and 58 (`web-pixels.txt`).

## The pictures of the last code

`judged-final.json`, not blind: only the 40 samples that were not right at the first check were read again, by the one who built
the wave.

| right | iPhone | Android |
|---|---:|---:|
| first set, 120 | 117 | 115 |
| second set, 60 | 58 | 55 |

What is wrong in the others is small but for two: u046 (a float in the middle of a paragraph) and u048 on Android (two buttons
under each other in a right-to-left body with a float). Queue items 63.7 and 64.2.

`pages-final.txt`: the 30 ordinary pages; with the last code. The iPhone pictures are the same as before
the wave. On Android three changed: in `news-article-floated-photo` the text beside the picture breaks its lines as Chrome does in
one more paragraph, in `magazine-feature` a few words stand a little differently, `signup-form` differs in one pixel. Of 196 older
property samples four pages differ on Android: a gap 1 px narrower, and words by a pixel.

## More pages

- `known-samples.json` (b) and `more-samples.json` (m, n): written by the one who built the wave.
- `check-pages.json` (c), `check-pages-2.json` (d, e), `check-pages-3.json` (g): pages for the findings of the checker
  (`check-findings.json`, `check-findings-2.json`). Of the nine points of the second check six were real (of the eighth
  one part of three), one was not, and two were read but seen in no picture (queue items 63.10 and 64.3).
- `line-samples.json` (i): written after the first closing run, for the faults it showed (boxes in a line with negative
  margins, cells with margins, tables with an absolute box, layers behind floats). i17 and i20 (Android) and i24 (both) are
  still wrong: queue item 64.2.
- `line-samples-2.json` (j): nine pages for the five findings of the check of those late repairs. Real and repaired: j01 (Android), j04
  (iPhone). Not real: j03, j07; j02 (the other side of j01) was right all the time. Older than the wave and left: j05, j06, j08, j09 (64.2).
- `line-samples-3.json` (k): turned boxes with negative margins, from the last check before the pull request. Repaired on Android: k01,
  k02, k03, k06. Older than the wave and left: k04 and k05 (Android), k06 (iPhone) (64.2).
- `open-samples.json` (f): faults that were seen and left; `small-samples.json` (h): the last causes, one to a page.
