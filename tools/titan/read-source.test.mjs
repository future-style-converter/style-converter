// tools/titan/read-source.test.mjs — a UTF-8 byte order mark is never page text (see read-source.mjs for the rule).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, promises as fsp, readFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { readSource, stripByteOrderMark } from './read-source.mjs';
import { extractFixture, resolveImports } from './extract-fixture.mjs';

// The corpus and its bucket index are not in every checkout: the corpus pins skip there, like the other extractor pins.
const REPO_ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');
const WPT_DIR = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');
const COUNTER = 'css/css-lists/counter-001.html';
const VERTICAL = 'css/css-text/hyphens/hyphens-vertical-001.html';
const ready = (t) => existsSync(join(WPT_DIR, t)) && existsSync(join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json'));

test('stripByteOrderMark: removes one leading U+FEFF and nothing else', () => {
  assert.equal(stripByteOrderMark('\uFEFF<!doctype html>'), '<!doctype html>');
  // The decoder strips the signature once; a second one is a real (invisible) character of the document.
  assert.equal(stripByteOrderMark('\uFEFF\uFEFFx'), '\uFEFFx');
  // Not at the start: content.
  assert.equal(stripByteOrderMark('a\uFEFF'), 'a\uFEFF');
  assert.equal(stripByteOrderMark(''), '');
});

test('readSource: strips the mark from a file and still throws for a missing one', async () => {
  const dir = await fsp.mkdtemp(join(tmpdir(), 'read-source-'));
  try {
    await fsp.writeFile(join(dir, 'a.css'), Buffer.from([0xEF, 0xBB, 0xBF, 0x70, 0x7B, 0x7D])); // BOM + "p{}"
    assert.equal(await readSource(join(dir, 'a.css')), 'p{}');
    // Callers that tolerate a missing sheet catch this themselves; a silent '' here would hide a missing test.
    await assert.rejects(readSource(join(dir, 'none.css')), /ENOENT/);
    // An imported sheet with a mark: without the strip its first selector would read "\uFEFFp" and match nothing.
    const { css } = await resolveImports('@import "a.css";', dir, dir);
    assert.ok(css.includes('p{}') && !css.includes('\uFEFF'));
  } finally { await fsp.rm(dir, { recursive: true, force: true }); }
});

for (const [rel, firstText] of [
  [COUNTER, 'The following two lines should look the same:'],
  [VERTICAL, 'Test passes if the two boxes look the same:'],
]) {
  test(`corpus: ${rel} starts with its first paragraph, not with a line holding the mark`, { skip: !ready(rel) }, async () => {
    // Guard the premise: the file on disk really carries the mark, else this pin would pass without testing anything.
    assert.equal(readFileSync(join(WPT_DIR, rel)).subarray(0, 3).toString('hex'), 'efbbbf');
    const { fixture } = await extractFixture(rel);
    const all = Object.values(fixture.components);
    assert.ok(!JSON.stringify(fixture).includes('\uFEFF'), 'no byte order mark anywhere in the fixture');
    // First component WITH text: a body root may legitimately precede it.
    assert.equal(all.find((c) => c._text)?._text, firstText);
  });
}
