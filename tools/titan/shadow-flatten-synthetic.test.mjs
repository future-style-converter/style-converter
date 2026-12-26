// tools/titan/shadow-flatten-synthetic.test.mjs — the branches of the wave-56
// shadow-tree pass that no corpus test reaches, each on a small page written to
// a temporary folder. They need the headless browser (CI installs none, so they
// skip there); the CLI half also needs the gitignored bucket index, because the
// extractor accepts only paths that index lists.

import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer';
import { flattenLivePage } from './shadow-flatten.mjs';
import { hasUnreadableRoot } from './shadow-flatten-live.mjs';
import { closePostLoadBrowser, getBrowser } from './post-load-extract.mjs';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const TMP = mkdtempSync(join(tmpdir(), 'shadow-flatten-'));
after(async () => { await closePostLoadBrowser(); rmSync(TMP, { recursive: true, force: true }); });

const hasBrowser = async () => { try { return existsSync(await puppeteer.executablePath()); } catch { return false; } };
const live = { skip: await hasBrowser() ? false : 'no headless browser installed' };

/** A page whose #h hosts `shadow`; `light` is the host's own content. */
const page = ({ shadow = '', light = '', head = '', script = '', host = '<div id="h">$</div>' }) =>
  `<!DOCTYPE html><html><head>${head}</head><body>${host.replace('$', light)}<script>
  const root = h.attachShadow({ mode: 'open' }); root.innerHTML = ${JSON.stringify(shadow)}; ${script}</script></body></html>`;
let n = 0;
/** One page's source → `{ reason }`, or `{ body }`: the flat body's markup. */
async function flatten(src) {
  const file = join(TMP, `p${n += 1}.html`);
  writeFileSync(file, src);
  const { reason, html } = await flattenLivePage(file);
  return reason ? { reason } : { body: html.slice(html.indexOf('<body')), html };
}
const bodyOf = async (parts) => { const r = await flatten(page(parts)); assert.equal(r.reason, undefined); return r.body; };
const reasonOf = async (parts) => (await flatten(page(parts))).reason;

test('a slot without assigned nodes shows its own children', live, async () => {
  const body = await bodyOf({ light: 'never drawn', shadow: '<p><slot name="none">fallback</slot></p>' });
  assert.match(body, /<p>fallback<\/p>/);
  assert.doesNotMatch(body, /never drawn/);
});

test('bare text keeps the style a box-less element gives it', live, async () => {
  const shadow = '<style>.c{display:contents} .g{color:rgb(0,128,0)}</style><p><i class="c g">styled</i></p><p><b class="c" style="font-weight:400">plain</b></p>';
  const body = await bodyOf({ shadow });
  assert.match(body, /<p><i class="c g" style="[^"]*color: rgb\(0, 128, 0\);[^"]*">styled<\/i><\/p>/);
  assert.match(body, /<p>plain<\/p>/, 'same text style as the parent: no element needed');
});

test('a declaration made redundant by a later one is taken back', live, async () => {
  // overflow-x computes to `auto` only because overflow-y is not visible.
  const body = await bodyOf({ shadow: '<div style="overflow-y:hidden">x</div>' });
  assert.match(body, /<div style="overflow-y: hidden;">x<\/div>/);
});

test('visited colours reach a shadow tree whose host is inside the link', live, async () => {
  const body = await bodyOf({
    head: '<style>a:visited{color:rgb(0,128,0)} a:link{color:rgb(255,0,0)}</style>',
    host: '<a href=""><span id="h"></span> tail</a>', shadow: '<span>in</span><div style="border:1px solid">box</div>',
  });
  assert.match(body, /<a [^>]*color: rgb\(0, 128, 0\)/);
  assert.doesNotMatch(body, /255, 0, 0/, 'no shadow element is pinned to the unvisited colour');
});

test('generated content in a link is refused: its painted colour is not read', live, async () => {
  assert.equal(await reasonOf({ shadow: '<style>a::before{content:"x"}</style><a href="">l</a>' }), 'generated-content-in-link');
});

