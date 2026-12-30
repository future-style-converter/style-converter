# Samples nobody had seen

Two sets of 120 small samples with relative sizes, written by a model that did not
know the code. Each was drawn once with and once without its declaration, beside Chrome.

| set | opened | web | iPhone | Android |
|---|---|---:|---:|---:|
| 1, rough mark by pixels | before the repairs | 119 | 84 | 82 |
| 1, rough mark by pixels | after the repairs | 119 | 110 | 106 |
| 2, read by Fable, picture by picture | once, on the final code | 120 | 113 | 116 |

Set 1 was used for repairs, so its second row says little. Set 2 was opened after the
last repair and nothing was changed for it. The rows of set 1 count another letter
face as wrong now and then; set 2 does not.

What is wrong in set 2 (`samples-2-judged.json`):

- 087 `margin-top: 2rlh`, both phones: 36 px, not 40. The only fault of a unit. The line
  height of the root is not in the document that the phones get.
- 024, 053, both phones: a box with `position: absolute` in a wrapper that is not
  positioned counts `right`, `bottom` and `inset` from the wrapper. The same in px, and
  the same before the wave (drawn).
- 015, both phones: a smaller word in a larger line, second line: the line is as low as
  the small letters. The same in px by the reading of the pictures.
- 027, 094, iPhone: bare text in columns stays in one column. The same in px.
- 102, iPhone: `drop-shadow` paints the letters of an opaque box a second time.

# The older samples, drawn again with the final code

The 430 property samples and the 144 unseen samples of wave 60 were drawn again on all three
platforms. 24 samples have another picture on at least one platform than at the end of wave 60;
Fable read these beside Chrome, the verdicts of the others stand. Each picture that changed is
nearer to Chrome, but for `font-variant-caps: small-caps` on Android (smaller letters of the
right height in another face).

| samples a picture can judge | | web | iPhone | Android |
|---|---|---:|---:|---:|
| 417 samples of 371 properties (`properties-now.json`) | wave 60 | 410 | 412 | 405 |
| | now | 410 | 412 | 405 |
| 141 unseen of wave 60 (`wave60-samples-now.json`) | wave 60 | 133 | 107 | 115 |
| | now | 136 | 124 | 125 |

Every sample of wave 60 that failed by `em` or `calc()` works now. What still fails has other causes.

Before the wave there is no table by verdict for the first 120 samples; `measured-1-before-repairs.json` holds
what was measured. `pages-final.txt` compares the 30 ordinary pages before and after the wave.

The second set was drawn with the code of dev 2d328341d too. 65 of its 120 samples have another picture there on at
least one platform; Fable judged those by the same rule (`samples-2-before.json`), the others keep their verdict.

| 120 samples, right | web | iPhone | Android |
|---|---:|---:|---:|
| before the wave | 104 | 54 | 61 |
| now | 120 | 113 | 116 |

One got worse: 087 (`margin-top: 2rlh`) was 38 px on both phones and is 36 px now, Chrome has 40.
