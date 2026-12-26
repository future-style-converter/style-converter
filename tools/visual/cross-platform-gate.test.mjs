#!/usr/bin/env node
// Unit tests for tools/visual/cross-platform-gate.mjs — the Wave 1 gate that
// finally makes the three-way comparison mean something.
//
// The properties worth pinning are the ones that decide whether this gate is
// trustworthy or theatre:
//   · an unexpected divergence FAILS (that is the whole point)
//   · a listed divergence is excused, and only the listed one
//   · a listed pair that now passes is reported as stale, not silently kept
//   · an expectation for a component that no longer exists is reported
//   · a single-platform run skips entirely (this is what protects CI)
//   · the pass/fail expression matches the baseline gate exactly
//
// Run via `node --test tools/visual/cross-platform-gate.test.mjs`.

import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  evaluateCrossPlatformGate,
  pairRegressed,
  formatRecord,
  PAIR_KEYS,
  EXIT_UNEXPECTED_DIVERGENCE,
  DEFAULT_DELTA_E_THRESHOLD,
  validateLedger,
  ledgerEntryLines,
} from './cross-platform-gate.mjs';

const __dirname = dirname(fileURLToPath(import.meta.url));
const OPTS = { ssimThreshold: 0.95, pixelThreshold: 2, inputLabel: 'fixtures/visual-test.json' };

/** Build a row whose named pairs carry the given metrics. */
function row(name, pairs, platforms = { iOS: {}, Android: {}, web: {} }) {
  const full = {};
  for (const k of PAIR_KEYS) full[k] = pairs[k] ?? null;
  return { name, platforms, pairs: full };
}

/** A passing pair. */
const ok = (ssim = 0.999) => ({ ssim, pixelMismatchedPct: 0.1, labDeltaE: { p95: 0 }, divergence: 'identical' });
/** A failing pair. */
const bad = (ssim = 0.90) => ({ ssim, pixelMismatchedPct: 1.2, labDeltaE: { p95: 0 }, divergence: 'structural-divergence' });

// ── The core expression ─────────────────────────────────────────────────────

test('pairRegressed mirrors the baseline gate expression', () => {
  // If these two gates ever disagree about what "failing" means, one of them
  // is lying about the same pixels. Same metrics, same comparisons.
  assert.equal(pairRegressed({ ssim: 0.96, pixelMismatchedPct: 1 }, OPTS), false);
  assert.equal(pairRegressed({ ssim: 0.94, pixelMismatchedPct: 1 }, OPTS), true, 'ssim below threshold');
  assert.equal(pairRegressed({ ssim: 0.99, pixelMismatchedPct: 2.1 }, OPTS), true, 'pixel above threshold');
  assert.equal(pairRegressed({ ssim: null, pixelMismatchedPct: 0 }, OPTS), false, 'null ssim never fails alone');
  assert.equal(pairRegressed(null, OPTS), false, 'absent pair is not a failure');
});

test('a large colour error fails even when SSIM and pixel%% are clean', () => {
  // The hole this metric closes. Measured on the live corpus:
  // 009_Backdrop_Saturate_OverStripes scored ΔE95 24.92 at SSIM 0.9778 and
  // Δpx 0.00% — a blatant recolour that both other metrics waved through,
  // because pixelmatch at the settings of the day could not fire on a
  // lightness shift below 66/255 and SSIM is structural.
  assert.equal(
    pairRegressed({ ssim: 0.9778, pixelMismatchedPct: 0, labDeltaE: { p95: 24.92 } }, OPTS),
    true,
  );
});

test('the ΔE threshold is exclusive at the boundary', () => {
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0, labDeltaE: { p95: 5.0 } }, OPTS), false);
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0, labDeltaE: { p95: 5.01 } }, OPTS), true);
});

test('an absent ΔE never fails alone', () => {
  // Same rule as ssim: a metric that did not compute must not manufacture a
  // failure. Treating a missing ΔE as 0 would be the mirror mistake — it
  // would manufacture a PASS.
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0 }, OPTS), false);
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0, labDeltaE: {} }, OPTS), false);
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0, labDeltaE: { p95: null } }, OPTS), false);
});

