#!/usr/bin/env node
//
// Unit tests for tools/titan/mono-pin.mjs (wave-46 lane Y7; default-ON flip
// wave-47 lane Z4).
//
// The property that matters most is BYTE-DISCIPLINE — in BOTH directions
// since the wave-47 flip: TITAN_MONO_PIN=0 (any non-'1' value) must collapse
// every export to identity / empty so the un-pinned feed is reproducible on
// demand, and the DEFAULT (unset) must be the pin — pointed at the COMMITTED
// faces — because the flip's A/B (+12 passes / 0 regressions, two sections ×
// two natives) is only honoured if the default actually delivers the faces.
// The pin shape is pinned second: which documents take it, the exact
// `fontFaces` entries appended, the face order the iOS single-name registry
// depends on, and the two places the pin must yield to the document's own
// declaration.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import path from 'node:path';

import {
  monoPinEnabled,
  monoPinFontsDir,
  MONO_PIN_DEFAULT_FONTS_DIR,
  MONO_PIN_FAMILY,
  MONO_PIN_GENERICS,
  MONO_PIN_SANDBOX_DIR,
  MONO_PIN_FACES,
  monoPinFontFiles,
  documentNamesMonospace,
  monoPinFontFaces,
  monoPinDocument,
  monoPinMissingWarnings,
} from './mono-pin.mjs';

// Explicit opt-out — the ONLY way to an un-pinned feed since the wave-47
// default-ON flip ({} used to be this constant; it is now the ON default).
const OFF = { TITAN_MONO_PIN: '0' };
const ON  = { TITAN_MONO_PIN: '1', TITAN_MONO_PIN_FONTS: '/staged' };

/** A minimal flat-v2 document whose one component declares `families`. */
const docWith = (families, extra = {}) => ({
  irVersion: 2, minReaderVersion: 2,
  components: [{ id: 'c-1', name: 'c', properties: [{ type: 'FontFamily', data: families }], text: 'x' }],
  ...extra,
});
// The live wire shape of hyphens-manual-inline-010's bordered box.
const MONO_DOC = docWith(['monospace']);

// ── flag OFF: every export is an identity ───────────────────────────────────

test('wave-47 default: unset ⇒ ON, pointed at the COMMITTED faces', () => {
  // The flip's whole promise: no env at all delivers the pin.
  assert.equal(monoPinEnabled({}), true);
  assert.equal(monoPinEnabled({ TITAN_MONO_PIN: '1' }), true);       // historical explicit-on
  // The default dir is the in-repo staged corner, resolved module-relative…
  assert.equal(monoPinFontsDir({}), MONO_PIN_DEFAULT_FONTS_DIR);
  assert.match(MONO_PIN_DEFAULT_FONTS_DIR, /tools\/titan\/fonts\/mono-pin$/);
  // …and the committed bytes are actually there (REAL fs on purpose: a
  // deleted/renamed face would silently un-pin every default run).
  const r = monoPinFontFiles({}, { existsSync });
  assert.equal(r.missing.length, 0);
  assert.deepEqual(r.present.map((f) => f.file),
    ['DejaVuSansMono-Bold.ttf', 'DejaVuSansMono.ttf']);
  // An explicit TITAN_MONO_PIN_FONTS override still wins (experiments).
  assert.equal(monoPinFontsDir({ TITAN_MONO_PIN_FONTS: '/staged' }), '/staged');
});

test('flag off: any spelling other than unset/"1" disables', () => {
  assert.equal(monoPinEnabled(OFF), false);
  assert.equal(monoPinEnabled({ TITAN_MONO_PIN: '0' }), false);
  // One loud opt-out convention — junk must not half-enable a metric pin.
  assert.equal(monoPinEnabled({ TITAN_MONO_PIN: 'true' }), false);
});

test('flag off: monoPinDocument returns the SAME object (identity, not a copy)', () => {
  assert.equal(monoPinDocument(MONO_DOC, OFF), MONO_DOC);
  assert.equal(monoPinDocument(MONO_DOC, { TITAN_MONO_PIN: '0' }), MONO_DOC);
});

test('flag off: no faces on the wire, no files to push, no warnings', () => {
  assert.deepEqual(monoPinFontFaces(OFF), []);
  const io = { existsSync: () => { throw new Error('must not probe disk with the flag off'); } };
  assert.deepEqual(monoPinFontFiles(OFF, io), { present: [], missing: [] });
  assert.deepEqual(monoPinMissingWarnings(OFF, io), []);
});

// ── the pin shape ───────────────────────────────────────────────────────────

test('the pin registers under the generic\'s OWN name and covers both quirk keywords', () => {
  assert.equal(MONO_PIN_FAMILY, 'monospace');
  assert.deepEqual([...MONO_PIN_GENERICS], ['monospace', 'ui-monospace']);
  assert.equal(MONO_PIN_SANDBOX_DIR, '_mono-pin');
});

