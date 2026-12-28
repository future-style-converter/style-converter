# Wave 60: ordinary web pages

Goal: a normal web page looks right in the web, iPhone and Android runtimes, also in an app that uses the libraries, not only in the test apps.
Measure: 30 invented ordinary pages and 430 samples, one per CSS property (`../wave60-ordinary-pages/`), beside Chrome. The scored WPT pages must not lose; no gain is forecast there.

## Before (verdict by eye, 417 usable samples)

| | works | partly | broken |
|---|---:|---:|---:|
| web | 353 | 5 | 59 |
| iPhone | 224 | 50 | 143 |
| Android | 233 | 41 | 143 |

Per sample: `../wave60-gate/report/gallery-before.json`. Fault reports: `look/look-1.md` to `look-6.md`.

## Work

At most two builders at a time (16 GB Mac), each platform's work in one tree, one after the other. One commit per repair.

| step | tree | what | why |
|---|---|---|---|
| 1 | reader | custom properties, empty `::before`, entities, HTML attributes, cascade order, baked sizes, inline pieces; web fixes | touches nearly every page on every platform |
| 1 | ios | page view, steps 1 to 5 of `design/DESIGN-page.md` | page code leaves the test app; body padding counted twice |
| 2 | android | the same steps | twin |
| 2 | reader | inline SVG as a picture, named grid areas, container queries, web property gaps | 28 of the 59 broken web samples are inline SVG |
| 3 | ios, android | sentences that break (`box-sizing` on inline members), table grids, text-align, styled buttons and fields, picture size and corners, margins in em and rem | seen on 20 or more pages |
| 4 | ios, android | grid cells and flex items: stretch, tracks, wrap, grow, shrink | about 25 samples on each phone |
| 5 | ios, android | text beside floats, `design/DESIGN-float.md` | 9 pages |
| 6 | ios, android | property gaps left in the gallery | list after step 5 |
| 7 | ios, android | `StylePage` for apps, steps 6 to 9 | real apps |

Then: check by a second model, all suites, closing device run, pull request, illustrated report.
If time runs short, steps 6 and 7 are cut first, and the report says so.

## Not in this wave

Reference pictures and scoring, links, real form fields, sticky boxes (unless step 6 has room), dark canvas, the phone's text size setting.
The target picker's test is over (wave 57), so no lanes are taken from it; its ranking is kept in this folder.