test('the ΔE threshold is overridable', () => {
  const loose = { ...OPTS, deltaEThreshold: 30 };
  assert.equal(pairRegressed({ ssim: 1, pixelMismatchedPct: 0, labDeltaE: { p95: 24.92 } }, loose), false);
});

test('evaluateCrossPlatformGate FORWARDS the ΔE threshold', () => {
  // Regression pin. pairRegressed took deltaEThreshold from the start, but
  // evaluateCrossPlatformGate neither destructured nor forwarded it, so the
  // cross-platform gate silently used the 5.0 default while
  // --delta-e-threshold appeared to work. The two gates drifted apart in
  // meaning — exactly what routing both through one pairRegressed was meant
  // to prevent. Testing pairRegressed alone could never catch that.
  const row = { name: 'A.png', platforms: { iOS: {}, Android: {}, web: {} },
                pairs: { 'iOS-Android': { ssim: 1, pixelMismatchedPct: 0, labDeltaE: { p95: 12 } },
                         'iOS-web': null, 'Android-web': null } };
  const strict = evaluateCrossPlatformGate([row], { expectations: [] }, { ...OPTS, deltaEThreshold: 5 });
  assert.equal(strict.unexpected.length, 1, 'ΔE95 12 must fail at a threshold of 5');

  const loose = evaluateCrossPlatformGate([row], { expectations: [] }, { ...OPTS, deltaEThreshold: 30 });
  assert.equal(loose.unexpected.length, 0, 'the SAME row must pass at 30 — proving the option is read');
});

test('the default ΔE threshold is the classifier\'s "clearly different" boundary', () => {
  // If these drift apart, the report would label a row "clearly different"
  // while the gate passed it — the exact mismatch this change removes.
  assert.equal(DEFAULT_DELTA_E_THRESHOLD, 5.0);
});

test('the SSIM threshold is exclusive at the boundary', () => {
  // 0.95 exactly must PASS — the ledger was seeded with that reading, so an
  // off-by-one here would silently invalidate every seeded entry.
  assert.equal(pairRegressed({ ssim: 0.95, pixelMismatchedPct: 0 }, OPTS), false);
  assert.equal(pairRegressed({ ssim: 0.9499, pixelMismatchedPct: 0 }, OPTS), true);
});

// ── Unexpected divergence: the reason this gate exists ──────────────────────

test('an unexpected divergence is reported as unexpected', () => {
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': bad() })], { expectations: [] }, OPTS);
  assert.equal(r.skipped, false);
  assert.equal(r.unexpected.length, 1);
  assert.equal(r.unexpected[0].component, 'A.png');
  assert.equal(r.unexpected[0].pair, 'iOS-Android');
  assert.equal(r.expected.length, 0);
});

test('a listed divergence is excused', () => {
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'known', owner: 'x' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': bad() })], ledger, OPTS);
  assert.equal(r.unexpected.length, 0);
  assert.equal(r.expected.length, 1);
});

test('an expectation excuses ONLY its own pair', () => {
  // The failure mode this guards: a blanket entry quietly covering the other
  // two pairs of the same component.
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'r', owner: 'x' }] };
  const r = evaluateCrossPlatformGate(
    [row('A.png', { 'iOS-Android': bad(), 'iOS-web': bad(), 'Android-web': ok() })], ledger, OPTS);
  assert.equal(r.expected.length, 1);
  assert.equal(r.unexpected.length, 1);
  assert.equal(r.unexpected[0].pair, 'iOS-web');
});

test('an expectation scoped to another fixture does not excuse this one', () => {
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', fixture: 'other-suite.json', reason: 'r' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': bad() })], ledger, OPTS);
  assert.equal(r.unexpected.length, 1, 'wrong-fixture entry must not apply');
});

// ── Two-sided: the ledger must not rot ──────────────────────────────────────

test('a listed pair that now PASSES is reported stale', () => {
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'r', owner: 'x' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': ok() })], ledger, OPTS);
  assert.equal(r.stale.length, 1, 'a fix must surface as a stale line to delete');
  assert.equal(r.unexpected.length, 0);
});