test('face order: Bold first, Regular LAST (iOS keeps one name per family, last wins)', () => {
  assert.equal(MONO_PIN_FACES.length, 2);
  assert.equal(MONO_PIN_FACES[0].weight, '700');
  assert.equal(MONO_PIN_FACES[MONO_PIN_FACES.length - 1].weight, '400');
  assert.equal(MONO_PIN_FACES[MONO_PIN_FACES.length - 1].file, 'DejaVuSansMono.ttf');
  assert.ok(Object.isFrozen(MONO_PIN_FACES));
});

test('flag on: fontFaces entries are sandbox-relative under _mono-pin/', () => {
  assert.deepEqual(monoPinFontFaces(ON), [
    { family: 'monospace', src: '_mono-pin/DejaVuSansMono-Bold.ttf', weight: '700', style: 'normal' },
    { family: 'monospace', src: '_mono-pin/DejaVuSansMono.ttf',      weight: '400', style: 'normal' },
  ]);
});

// ── which documents take the pin ────────────────────────────────────────────

test('documentNamesMonospace: bare generic, ui-monospace, trailing generic, quoted/cased', () => {
  assert.equal(documentNamesMonospace(docWith(['monospace'])), true);
  assert.equal(documentNamesMonospace(docWith(['ui-monospace'])), true);
  // hyphens-auto-control's live payload: the generic is LAST — still named.
  assert.equal(documentNamesMonospace(docWith(['Courier New', 'Courier', 'monospace'])), true);
  assert.equal(documentNamesMonospace(docWith([' "Monospace" '])), true);
  // The documented object shape and the legacy single string.
  assert.equal(documentNamesMonospace(docWith({ families: ['monospace'] })), true);
  assert.equal(documentNamesMonospace(docWith('monospace')), true);
});

test('documentNamesMonospace: sans-serif / Inter / face-free / malformed documents do NOT', () => {
  assert.equal(documentNamesMonospace(docWith(['Inter', 'sans-serif'])), false);
  // "Courier Mono" is a CONCRETE name; the pin is for the generic only.
  assert.equal(documentNamesMonospace(docWith(['Courier Mono'])), false);
  assert.equal(documentNamesMonospace({ components: [{ properties: [] }] }), false);
  assert.equal(documentNamesMonospace({ components: [{ properties: [{ type: 'FontFamily', data: 7 }] }] }), false);
  assert.equal(documentNamesMonospace(null), false);
  assert.equal(documentNamesMonospace({}), false);
});

test('documentNamesMonospace: a `<code>` brings the generic without naming it', () => {
  // Converter output of `<p style="font-weight:bold">Bold host <code style="background:#eee">code</code> x.</p>`.
  const code = { id: 'b__0__0-002', name: 'b__0__0', properties: [], slot: { parent: 'b__0-001' }, text: 'code', meta: { sourceTag: 'code' } };
  const doc = (tag) => ({ irVersion: 2, minReaderVersion: 2, components: [{ ...code, meta: { sourceTag: tag } }] });
  for (const tag of ['code', 'kbd', 'samp', 'tt']) assert.equal(documentNamesMonospace(doc(tag)), true, tag);
  for (const tag of ['p', 'mark', undefined]) assert.equal(documentNamesMonospace(doc(tag)), false, String(tag));
});

test('flag on: a monospace document gets the pin faces APPENDED, everything else shared', () => {
  const out = monoPinDocument(MONO_DOC, ON);
  assert.notEqual(out, MONO_DOC);
  assert.equal(out.components, MONO_DOC.components);           // shared, not copied
  assert.equal(out.irVersion, 2);
  assert.deepEqual(out.fontFaces, monoPinFontFaces(ON));
  assert.equal('fontFaces' in MONO_DOC, false);               // input untouched
});

test('flag on: a document with its own faces keeps them FIRST (document order), pin after', () => {
  const own = { family: 'test', src: 'css/res/Lin.woff', weight: '400' };
  const out = monoPinDocument(docWith(['monospace'], { fontFaces: [own] }), ON);
  assert.equal(out.fontFaces.length, 3);
  assert.equal(out.fontFaces[0], own);
  assert.equal(out.fontFaces[1].src, '_mono-pin/DejaVuSansMono-Bold.ttf');
});

test('flag on: a document that names no monospace family is returned UNCHANGED', () => {
  const sans = docWith(['Inter', 'sans-serif']);
  assert.equal(monoPinDocument(sans, ON), sans);
});

