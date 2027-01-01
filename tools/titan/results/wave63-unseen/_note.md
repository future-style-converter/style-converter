# Wave 63: samples nobody who wrote code had seen

| set | samples | file | verdicts | which letter was the new version |
|---|---:|---|---|---|
| first | 120 | `samples.json` | `judged-first.json` | `key-1.json` |
| second | 60 | `samples-2.json` | `judged-2.json` | `key-2.json` |

Written without looking at the code; drawn on both phones with the code before the wave and with the code of the day;
shuffled by `blind.py`; judged beside Chrome by two readers who did not know which version was new.

| right of all | iPhone before | iPhone after | Android before | Android after |
|---|---:|---:|---:|---:|
| first set, before any repair from it | 8 of 120 | 115 | 8 of 120 | 114 |
| second set, before any repair from it | 0 of 60 | 51 | 0 of 60 | 50 |

These first checks are the fair numbers. Later repairs used the same samples.

## The pictures of the last code

`judged-final.json`: all samples once more, after every repair. Not blind, and the repairs used these samples, so this says only what
is left of them.

| right | web | iPhone | Android |
|---|---:|---:|---:|
| first set, 120 | 120 | 119 | 118 |
| second set, 60 | 60 | 57 | 59 |
| known samples, 50 | 50 | 48 | 49 |

Left: two floats side by side at the top of a page (s113, 63.2), a float after a paragraph (k032, 63.7), a first column 6 px too wide on
Android (s036), pale hairlines between head cells on the iPhone (u018, k021, 63.1), one pixel of a frame covered by a cut row on the
iPhone (u033), a pale line round white borders (u041, 63.8).

`pages-final.txt`: the 30 ordinary pages.

## What is still open

`open-samples.json` (h01 to h08): short pages for the faults in 63.1 to 63.4 of the queue, written by the one who built the wave. Drawn with
the last code and with dev before the wave: the same pictures, all wrong somewhere but h04.

## Web

Web was not read by eye. Its pictures compared with Chrome's pixel by pixel, all scroll positions of the 180 samples: 175 equal before
the wave (not s115, u005, u015, u034, u047), 177 after the planned work (not s115, u005, u047), 180 with the last code. The five were
right-to-left pages with fixed places and pages with a font size on the body.