test('an expectation for a component that no longer exists is reported orphaned', () => {
  // Renaming a fixture component is how ledgers accumulate dead weight.
  const ledger = { expectations: [{ component: 'GONE.png', pair: 'iOS-web', reason: 'r', owner: 'x' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-web': ok() })], ledger, OPTS);
  assert.equal(r.stale.length, 1);
  assert.equal(r.stale[0].orphaned, true);
  assert.equal(r.stale[0].component, 'GONE.png');
});

test('a missing PAIR on an existing component is unexercised, not orphaned', () => {
  // The misdiagnosis this pins: one platform's capture of one component
  // fails, its pair never forms, and the old loop reported the ledger
  // entry as "no such component — delete the line" (fatal via exit 5).
  // Deleting a valid entry on that evidence would un-excuse a real
  // divergence. Seen live during a stale-Android flake.
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'r', owner: 'x' }] };
  // Row A exists (so the component is alive) but only the iOS-web pair
  // formed; iOS-Android is null.
  const r = evaluateCrossPlatformGate(
    [row('A.png', { 'iOS-web': ok() })], ledger, OPTS);
  assert.equal(r.stale.length, 0, 'must NOT be a deletion order');
  assert.equal(r.unexercised.length, 1);
  assert.equal(r.unexercised[0].component, 'A.png');
  assert.equal(r.unexercised[0].pair, 'iOS-Android');
});

test('an expired expectation still excuses, but is flagged', () => {
  // Expiry is a review prompt, not a booby trap that reddens the build on a
  // date rollover — an expired entry that still fails is still known.
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'r', expires: '2020-01-01' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': bad() })], ledger, OPTS);
  assert.equal(r.unexpected.length, 0, 'expiry must not manufacture a failure');
  assert.equal(r.expected.length, 1);
  assert.equal(r.expired.length, 1);
});

test('a far-future expiry is not flagged', () => {
  const ledger = { expectations: [{ component: 'A.png', pair: 'iOS-Android', reason: 'r', expires: '2999-01-01' }] };
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': bad() })], ledger, OPTS);
  assert.equal(r.expired.length, 0);
});

// ── The CI-protection property ──────────────────────────────────────────────

test('a single-platform run skips the gate entirely', () => {
  // CI runs one platform per job (SKIP_IOS=1 …). If this branch broke, every
  // visual CI job would start failing on pairs that cannot exist.
  const r = evaluateCrossPlatformGate(
    [{ name: 'A.png', platforms: { Android: {}, iOS: { present: false }, web: { present: false } }, pairs: {} }],
    { expectations: [] }, OPTS);
  assert.equal(r.skipped, true);
  assert.match(r.reason, /1 platform/);
  assert.equal(r.checked, 0);
});

test('two platforms is enough to gate', () => {
  const r = evaluateCrossPlatformGate(
    [row('A.png', { 'Android-web': bad() }, { iOS: { present: false }, Android: {}, web: {} })],
    { expectations: [] }, OPTS);
  assert.equal(r.skipped, false);
  assert.equal(r.unexpected.length, 1);
});

test('absent pairs are not counted as checked', () => {
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-Android': ok() })], { expectations: [] }, OPTS);
  assert.equal(r.checked, 1, 'only the one present pair');
});

// ── The committed ledger must be valid and must match the seeded run ────────

