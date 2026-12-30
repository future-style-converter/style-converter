# Wave 61: sizes in em, rem and calc()

Goal: a size in `em`, `rem`, `calc()` or another relative unit is drawn like the same size in px, for every property that takes a length, on the web, iPhone and Android.
Measure: 160 samples, each drawn once in px and once per unit; two sets of 120 samples that nobody had seen (`../wave61-unseen/`); the 30 ordinary pages of wave 60. The scored WPT pages must not lose; no gain is forecast there, because hardly any of them needs these sizes.

## Before (samples whose picture equals the px twin, of 160)

| | em | rem | calc |
|---|---:|---:|---:|
| web | 150 | 151 | 59 |
| iPhone | 91 | 91 | 24 |
| Android | 129 | 153 | 21 |

Not all 160 can be equal: a few have no picture of their own or stand in a unit that has another meaning there.

## Work

One lane at a time in its own copy, one commit per repair, at most two builders at once (16 GB Mac).

| step | lane | what |
|---|---|---|
| 1 | wire | the converter writes every math function in one form; web hands relative sizes on |
| 2 | phones | one pass over the document that turns every relative size into px before anything is drawn (`LengthsInForce`, both twins) |
| 3 | units | ch, ex, cap, ic, lh, viewport units, per cent beside a length, sizes in variables |
| 4 | boxes | grid, tables, numbers in calc(), small capitals (queue item 61.77) |
| 5 | units, boxes | repairs from three checks by a second model |

Then: the second unseen set, all suites, closing device run, pull request, illustrated report.

## What may move in the scored pages

Found by drawing all 1435 documents with the lanes' code. Every other picture must stay.

- Android: discard-multicol-001, -002 and -004 change by a few pixels and stay passing.
- iPhone and web: nothing.
- Five documents are written differently by the converter (`carriers.json`, wire); their pictures are the same on both phones.
- Known losses: none.
- Fixture net: a `text-shadow` in `rgba()` keeps its colour now, so the baselines of the text shadow samples in `visual-test.json` move. They are looked at and refreshed.

## Not in this wave

The root's own font size (62.38), sticky boxes, reference pictures and scoring.