test('flag on: a document declaring its OWN face named monospace is left alone', () => {
  // css-fonts-4 §4.1 — the document's declaration wins; the pilot must not
  // pin over it (it would be measuring itself).
  const own = docWith(['monospace'], { fontFaces: [{ family: '"Monospace"', src: 'css/res/Mono.ttf' }] });
  assert.equal(monoPinDocument(own, ON), own);
});

test('flag on: non-object inputs pass through', () => {
  assert.equal(monoPinDocument(null, ON), null);
  assert.equal(monoPinDocument(undefined, ON), undefined);
});

// ── staged files ────────────────────────────────────────────────────────────

test('flag on: present/missing split follows existsSync, missing warns LOUDLY per face', () => {
  const io = { existsSync: (p) => p.endsWith('/DejaVuSansMono.ttf') };
  const r = monoPinFontFiles(ON, io);
  assert.deepEqual(r.present.map((f) => f.abs), ['/staged/DejaVuSansMono.ttf']);
  assert.deepEqual(r.missing.map((f) => f.file), ['DejaVuSansMono-Bold.ttf']);
  const w = monoPinMissingWarnings(ON, io, 'feed-x');
  assert.equal(w.length, 1);
  assert.match(w[0], /\[feed-x\] WARN: staged pin font MISSING \(\/staged\/DejaVuSansMono-Bold\.ttf\)/);
  assert.match(w[0], /weight 700/);
});

test('a mis-set FONTS override cannot pass quietly: every face warns, naming the override dir', () => {
  // Since the wave-47 flip an UNSET dir falls to the committed default (the
  // first test pins that), so the loud-miss property now guards the OVERRIDE:
  // a wrong TITAN_MONO_PIN_FONTS must produce one warning per face, naming
  // the directory that was actually probed — never a quiet platform-cascade
  // run under a pinned label.
  const badOverride = { TITAN_MONO_PIN_FONTS: '/nowhere' };
  const r = monoPinFontFiles(badOverride, { existsSync: () => false });
  assert.equal(r.present.length, 0);
  assert.equal(r.missing.length, MONO_PIN_FACES.length);
  const w = monoPinMissingWarnings(badOverride, { existsSync: () => false });
  assert.equal(w.length, MONO_PIN_FACES.length);
  assert.match(w[0], /\/nowhere\/DejaVuSansMono-Bold\.ttf/);
});

// ── wave 58 — the hyphen ink is Menlo's ─────────────────────────────────────

/** `[xMin, yMin, xMax, yMax]` of the glyph a BMP code point maps to (TrueType
 *  `cmap` format 4 → `loca` → the `glyf` header), font units. */
function glyphBox(buf, cp) {
  const tables = {};
  for (let i = 0; i < buf.readUInt16BE(4); i++) {
    const at = 12 + i * 16;
    tables[buf.toString('latin1', at, at + 4)] = buf.readUInt32BE(at + 8);
  }
  let sub = null;
  for (let i = 0; i < buf.readUInt16BE(tables.cmap + 2); i++) {
    const at = tables.cmap + buf.readUInt32BE(tables.cmap + 8 + i * 8);
    if (buf.readUInt16BE(at) === 4) sub = at;
  }
  const segX2 = buf.readUInt16BE(sub + 6);
  let gid = null;
  for (let s = 0; s < segX2 && gid === null; s += 2) {
    const end = sub + 14 + s, start = end + segX2 + 2, delta = start + segX2, range = delta + segX2;
    if (cp > buf.readUInt16BE(end) || cp < buf.readUInt16BE(start)) continue;
    const offset = buf.readUInt16BE(range);
    const raw = offset ? buf.readUInt16BE(range + offset + 2 * (cp - buf.readUInt16BE(start))) : cp;
    gid = (raw + buf.readInt16BE(delta)) & 0xffff;
  }
  const long = buf.readInt16BE(tables.head + 50) === 1;
  const off = long ? buf.readUInt32BE(tables.loca + gid * 4) : buf.readUInt16BE(tables.loca + gid * 2) * 2;
  return [2, 4, 6, 8].map((k) => buf.readInt16BE(tables.glyf + off + k));
}

test('the committed faces draw U+002D and U+2010 with Menlo\'s ink boxes', () => {
  // The frozen refs are Menlo's: its hyphen-minus is 0.52 em wide, DejaVu's
  // own was 0.25 em (css-text/hyphens/hyphenate-character-004).
  const want = {
    'DejaVuSansMono.ttf': [[102, 555, 1162, 724], [300, 552, 933, 723]],
    'DejaVuSansMono-Bold.ttf': [[102, 455, 1162, 724], [301, 444, 932, 735]],
  };
  for (const [file, boxes] of Object.entries(want)) {
    const buf = readFileSync(path.join(MONO_PIN_DEFAULT_FONTS_DIR, file));
    assert.deepEqual([glyphBox(buf, 0x2d), glyphBox(buf, 0x2010)], boxes, file);
  }
});