test('the committed ledger parses and every entry is well-formed', () => {
  const led = JSON.parse(readFileSync(resolve(__dirname, 'cross-platform-expectations.json'), 'utf8'));
  assert.ok(Array.isArray(led.expectations));
  // Hardcoded deliberately: the count is the thing that must not drift
  // unnoticed. Changing it should require editing this line, which is a
  // review prompt.
  // 23 visual-test + 4 composition-test. The count is asserted so a silent
  // add or drop shows up as a test change, not as a quiet loosening of the
  // gate. Moved at the wave-48 Compose transform-order fix
  // (TransformListComposer — the function list now composes in
  // css-transforms-1 §8 order), which DELETED both Transform_Combined
  // lines per the exit-5 contract (the recorded cause, per-kind scalar
  // accumulation, was gone), and again in the 2026-09-04 retrospective,
  // which DELETED both Sepia_Translucent lines (iOS-web, iOS-Android) —
  // and then RE-ADDED both at wave 50 with the gate's own live numbers.
  // That round trip is the lesson. Lane R13 re-measured every line against
  // the COMMITTED BASELINE PNGs (Sepia came back ssim 0.9979 / 0.9986, dpx
  // 0.858%) and concluded the divergence was gone — but
  // tools/visual/baseline/iOS__006_Sepia_Translucent.png is itself stale:
  // its box is rgb(89,92,95), the REVERTED .plusLighter additive render,
  // while the shipping src-over FilterApplier paints rgb(95,117,129). The
  // wave50-final device gate measured the live pair at ssim 0.9931 / 0.9930,
  // dpx 17.09%, ΔE95 11.50, and a post-gate Catalyst re-render of the same
  // component reproduced that byte-for-byte (4800 px / 17.094% against the
  // committed iOS baseline, max channel delta 34). A ledger may only be
  // re-measured from CAPTURES, never from baselines — a baseline is exactly
  // as trustworthy as its last refresh. The seed's block (0.95 / 0.0 / 20.0)
  // was still round numbers rather than a measurement (finding A12#1); the
  // re-added lines carry the gate's real ones.
  // Wave 59 DELETED the last 4 visual-test lines (Neumorphic_Light and Edge_InsetRoundShadow, two pairs each) and both
  // Sepia_Translucent lines, reported STALE by the device gate (exit 5): iOS casts each outer shadow from the box alone and draws sepia()
  // on translucent content now, Android round inset shadows. Measured on captures, and the baselines were refreshed.
  assert.equal(led.expectations.length, 4,
    '4 composition-test (backdrop filters) — wave 59 deleted 4 visual-test + 2 filter-sepia-amounts; wave 51 PR 3 (label chrome) deleted the ' +
    '2 Edge_GradientWithRadius lines (Android-web, iOS-web) the refresh measure run reported STALE ' +
    '(0.9995/0.9996: their reason was the web label painted past the box, and the label is capture-frame ' +
    'chrome now); wave 50 deleted the 17 lines the ' +
    'wave50-final device gate reported STALE (9 ios-borders-radius, 6 android-harness-placeholder-floor, ' +
    '2 android-effects-blur) per the exit-5 contract, and RE-ADDED the 2 Sepia_Translucent lines the ' +
    'retro had deleted off a stale iOS baseline, with the gate\'s measured numbers');
  for (const e of led.expectations) {
    // Every field a reviewer needs to judge the line without opening the report.
    assert.ok(e.component && e.component.endsWith('.png'), `bad component: ${e.component}`);
    assert.ok(PAIR_KEYS.includes(e.pair), `bad pair: ${e.pair}`);
    assert.ok(e.reason && e.reason.length > 40, `reason too thin for ${e.component}: ${e.reason}`);
    assert.ok(e.owner, `missing owner for ${e.component}`);
    assert.ok(Date.parse(e.expires), `unparseable expiry for ${e.component}`);
    assert.ok(e.observed && typeof e.observed.ssim === 'number', 'must record what was observed');
  }
});

test('the ledger separates real size bugs from rasterisation noise', () => {
  // Three Android components rendered SHORTER than their iOS/web peers
  // (091_Button_Outline 58 vs 62, 094_Input_Field 60 vs 62,
  // 105_Edge_DeepNesting 58 vs 62). Every one was invisible until the pad
  // sentinel landed, because the old #1A1A2E fill matched the capture
  // background. They were bugs to fix, not divergences to excuse — so they
  // had to be labelled as such and carry a shorter expiry than the AA lines.
  // WAVE 50 FIXED THE BUG (lane B11, StyleApplier.placeholderFloorInsets:
  // the harness floor no longer subtracts the border band) and the
  // wave50-final device gate reported all six lines STALE — deleted per the
  // exit-5 contract. The rule below therefore pins ZERO size-bug lines; if
  // one ever returns it must again be filed as a REAL BUG with a short
  // expiry, never as benign rasterisation noise.
  const led = JSON.parse(readFileSync(resolve(__dirname, 'cross-platform-expectations.json'), 'utf8'));
  const sizeBugs = led.expectations.filter((e) => e.observed?.sizes);
  assert.equal(sizeBugs.length, 0,
    'the Android placeholder-floor size bug is fixed (wave 50) — no size-bug line may be excused');
  for (const e of sizeBugs) {
    assert.match(e.reason, /REAL BUG/, `${e.component} must not be filed as benign`);
    // Android is the outlier in all three; iOS and web agree.
    assert.notEqual(e.observed.sizes.Android, e.observed.sizes.web);
    assert.equal(e.observed.sizes.iOS, e.observed.sizes.web, 'iOS and web agree — Android is the outlier');
    assert.ok(Date.parse(e.expires) < Date.parse('2026-10-31'), 'size bugs get a short expiry');
  }
});

