// tools/titan/block-caret-wiring.test.mjs — the caret family's CALL SITES
// (wave 56, lane L19). block-caret-bake.test.mjs calls the two helpers itself,
// so it stays green when nothing in the pipeline calls them; these tests go in
// through the entry points the pipeline uses.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

// css-ui/caret-color-block-shape-text-color-001.html, verbatim.
const REL = 'css/css-ui/caret-color-block-shape-text-color-001.html';
const TEST_001 = `<!DOCTYPE html>
<title>Paint the character overlapping a block caret with the second value of caret-color when it's non-auto</title>
<link rel="help" href="https://drafts.csswg.org/css-ui/#caret-color">
<link rel="match" href="caret-color-block-shape-text-color-001-ref.html">
<meta name="assert" content="When caret-color has a second <color> value and caret-shape is block, the character overlapping the caret is painted with that second color">
<style>
  div {
    font-size: 5em;
  }
  #target {
    caret-color: black white;
    caret-shape: block;
    caret-animation: manual;
  }
  #target:focus {
    outline: none;
  }
</style>
<div id="target" contenteditable spellcheck="false">abc</div>
<script>
  target.focus();
</script>
`;

// A throw-away corpus root holding that one test, so no WPT checkout is read.
// Its ref file is a STAND-IN — the test's own document: no ref of the corpus
// has a quoted `>` that changes its build, so none can pin the ref half.
const wpt = mkdtempSync(join(tmpdir(), 'caret-wiring-'));
mkdirSync(join(wpt, dirname(REL)), { recursive: true });
writeFileSync(join(wpt, REL), TEST_001);
writeFileSync(join(wpt, REL.replace('.html', '-ref.html')), TEST_001);
process.env.WPT_DIR = wpt; // read at import time, hence the dynamic imports
const { extractFixture } = await import('./extract-fixture.mjs');
const { staticPathsForHtml, postLoadAugmentFixture, closePostLoadBrowser } =
  await import('./post-load-extract.mjs');
after(async () => { await closePostLoadBrowser(); rmSync(wpt, { recursive: true, force: true }); });

// extractFixture refuses a test outside the bucket index, which is generated
// and gitignored: these two skip where it has not been built (CI).
const HERE = dirname(fileURLToPath(import.meta.url));
const skip = existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'tools/titan/wpt-buckets.json not built';

/** Each component's own text, in document order. */
const texts = (fixture) => Object.values(fixture.components).map((c) => c._text);

test('extractFixture: neither the test nor the ref half leaks the <meta> sentence', { skip }, async () => {
  const { fixture, refFixture } = await extractFixture(REL);
  assert.deepEqual(texts(fixture), ['abc']);
  assert.deepEqual(texts(refFixture), ['abc']);
});

test('postLoadAugmentFixture: the steady block caret is baked from the live page', { skip }, async () => {
  const { fixture } = await extractFixture(REL);
  const outcome = await postLoadAugmentFixture(fixture, REL); // headless Chromium
  assert.equal(outcome.status, 'extracted', outcome.reason);
  assert.equal(outcome.caret?.note, 'block caret baked');
  const [host] = Object.values(fixture.components);
  const [span] = Object.values(host.children);
  assert.deepEqual([span._text, host._text], ['a', 'bc']);
  assert.equal(span.properties['background-color'], 'black');
});

test('staticPathsForHtml: markup named inside a quoted <meta> value adds no element', async () => {
  // css-grid/placement/grid-placement-using-named-grid-lines-004.html, verbatim
  // from the <meta> on: its assert sentence names <custom-ident>, and the
  // document has no <body> tag.
  const html = `<!DOCTYPE html>
<meta name="assert" content="Grid placement algorithm is able to select the right line when using the '<integer> && <custom-ident>' syntax and there is an auto repeat().">
<style>
.grid {
  display: grid;
  width: 300px;
  height: 300px;
  grid-template-columns: [foo] repeat(auto-fill, 100px [foo]);
  grid-template-rows: repeat(auto-fill, [foo] 100px);
}
.grid > div {
  grid-area: 1 foo / 1 foo;
  background: green;
}
</style>
<p>Test passes if there is a filled green square and <strong>no red</strong>.</p>
<div class="grid">
  <div></div>
</div>
`;
  const { paths } = await staticPathsForHtml(html, join(wpt, REL));
  assert.deepEqual(paths.map((p) => p.tag), ['p', 'div', 'div']);
});
