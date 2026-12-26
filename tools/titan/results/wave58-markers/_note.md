TREE: $LAB/trees/L22

# Lane L22-markers (items A4.2, A8.1, A8.8, A12.12)

## U1-cjk-branch-stem (A4.2), commit 6160a0a2
- Wrong: cjk-earthly-branch / cjk-heavenly-stem were "untranscribed", so no markerText; both natives numbered 1., 2., ...
- Change: tools/titan/counter-style-table.mjs (FIXED: system fixed, fallback cjk-decimal, suffix U+3001); names removed from UNTRANSCRIBED (counter-style-names.mjs).
- Test: "REAL corpus: earthly-branch and heavenly-stem rows are the reference strings" (reads the six authored pages); seen failing with the old table.
- Pictures: web probe 6/6 PASS (.99-1.0, web unchanged in kind). iOS (mac.sh), pixels unlike ref before->after: 201 9425->5361, 202 35290->32196, 203 2100->1702, 204 7634->4543, 205 35799->32372, 206 2139->1681. Looked: 201/203/206 now match the reference.
- Still wrong: 202 and 205, long rows: the text after an inside marker wraps beside the marker and lines overlap (A4.3 / 58.37, lane L15's "second line after an inside marker"). They overlapped before too.
- Not done on purpose: inject-wpt-block.mjs still excludes 201/202/204/205 from native scoring ("font-bound"). The pictures say the failure was the missing strings, so that exclusion should be re-judged (a scoring change, not mine).

## U2-extends-bullet (A8.1), commit b79ac8d9
- Wrong: an author @counter-style that extends disc/circle/square painted "1." on all three.
- Change: counter-style-bake.mjs (BULLET_GLYPH, extendedBulletSymbol): writes the symbol as a <string> list-style-type, the path disclosure styles already take. Square is U+25A0 (what Chrome paints in the refs; the spec text says U+25AA). A prefix/suffix override on such a rule is still not read (no corpus case).
- Test: "REAL corpus: an author rule extending a bullet gets the bullet its ref paints"; seen failing. Replaces the pin "T7: an author rule extending a bullet is out of scope like the bullet", which encoded the defect.
- Pictures: web probe marker-text-matches disc/circle/square .9992-.9998 PASS, was "1."; iOS 567->232, 568->236, 655->345; looked, all show the bullet. disclosure-styles document unchanged.

## U3-mono-hyphen (A12.12), commit c4c93285
- Wrong: natives' monospace hyphen 0.25 em wide, refs (Menlo) 0.52 em.
- Change: tools/titan/fonts/mono-pin/*.ttf, U+002D and U+2010 redrawn to Menlo's ink boxes (same advance), glyph hinting removed, renamed "Titan Mono Pin" (file names unchanged); README.
- Test: mono-pin.test.mjs "the committed faces draw U+002D and U+2010 with Menlo's ink boxes"; seen failing with the old faces.
- Pictures (iOS): hyphenate-character-004 3521->3330, limit-chars-001 1702->1486, none-012 1694->1536, none-013 1611->1516; all others equal or lower except auto-control +6 and vertical-001 +5 pixels. Looked at six: the hyphen is now the reference's.

## A8.8 dropped (no change)
Rendered counter-list-item-2.html and its ref in headless Chrome 155: the test shows "3. 3", the ref "2. 2.2". Chrome itself does not meet the reference; our three platforms match Chrome. Nothing to fix.

## Checks
node --test counter*.test.mjs, mono-pin, wpt-not-applicable, inject-wpt-block, extract-fixture*: all pass (one first-run failure came from my web probe's leftover fixtures/wpt, removed).

## Android pictures
NONE: no Android picture was obtained. The first droid.sh run failed in the feeder ("Transport endpoint is not connected" on the lab emulator's app folder, FEED rc=1); the emulator answered again afterwards, but the retry was still queued at the 04:05 deadline and I removed my own queued job. The Android cells below are predictions: U1/U2 change only document data that Android already reads (meta.markerText, a <string> list-style-type), U3 only the font files the feeder pushes. Run: droid.sh with the 33 stems of carriers.json, with a web probe's documents for U1/U2. Also check there the size of the U+25A0 and U+25E6 glyphs.

## Next wave
- 202/205 need the inside-marker wrap (A4.3).
- Re-judge the native exclusion of css3-counter-styles-201/202/204/205.

STATUS: PARTIAL — Android pictures not taken (queue); code, tests, web and iOS proof done
