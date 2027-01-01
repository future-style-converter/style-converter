# wave 63, lane reader: <html> and <body> say the same thing by different names

Branch wave63/rtl, one commit (8948771b2). Files, all in tools/titan: `root-scopes.mjs` (new, the rule) and its test, `extract-fixture.mjs`, `root-rem.mjs`, `body-box.mjs` (one export), `extract-fixture.test.mjs`. No runtime file, no converter file.

## U1 body-over-html

What was wrong. The reader folds <html> and <body> into one bag (`propsForBodyRoot`). The body does not contain the top-level boxes in the document, so their inherited values are copied from that bag (`rootInheritedBakeProps`). `rootPropsWithFontShorthand` built the copy as `{ ...derived from font, ...bag }`: any longhand in the bag beat the shorthand, whoever wrote it and wherever it stood. The body itself was right only because the converter expands from left to right.

The same fault, found by drawing 72 small pages on web beside Chrome: 47 were wrong, 43 of them for this reason and right now, 4 for another one (see the end):
- `font` of the body against size, line height, weight, slant or family of <html>, `:root`, a style attribute, a class rule, an @media rule; also with `html{font-size:62.5%}`; also on one element (`body{font-size:16px;font:14px Arial}`).
- `html{font:…} body{font:inherit}`.
- importance and specificity were not asked on the root: `:root{color:red} html{color:blue}`, `body{color:red!important} body{color:blue}`.
- `html{background:none}` hid the background of the body; `body{background:none}` hid the `background-color` of <html>.
- margin and padding: `body{padding-top:20px} html{padding:0}` lost the 20px; `html{padding-left:30px} body{padding:10px}` lost one of the two.
- `body{word-wrap:break-word}` reached no paragraph.
- `body{font:caption}` reached no box (the converter knew it).
- `em` size of a body with a background of its own on a coloured <html> with another root size.

What changed. `settleRootScopes` (root-scopes.mjs), called right after `propsForBodyRoot`: each element by its own cascade (`propsForElement`), then the body over <html>. `rootPropsWithFontShorthand`: the later of longhand and shorthand counts. `parseFontShorthand`: the six system names give the values FontExpander.kt writes. `rootFontPx`: `font: inherit` is the size around it.
<html>'s margin and padding become padding of the one box that is left (nothing collapses with them), and margin where the body is a box of its own (height or border).

Proof
- 1435 scored tests read, converted, split, `diff -rq` with per-test-ir of wave62-final: 30 sections, 1435 = 1435 documents, 0 differ. Run with the final code.
- The 30 ordinary pages: 60 files (page and reference) read with and without the change: none differs.
- The 180 unseen samples: three documents change: u047 (the fault), u005 (`html{font-size:16px} body{font:14px/20px Arial}`: the size was 16 in the wrapper), s062 (html 18px behind the body's font; same values, one key fewer). u005 and s062 were drawn: web 0/0, phones as Chrome.
- u047 on web 0/0 at 0, 200 and 390; iPhone 1975/1, 2172/2, 1991/1; Android 2175/213, 2327/217, 2194/191 (different pixels / solid): text 14px everywhere, only letter shapes differ.
- 17 pages of my own (and k04, k05, k07, g20, v01 by numbers, k07 looked at) on web, iPhone and Android, looked at beside Chrome (h01 to h08 with heading, loose text, list, table, button, pre; k02, k03, k06, k12, g05, g30, a08, a23, b03): right, except k06 on web, see below. The sheets were not kept.
- Web only: 72 + 47 pages. Still different: the ones below, and four with a few faint pixels (a13 19, a31 16, g25 22, h08 324, 0 solid: fractions of a px).
- root-scopes.test.mjs: 8 tests, 7 red without the change. tools/titan: 3084 tests, 0 failures, 61 skipped. spec-cite-validate: 15 green. No converter code touched, so no converter test run.

Pins changed (extract-fixture.test.mjs, all "wave35 FX"): the system names are no refusal any more (three tests; the converter has written 16px Arial for them since wave 60, the pin said "neither side"); "explicit longhand beats the derived one" now says "behind `font`" and has a row for one in front.

Risks. `body{…}` rules now count by specificity and importance on the root as everywhere else. A page with `*{margin:10px}` is left as it was: our reference sets margins of <html> and <body> to 0 at the same weight, so Chrome's picture there is no measure.

## What stays wrong (seen, not touched)
- Values in `em` or `%` are copied as written, CSS hands down the computed length: `body{font:16px/150% Arial}`, `line-height:1.5em`, `letter-spacing:.1em` are wrong in a box with another font size (e01 to e04). In `rootInheritedBakeProps`; unitless line heights are right.
- WEB runtime: a body that holds its content as a box (a height or a border) has its padding counted twice, once by the page and once by the box: `body{height:300px;padding:10px}` stands at 20 (k04, k06, k07, g20). Both phones are right (k04, k06, k07, g20 drawn). Old; not the reader. Such a body beside a padded <html> looks worse on web than before (g20: 8769/548 -> 13086/5605, text size right now but 10 px too far in instead of too little): the document is right, the phones show it.
- k07: Chrome's frame goes to the bottom of the window because our reference gives every body `min-height: 100vh`; ours ends at its 200px.
- <html> with a border or a `max-width` and `margin: 0 auto` beside other values on the body: one box stands for two (g17: the upper border is missing; g13: the page is not centred). Same before and after.
- `font-variant` and small capitals on <html> or <body> are not handed on at all (not in the list of inherited names; v01, all three platforms). Same before and after.

STATUS: COMPLETE

## U2: the two root elements by themselves, after a last read by a second model

- Wrong, brought in by U1: the cascade for `<html>` and `<body>` got a chain with `html > body` in front, so `body *`, `html *` and `.dark *` matched the two elements themselves. `html{color:#333} body *{color:red}` gave a red page, `body{background:#fafafa} body *{background:transparent}` lost the page's ground. No scored document and none of the 30 pages has such a pair of rules.
- Changed: `propsForElement` takes the chain as given when it is asked for a root element (`asRoot`). A negative margin of `<html>` is left as it was and no longer becomes a negative padding. `font: revert` on `<body>` asks `<html>` for its size.
- Proof: three new tests in `root-scopes.test.mjs`, red with the old sources, 11 of 11 now. All 1435 scored tests read, converted and compared again with per-test-ir of `wave62-final`: 0 differ.