test('empty elements the extractor knows by tag get no display pin', live, async () => {
  const body = await bodyOf({ shadow: 'a<br>b<hr><input><img alt=""><div></div>' });
  assert.match(body, /<hr>/);
  assert.match(body, /<br>/);
  assert.match(body, /<input>/);
  assert.match(body, /<img alt="">/);
  assert.match(body, /<div style="display: block;"><\/div>/, 'an empty container still says what box it is');
});

test('pseudo-elements the extraction cannot carry refuse the page by name', live, async () => {
  const styled = (sel) => reasonOf({ shadow: `<style>@media screen { ${sel} { color: red } }</style><p>text</p><input placeholder="x">` });
  assert.equal(await styled('p::first-letter'), 'pseudo-element-undeliverable (::first-letter)');
  assert.equal(await styled('p:first-line'), 'pseudo-element-undeliverable (::first-line)');
  assert.equal(await styled('input::placeholder'), 'pseudo-element-undeliverable (::placeholder)');
  assert.equal(await styled('p::before::marker'), 'pseudo-element-undeliverable (::before::marker)');
  assert.equal(await styled('p[title="::first-line"], p::before, ::slotted(b)'), undefined);
  assert.equal(await reasonOf({ head: '<style>html::before{content:"root"}</style>', shadow: '<p>x</p>' }), 'root-pseudo-element');
  // For another medium the rule draws nothing.
  assert.equal(await reasonOf({ shadow: '<style>@media print { p::first-line { color: red } }</style><p>x</p>' }), undefined);
});

test('a closed root a script attached is read, nested ones too, and stays closed for the page', live, async () => {
  const { body } = await flatten(`<!DOCTYPE html><div id="h">light text</div><script>
    const m = 'clo' + 'sed', root = h.attachShadow({ mode: m }); root.innerHTML = '<p id="in"></p>';
    root.firstChild.attachShadow({ mode: m }).innerHTML = '<b>' + h.shadowRoot + '</b>';</script>`);
  assert.match(body, /<p id="in"[^>]*><b>null<\/b><\/p>/, 'the page script itself reads null');
  assert.doesNotMatch(body, /light text/);
});

test('a page opened without the document-start hook reads as before it: open roots yes, closed roots refused', live, async () => {
  const tab = await (await getBrowser()).newPage();   // no rememberClosedRoots on this one
  try {
    const attach = (mode) => tab.setContent(`<!DOCTYPE html><div id="h">light</div><p>no root</p><script>
      h.attachShadow({ mode: '${mode}' }).innerHTML = '<b>drawn</b>';</script>`);
    await attach('open');
    assert.equal(await hasUnreadableRoot(tab), false);
    // An element without a root answers null; it threw here when the list was read unguarded.
    assert.deepEqual(await tab.evaluate(() => [h.shadowRoot.textContent, document.querySelector('p').shadowRoot]), ['drawn', null]);
    await attach('closed');
    assert.equal(await hasUnreadableRoot(tab), true);
  } finally {
    await tab.close();
  }
});

test('a declarative closed root is refused, also when a script wrote it', live, async () => {
  // Written by the parser: no attachShadow call, so nothing was remembered.
  const src = '<div><te\' + \'mplate shadowrootm\' + \'ode="closed"><p>drawn</p></template>light</div>';
  assert.equal((await flatten(`<!DOCTYPE html><body><script>document.write('${src}');</script>`)).reason, 'closed-shadow-root');
});

test('reftest-wait: the finished page is read, an unfinished one is refused', live, async () => {
  const wait = (then) => flatten(page({ shadow: '<p style="color:rgb(255,0,0)">not ready</p>',
    script: `document.documentElement.className = 'reftest-wait'; ${then}` }));
  const done = await wait(`onload = () => setTimeout(() => { const p = root.querySelector('p');
    p.style.color = 'rgb(0,128,0)'; p.textContent = 'ready'; document.documentElement.className = ''; }, 400);`);
  assert.match(done.body, /<p style="color: rgb\(0, 128, 0\);">ready<\/p>/);
  assert.equal((await wait('')).reason, 'reftest-wait-never-cleared');
});

