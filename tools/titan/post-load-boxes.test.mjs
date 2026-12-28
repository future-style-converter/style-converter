// tools/titan/post-load-boxes.test.mjs — wave 60: what the live page says has to land on the component it was said of.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, relative } from 'node:path';
import { fileURLToPath } from 'node:url';
import { fixtureStem } from './safe-name.mjs';
import { skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture, staticPathsForHtml } from './post-load-extract.mjs';

after(() => closePostLoadBrowser());
const tagsAt = async (html) => (await staticPathsForHtml(html, '/x/page.html')).paths.map((p) => `${p.path.join('.')} ${p.tag}`);

test('a plain span in a flex container is counted, for it is a component of its own', async () => {
  const button = '<button class="q"><span>When?</span><span class="sign">+</span></button>';
  assert.deepEqual(await tagsAt(`<style>.q { display: flex }</style><body>${button}</body>`), ['0 button', '0.0 span', '0.1 span']);
  // In a line of text its words belong to the button.
  assert.deepEqual(await tagsAt(`<style>.q { color: red }</style><body>${button}</body>`), ['0 button', '0.0 span']);
});

test('the height of a table is the height of its rows, without the caption', skipLive('css/css-pseudo/first-letter-005.html'), async () => {
  const dir = mkdtempSync(join(tmpdir(), 'caption-'));
  try {
    const file = join(dir, 'page.html');
    writeFileSync(file, `<!DOCTYPE html><style>table { border-spacing: 0 } caption { height: 21px; margin-bottom: 4px } td { padding: 0; height: 30px }</style>
<body><table><caption>May</caption><tbody><tr><td>1</td></tr></tbody></table><table><tbody><tr><td>1</td></tr></tbody></table></body>`);
    const rel = relative(process.env.WPT_DIR ?? fileURLToPath(new URL('../wpt', import.meta.url)), file);
    const root = {};
    for (const { path } of (await staticPathsForHtml(readFileSync(file, 'utf8'), file)).paths) {
      let [map, id] = [root, fixtureStem(rel)];
      for (const i of path) { id += `__${i}`; map = (map[id] ??= { properties: {}, children: {} }).children; }
    }
    const { status, reason, records } = await postLoadAugmentFixture({ _wpt: {}, components: root }, rel);
    assert.equal(status, 'extracted', reason);
    assert.deepEqual(records.filter((r) => r.tag === 'table').map((r) => r.styles.height), ['30px', '30px']);
  } finally { rmSync(dir, { recursive: true, force: true }); }
});
