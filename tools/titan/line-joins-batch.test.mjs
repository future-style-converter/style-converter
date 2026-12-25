// tools/titan/line-joins-batch.test.mjs — wave 57 lane L2, units U3 and U4: the BATCH runs both line joins.
//
// body-runs.test.mjs and contents-texts.test.mjs call the two passes themselves, so they stay green when the batch in
// extract-fixture.mjs forgets one. This test runs the program the gate runs, on two corpus pages, and reads what it wrote.
import test from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';

const HERE = fileURLToPath(new URL('.', import.meta.url));
const WPT = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const PAGES = ['css/css-text/boundary-shaping/boundary-shaping-001.html', 'css/css-display/display-contents-inline-001.html'];
// The program accepts only pages the (gitignored) bucket index lists.
const ready = PAGES.every((p) => existsSync(join(WPT, p))) && existsSync(join(HERE, 'wpt-buckets.json'));

test('the batch wraps body runs (U3) and joins the texts of box-less elements (U4)', { skip: ready ? false : 'WPT corpus or bucket index not present' }, (t) => {
  // Never into fixtures/wpt: a gate may be reading it.
  const out = mkdtempSync(join(tmpdir(), 'line-joins-'));
  t.after(() => rmSync(out, { recursive: true, force: true }));
  // The browser passes are off; neither page needs one.
  const env = { ...process.env, WPT_FIXTURES_ROOT: out, POST_LOAD_EXTRACT: '', BIDI_BAKE: '', VT_BAKE: '' };
  const r = spawnSync(process.execPath, [join(HERE, 'extract-fixture.mjs'), ...PAGES], { encoding: 'utf8', env });
  assert.equal(r.status, 0, r.stderr);
  const last = (file) => Object.values(JSON.parse(readFileSync(join(out, file), 'utf8')).components).at(-1);
  // U3: `of<span>f</span>ice` in the body is one text; without the pass "ice" stands alone here.
  assert.equal(last('css-text/boundary-shaping__boundary-shaping-001.json')._text, 'office');
  // U4: P, A S and S around a `display: contents` element; without the pass the box holds "PS".
  assert.equal(last('css-display/display-contents-inline-001.json')._text, 'PASS');
  // Both joins are named in the extraction log.
  assert.match(r.stdout, /boundary-shaping-001\.html .*\[body runs wrapped: 1\]/);
  assert.match(r.stdout, /display-contents-inline-001\.html .*\[contents texts joined: 1\]/);
});
