# fixtures/watchlist-check/

Inputs for `tools/titan/watchlist-check.test.mjs`.

| file | kind | what |
|---|---|---|
| `wave55.watchlist-746.txt` | derived (verbatim minus 3 lines) | the wave-55 watchlist as it stood BEFORE the post-gate regeneration: `results/wave55-plan/watchlist.txt` (sha256 `77f5873f…`) with its three L6 lines `css-grid/abspos/descendant-static-position-00{1,2}.html android` and `css-view-transitions/break-inside-avoid-child.html android` dropped (`grep -v -x -F`). It is the input of `results/wave55-plan/watchlist-check.wave54-final.out.txt`; the 746-line file itself is not in git history (squashed into a589df68). The readout lane reads it here and does not copy it. |
| `goldens.json` | synthetic | `runs` (the local runs the goldens read), `commits` (none), `records` (run / list / record per golden) and the derivation of the pinned list |