test('the committed ledger has no duplicate (component, pair) keys', () => {
  // A duplicate means one line is dead and nobody would notice.
  const led = JSON.parse(readFileSync(resolve(__dirname, 'cross-platform-expectations.json'), 'utf8'));
  const keys = led.expectations.map((e) => `${e.component} ${e.pair}`);
  assert.equal(new Set(keys).size, keys.length);
});

test('every seeded entry actually breaches the threshold it claims', () => {
  // Guards against a seed script that listed passing rows — which would make
  // the ledger excuse things that were never failing.
  const led = JSON.parse(readFileSync(resolve(__dirname, 'cross-platform-expectations.json'), 'utf8'));
  for (const e of led.expectations) {
    // Reconstruct the FULL metric block, ΔE included. Passing only
    // ssim+pixelPct here would quietly forbid an entry that breaches on
    // colour alone — which is most of what ΔE was added to catch, so the
    // guard would have blocked exactly the rows it should be protecting.
    const pair = {
      ssim: e.observed.ssim,
      pixelMismatchedPct: e.observed.pixelPct,
      labDeltaE: { p95: e.observed.labDeltaEP95 },
    };
    assert.equal(
      pairRegressed(pair, OPTS),
      true,
      `${e.component} ${e.pair} was listed but its recorded metrics pass`,
    );
  }
});

// ── Reporting ───────────────────────────────────────────────────────────────

test('formatRecord names the metric that decided it', () => {
  const r = evaluateCrossPlatformGate([row('A.png', { 'iOS-web': bad(0.88) })], { expectations: [] }, OPTS);
  const s = formatRecord(r.unexpected[0]);
  assert.match(s, /A\.png/);
  assert.match(s, /iOS-web/);
  assert.match(s, /0\.8800/);
  assert.match(s, /ΔE95/, 'ΔE is the discriminator between colour bugs and AA');
});

test('EXIT_UNEXPECTED_DIVERGENCE is distinct from the other exit codes', () => {
  // 1 = baseline regression · 2 = IO/empty · 3 = colour space · 4 = this.
  assert.equal(EXIT_UNEXPECTED_DIVERGENCE, 4);
});

test('a skipped platform does not orphan its expectations', () => {
  // SKIP_ANDROID=1 means no iOS-Android and no Android-web pair exists at
  // all. Reporting every Android expectation as "orphaned — delete the line"
  // is noise dressed as a finding, and it trains people to ignore the
  // warning that matters. Only iOS-web is evaluable here.
  const ledger = { expectations: [
    { component: 'A.png', pair: 'iOS-Android', reason: 'r', owner: 'x' },
    { component: 'A.png', pair: 'Android-web', reason: 'r', owner: 'x' },
    { component: 'GONE.png', pair: 'iOS-web', reason: 'r', owner: 'x' },
  ] };
  const rows = [row('A.png', { 'iOS-web': ok() }, { iOS: {}, Android: { present: false }, web: {} })];
  const r = evaluateCrossPlatformGate(rows, ledger, OPTS);
  assert.equal(r.skipped, false, 'iOS + web is still two platforms');
  // The genuinely orphaned iOS-web entry IS reported; the two Android ones are not.
  const orphans = r.stale.filter((s) => s.orphaned).map((s) => `${s.component} ${s.pair}`);
  assert.deepEqual(orphans, ['GONE.png iOS-web']);
});

// ── validateLedger / ledgerEntryLines (retrospective A9#5 / A12#8) ──────────
//
// The ledger contract says every line names a reason, an OWNER and an EXPIRY.
// For 49 waves nothing checked it: 29/29 lines carried owner "unassigned".
// These pin the schema gate that now runs before any pair is judged.