test('pages with a state the flat document cannot hold are refused by name', live, async () => {
  assert.equal(await reasonOf({ shadow: '<p>0</p>', script: "setInterval(() => { root.firstChild.textContent += 'x'; }, 20);" }), 'not-time-stable');
  assert.equal(await reasonOf({ shadow: '<div style="height:20px;overflow:hidden"><p style="height:90px">x</p></div>', script: 'root.firstChild.scrollTop = 10;' }), 'scroll-offset-undeliverable');
  assert.equal(await reasonOf({ shadow: '<style>@keyframes k{to{color:red}} p{animation:k 9s paused}</style><p>x</p>' }), 'animation-in-flat-tree');
  assert.equal(await reasonOf({ shadow: '<p>x</p>', script: "const s = new CSSStyleSheet(); s.replaceSync('p{color:red}'); root.adoptedStyleSheets = [s];" }), 'adopted-stylesheet');
  assert.equal(await reasonOf({ shadow: '<style>@counter-style c{system:cyclic;symbols:X} p::before{content:counter(n,c)}</style><p>x</p>' }), 'shadow-counter-style-in-content');
});

// ── The fixture and the CLI: a temporary corpus under one listed path ────────
const REL = 'css/selectors/invalidation/nth-child-in-shadow-root.html';
const indexed = { skip: live.skip || (existsSync(join(HERE, 'wpt-buckets.json')) ? false : 'bucket index not present') };

/** Run the real extraction CLI on `src`; returns its log line and fixture. */
function cli(src) {
  const [wpt, out] = [join(TMP, 'wpt'), join(TMP, 'out')];
  mkdirSync(dirname(join(wpt, REL)), { recursive: true });
  writeFileSync(join(wpt, REL), src);
  writeFileSync(join(dirname(join(wpt, REL)), 'ref.html'), '<!DOCTYPE html><p>ref</p>');
  writeFileSync(join(dirname(join(wpt, REL)), 'f.ttf'), 'only its presence is checked');
  rmSync(out, { recursive: true, force: true });
  const run = spawnSync(process.execPath, [join(HERE, 'extract-fixture.mjs'), '--post-load', '--bidi-bake', REL],
    { encoding: 'utf8', env: { ...process.env, WPT_DIR: wpt, WPT_FIXTURES_ROOT: out } });
  const log = run.stdout.split('\n').find((l) => l.startsWith('extracted ')) ?? `no fixture written: ${run.stderr}`;
  const file = join(out, 'selectors', 'invalidation__nth-child-in-shadow-root.json');
  return { log, fixture: existsSync(file) ? JSON.parse(readFileSync(file, 'utf8')) : null };
}
// The unsupported rule asks for the post-load overlay, `dir=rtl` for the bidi
// bake; the web font arrives by script, so only the flat document names it.
const head = '<link rel="match" href="ref.html"><style>p:hover{color:red} p:is(:focus-visible){color:red}</style>';
const cliPage = (script) => page({ head, shadow: '<p>shadow</p>', host: '<p dir="rtl">\u05d0\u05d1 abc</p><div id="h">$</div>',
  script: `document.head.append(Object.assign(document.createElement('style'), { textContent: '@font-face{font-family:F;src:url(f.ttf)}' })); ${script}` });

test('CLI: a flattened page skips the passes that re-open the authored page, and carries its web font', indexed, () => {
  const { log, fixture } = cli(cliPage(''));
  assert.match(log, /\[shadow: flattened\]/);
  assert.doesNotMatch(log, /post-load|bidi-bake/);
  assert.deepEqual(fixture.fontFaces?.map((f) => f.family), ['F']);
});

test('CLI: a page fault costs the pass, not the fixture, and the other passes still run', indexed, () => {
  const { log, fixture } = cli(cliPage("Element.prototype.computedStyleMap = () => { throw new Error('broken page'); };"));
  assert.match(log, /\[shadow: errored — .*broken page/);
  assert.match(log, /post-load/);
  assert.match(log, /bidi-bake/);
  assert.ok(fixture.components, 'the static fixture is written');
});
