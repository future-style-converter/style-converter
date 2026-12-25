// css-path-lerp.mjs — interpolation of a css-shapes-2 `path()` value pair for
// the extractor's static animation sampler (extract-fixture.mjs lerpCssValue).
//
// Why it exists: WPT css-masking/clip-path/animations/
// clip-path-path-interpolation-with-zoom pauses a `clip-path: path(…)` pair at
// 50 %. The sampler had no path() family, refused the sample, and the element
// reached every runtime unclipped (a full 300 px square, 0.7702).
//
// Rule implemented (css-shapes-2 "Interpolation of Basic Shapes", which defers
// to SVG 2 §9.5.2 "path data interpolation"): two path() values interpolate
// only when both use the same <fill-rule> and hold the same commands in the
// same order; every parameter then moves linearly. Anything else returns null,
// which is the sampler's "refuse, do not guess" answer.

/** One whole `path( [<fill-rule> ,]? <string> )` call; groups: rule, quote, data. */
const PATH_FN = /^path\(\s*(?:(nonzero|evenodd)\s*,\s*)?(["'])([^"']*)\2\s*\)$/i;

/** One SVG number. SVG lets numbers touch ("10-5", ".5.5"), so match greedily. */
const NUMBER = /[+-]?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?/gi;

/**
 * Parameters per command (SVG 2 §9.3). The elliptical arc is left out on
 * purpose: its two flags may be written without a separator ("0 01 5 5"),
 * which NUMBER would misread, so a path with an arc is refused.
 */
const ARITY = { m: 2, l: 2, h: 1, v: 1, c: 6, s: 4, q: 4, t: 2, z: 0 };

/**
 * Split path data into `[{ cmd, nums }]`, or null when it is not a path this
 * module can interpolate safely (unknown command, stray text, wrong count).
 */
export function parsePathCommands(d) {
  const src = d.trim();
  // SVG path data must open with a moveto; this also rejects leading garbage.
  if (!/^m/i.test(src)) return null;
  const out = [];
  // Each segment is one letter plus everything up to the next letter; `e` is
  // not a command but an exponent, so it stays inside the parameter text.
  for (const [, cmd, rest] of src.matchAll(/([a-df-z])([^a-df-z]*)/gi)) {
    const arity = ARITY[cmd.toLowerCase()];
    if (arity === undefined) return null;             // arc or not a command
    const nums = (rest.match(NUMBER) ?? []).map(Number);
    // Whatever is left once the numbers are removed must be separators only.
    if (/[^\s,]/.test(rest.replace(NUMBER, ''))) return null;
    // A command may repeat its parameter group ("L1,1 2,2"), never split it.
    if (arity === 0 ? nums.length !== 0 : nums.length === 0 || nums.length % arity !== 0) return null;
    out.push({ cmd, nums });
  }
  return out;
}

/**
 * Interpolate two `path()` values at progress `t`; null when either side is
 * not a path() or the pair does not match command for command.
 */
export function lerpPathFunction(a, b, t) {
  const m1 = PATH_FN.exec(a);
  const m2 = PATH_FN.exec(b);
  if (!m1 || !m2) return null;                        // some other value family
  // An omitted rule means nonzero (css-shapes-2), so compare the used rules.
  const rule1 = (m1[1] ?? 'nonzero').toLowerCase();
  if (rule1 !== (m2[1] ?? 'nonzero').toLowerCase()) return null;
  const p1 = parsePathCommands(m1[3]);
  const p2 = parsePathCommands(m2[3]);
  if (!p1 || !p2 || p1.length !== p2.length) return null;
  const segments = [];
  for (let i = 0; i < p1.length; i++) {
    // Letter case matters: `h` and `H` measure from different origins, and
    // this module does not convert between them.
    if (p1[i].cmd !== p2[i].cmd || p1[i].nums.length !== p2[i].nums.length) return null;
    // Same 4-decimal rounding as the sampler's scalar family.
    const nums = p1[i].nums.map((n, k) => Math.round((n + (p2[i].nums[k] - n) * t) * 10000) / 10000);
    segments.push(p1[i].cmd + nums.join(' '));
  }
  // Keep the rule spelled out only when an author spelled it.
  const rule = m1[1] || m2[1] ? `${rule1}, ` : '';
  return `path(${rule}${m1[2]}${segments.join(' ')}${m1[2]})`;
}