const GOOD = {
  component: 'Case.png', pair: 'iOS-Android', reason: 'corner AA', owner: 'lane-R13', expires: '2026-11-30',
};
const LEDGER = (entries, extra = {}) => ({ seededFrom: { run: '2026-08-26T14:52:07.252Z' }, expectations: entries, ...extra });

test('validateLedger: a complete entry has no problems', () => {
  assert.deepEqual(validateLedger(LEDGER([GOOD])), []);
});

test('validateLedger: the placeholder owner "unassigned" (any case) and an empty/missing owner are rejected', () => {
  for (const owner of ['unassigned', 'UNASSIGNED', 'tbd', '', '   ', undefined]) {
    const problems = validateLedger(LEDGER([{ ...GOOD, owner }]));
    assert.equal(problems.length, 1, `owner=${JSON.stringify(owner)} should yield exactly one problem`);
    assert.match(problems[0].message, /`owner`/);
  }
  assert.match(validateLedger(LEDGER([{ ...GOOD, owner: 'unassigned' }]))[0].message, /placeholder "unassigned"/);
});

test('validateLedger: expires must be present, parseable, and not before the observation floor', () => {
  const { expires, ...noExpiry } = GOOD;
  assert.match(validateLedger(LEDGER([noExpiry]))[0].message, /`expires` is required/);
  assert.match(validateLedger(LEDGER([{ ...GOOD, expires: 'someday' }]))[0].message, /not a parseable date: "someday"/);
  // Before the ledger seed run → dead on arrival.
  assert.match(validateLedger(LEDGER([{ ...GOOD, expires: '2026-08-01' }]))[0].message, /precedes the ledger seed run/);
  // A per-entry observation date is the floor when present, and wins over the seed.
  assert.match(
    validateLedger(LEDGER([{ ...GOOD, observedAt: '2026-09-01', expires: '2026-08-30' }]))[0].message,
    /precedes its observation date/,
  );
  assert.deepEqual(validateLedger(LEDGER([{ ...GOOD, observed: { at: '2026-08-20', ssim: 0.9 }, expires: '2026-08-25' }])), []);
  // No seed and no per-entry date → nothing to compare against; parseable is enough.
  assert.deepEqual(validateLedger({ expectations: [{ ...GOOD, expires: '2000-01-01' }] }), []);
});

test('validateLedger: component, pair and reason are validated too; a non-array ledger is one problem', () => {
  assert.match(validateLedger(LEDGER([{ ...GOOD, component: '' }]))[0].message, /`component`/);
  assert.match(validateLedger(LEDGER([{ ...GOOD, pair: 'ios-android' }]))[0].message, /`pair` must be one of iOS-Android \| iOS-web \| Android-web/);
  assert.match(validateLedger(LEDGER([{ ...GOOD, reason: ' ' }]))[0].message, /`reason`/);
  assert.match(validateLedger(LEDGER(['not an object']))[0].message, /entry must be an object/);
  assert.deepEqual(validateLedger({ expectations: 'nope' }), [{ index: -1, line: 1, message: '`expectations` must be an array' }]);
  assert.equal(validateLedger({}).length, 1);
});

test('validateLedger: problems carry the entry index and, given the raw text, the 1-based line', () => {
  const raw = JSON.stringify(LEDGER([GOOD, { ...GOOD, owner: 'unassigned' }, GOOD]), null, 2);
  const problems = validateLedger(JSON.parse(raw), raw);
  assert.equal(problems.length, 1);
  assert.equal(problems[0].index, 1);
  // The reported line is the second entry's `"component":` line in the text.
  const lines = raw.split('\n');
  assert.match(lines[problems[0].line - 1], /"component": "Case\.png"/);
  const componentLines = lines.map((l, i) => (/"component":/.test(l) ? i + 1 : 0)).filter(Boolean);
  assert.equal(problems[0].line, componentLines[1]);
});

test('ledgerEntryLines: one line per entry in order; null when the occurrence count disagrees', () => {
  const raw = '{\n  "expectations": [\n    { "component": "A" },\n    {\n      "component": "B" }\n  ]\n}';
  assert.deepEqual(ledgerEntryLines(raw, 2), [3, 5]);
  assert.equal(ledgerEntryLines(raw, 3), null, 'a guess would point at the wrong line');
});
