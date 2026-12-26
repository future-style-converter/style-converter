#!/usr/bin/env node
//
// tools/titan/counter-style-bake.mjs — wave-27 lane CBAKE, THE FIFTH BAKE.
//
// THE WALL: css/css-counter-styles scores 0.51-0.94 on every pair. The
// cause is not three renderer bugs, it is one missing computation. A list
// marker is a PURE FUNCTION of (resolved list-style-type, the <ol start>
// ordinal origin, the item's position) — but only two of those three ride
// the IR. `list-style-type: arabic-indic` reaches the natives as a keyword
// neither native table knows (both fall back to their <ol> UA default and
// paint "1."), and `<ol start='1860'>` reaches nobody at all, so every
// native item is numbered from 1 while the web harness — which renders a
// real <ol> and lets Blink synthesise ::marker — numbers them correctly.
//
// THE PRECEDENT: when a resolvable computation cannot ride the IR, the
// extractor RESOLVES IT AT EXTRACT TIME and marks the result loudly — the
// sibling-index bake (wave 21), the keyframe t-sampler (wave 13), the
// dir=auto first-strong bake (wave 15), the bidi visual-order bake (wave
// 23). This module is that move for counter styles, and unlike the bidi
// bake it needs NO BROWSER: css-counter-styles-3 §6 is a closed table and
// §2/§4/§7.1 are closed algorithms, so the marker string is computable
// from the fixture alone. counter-style-table.mjs holds the table; the
// numeric / alphabetic / additive algorithms and the fixture pass are here.
//
// THE WIRE — deliberately, aggressively boring: ONE droppable meta hint,
// `_markerText` on the `<li>` component (converter → IR v2
// `meta.markerText`, the additive omit-when-absent meta key spec-05
// sanctions, exactly the lane the wave-20 `_attrs` and wave-22
// `_decorations` hints already ride). Each native prefers it over its own
// keyword table in ONE line; nothing else about marker rendering changes.
// The WEB harness renders a real <ol> and lets Blink synthesise ::marker
// from the keyword plus the forwarded `start` attribute (extract-fixture.mjs
// LIST_ATTR_TAGS) — the better oracle for every predefined style EXCEPT two
// measured shapes, where it reads the baked string too (wave 52, lane L6 T3;
// rule + measurements in runtimes/web/src/engine/lists/ListStyleTypeApplier
// .ts): the finite-range additive styles (armenian 10000 painted as a
// legacy tofu string by the capture browser where §6.2 `fallback: decimal`
// and the ref say "10000.") and AUTHOR `@counter-style` names (the at-rule
// never rides the wire, so Chrome sees an undefined name → decimal).
//
// SCOPE BOUNDARY, enforced and never silent:
//   • ORDINAL MARKERS ONLY. §6.1 bullets (disc/circle/square/disclosure)
//     are ordinal-INDEPENDENT and already painted by both natives; baking
//     them would move every bullet baseline in the corpus for no gain, so
//     they are skipped as OUT OF SCOPE (distinct from "unsupported").
//   • STATIC COUNTERS ONLY. Anything that makes a marker depend on
//     document state the fixture does not carry — a declaration that changes
//     the `list-item` counter (counter-style-scope.mjs), a <script> the CSSOM
//     recogniser cannot read — bails the WHOLE fixture with the
//     `counter-style-unsupported` reason. (A readable setter that takes
//     effect is applied to its rule first: counter-style-setters.mjs.)
//   • AUTHOR `@counter-style` RULES ARE RESOLVED (wave 52, lane L6 T7): the
//     descriptors ARE in the authored <style>, §3 is a closed grammar and
//     §7.1 a closed algorithm, so counter-style-author.mjs parses them into
//     the PREDEFINED shape and the same pass stamps them. Only the shadow-
//     DOM documents and unreadable scripts still bail (cssomScriptVerdict).
//   • NO LISTS ⇒ NO-OP. A fixture with no <ol>/<ul> + <li> pair is
//     untouched byte-for-byte, which is the overwhelming majority.

import { PREDEFINED, BULLET_STYLES } from './counter-style-table.mjs';
import {
  extractCounterStyleRules, buildAuthorTable, cssomScriptVerdict,
  cyclicRepresentation, fixedRepresentation, symbolicRepresentation,
} from './counter-style-author.mjs';
import { applyCssomSetters } from './counter-style-setters.mjs';
import { canonicalStyleName, isPredefinedStyleName } from './counter-style-names.mjs';
import { touchesListItemCounter, markerContentReplaced } from './counter-style-scope.mjs';
import { asCssString } from './counter-functions.mjs';
import { disclosureSymbol, flowsOf, isDisclosure } from './disclosure-symbols.mjs';

/** The single lossy reason this bake ever pushes. One string, so the
 *  aggregate roll-up can count declines without parsing prose. */
export const COUNTER_STYLE_LOSSY_REASON = 'counter-style-unsupported';

/** The second lossy reason this bake can push (beside
 *  COUNTER_STYLE_LOSSY_REASON): a document whose CSSCounterStyleRule setter
 *  TAKES EFFECT after load on a rule we cannot identify, so the static rule is
 *  not what the ref shows and the setter cannot be replayed either.
 *  Spelled as the corpus's extraction-wall tag so the manifest's
 *  `lossyReasons` names the wall; stamping the test's notApplicable tag
 *  itself lives in tools/titan/wpt-not-applicable.mjs (no lane owns it this
 *  wave — the lane note hands the 7 gate test paths over). */
export const SCRIPT_MUTATION_REASON = 'requires-script-mutation';

/** Which §2 systems carry a `negative` sign (§3.1.4 — cyclic and fixed do
 *  not: cyclic wraps, fixed falls back). */
const SIGNED_SYSTEMS = new Set(['numeric', 'alphabetic', 'symbolic', 'additive']);

/** Source-level signals that the painted marker is NOT the plain forward
 *  ordinal this pass computes. Every entry is a MEASURED Blink divergence
 *  (puppeteer, marker text read off the accessibility tree), not a
 *  theoretical one, and each one used to be stamped SILENTLY with a wrong
 *  string that both natives then preferred over their own table:
 *
 *   • `::marker` with `content` (counter-style-scope.mjs) — css-pseudo-4 §4.2: a `content` declaration on the marker
 *     pseudo REPLACES the counter text outright. Measured: css-pseudo/
 *     marker-content-003 paints "X X X" (bake stamped "1. 2. 3."), -006
 *     paints "ab ab ab", and -019 (`::marker { content: none }`) paints NO
 *     marker at all (bake stamped "2. 2.").
 *   • `<ol reversed>` — HTML §4.4.5 numbers items DOWNWARD from an origin
 *     derived from the owned-item count, and its interaction with
 *     `<li value>` is not a forward run. Measured: li-value-reversed-001
 *     paints "3. 6. 5." (bake stamped "1. 6. 7."), -002 paints
 *     "6. 5. 7. 6. 10. 9." (bake "1. 2. 7. 8. 10. 11."), -011 paints
 *     "3. 2. 1." (bake "3. 4. 5."), and both css-contain/contain-style-ol-
 *     ordinal-*-reversed were wrong on every stamped item.
 *
 *  Both are BAILS, not per-item declines: a `::marker` rule is document-wide
 *  and a reversed list re-anchors its whole run, so no subset of the fixture
 *  is safe to stamp. Modelling either properly is a separate lane. */
const REVERSED_LIST_RX = /<ol\b[^>]*\breversed\b/i;

/** A `display: … list-item` declaration means SOME box other than the plain
 *  `<li>` elements this pass walks may be a list item — and every list item
 *  in a scope increments the same `list-item` counter (css-lists-3 §4.1), so
 *  one uncounted box shifts every ordinal after it. MEASURED: css-lists/
 *  list-item-definition paints "2." … "8." while the bake stamped "1." …
 *  "4.", and inline-list / inline-block-list were wrong the same way. This
 *  regex bails EXACTLY those three corpus tests and nothing else (verified
 *  over all 122 list-bearing fixtures the bake stamps). */
const NON_LI_LIST_ITEM_RX = /display\s*:[^;{}]*\blist-item\b/i;

/** css-counter-styles-3 §3.1.4 `negative`: the initial value is a single
 *  U+002D HYPHEN-MINUS prefix and an empty suffix, and NO §6 predefined
 *  style overrides it — so one constant covers the whole table. */
const NEGATIVE_PREFIX = '-';

/** The two §3.2 `list-style-position` keywords, and the `<image>` producers
 *  a `list-style` shorthand may carry. Neither is the TYPE component, so the
 *  shorthand scan skips them without concluding anything about the type. */
const LIST_STYLE_POSITIONS = new Set(['inside', 'outside']);
const LIST_STYLE_IMAGE_RX =
  /^(?:url|src|image|image-set|-webkit-image-set|(?:repeating-)?(?:linear|radial|conic)-gradient|cross-fade|element|paint)\(/;

/** The sentinel `resolvedListStyleType` returns when the cascade names a
 *  type this bake does not model. Spelled with a leading SPACE, which no
 *  trimmed, whitespace-split CSS token can carry, so it can never collide
 *  with a real keyword in PREDEFINED or BULLET_STYLES — every downstream
 *  lookup therefore DECLINES instead of guessing. */
export const UNMODELLED_TYPE = ' unmodelled';

/** css-lists-3 §3.1 UA defaults (HTML §15.3.7): the marker family a list
 *  container hands its items when nothing else declares one. */
const UA_LIST_STYLE = { ol: 'decimal', ul: 'disc', menu: 'disc', dir: 'disc' };

// ── §2 counter-system algorithms ────────────────────────────────────────────

/** §2.3 numeric: positional notation in base `symbols.length`, with 0
 *  spelled as the first symbol. Takes a NON-NEGATIVE magnitude only — the
 *  `n > 0` loop returns the empty string for anything else, so the §7.1.1
 *  sign is applied by counterRepresentation, which passes |value| here. */
export function numericRepresentation(value, symbols) {
  if (value === 0) return symbols[0];
  let out = '', n = value;
  while (n > 0) { out = symbols[n % symbols.length] + out; n = Math.floor(n / symbols.length); }
  return out;
}

/** §2.4 alphabetic: BIJECTIVE base-N (a…z, aa, ab, …) — there is no zero
 *  digit, so each step subtracts one before taking the remainder. Like the
 *  numeric case above this takes a magnitude; every §6 alphabetic `range`
 *  starts at 1, so a negative value never reaches it (it falls back first). */
export function alphabeticRepresentation(value, symbols) {
  let out = '', n = value;
  while (n > 0) { n -= 1; out = symbols[n % symbols.length] + out; n = Math.floor(n / symbols.length); }
  return out;
}

/** §2.6 additive: greedily consume the DESCENDING weight table, repeating
 *  a symbol while its weight still fits. Returns null when the table
 *  cannot spell the value (weight 0 absent, or nothing consumed), which is
 *  the §2.6 "additive system cannot represent" case the caller turns into
 *  a fallback. */
export function additiveRepresentation(value, table) {
  if (value === 0) { const z = table.find(([w]) => w === 0); return z ? z[1] : null; }
  let out = '', n = value;
  for (const [weight, symbol] of table) {
    if (weight <= 0 || weight > n) continue;
    const reps = Math.floor(n / weight);
    out += symbol.repeat(reps);
    n -= weight * reps;
  }
  return n === 0 ? out : null;
}

/** The style `name` resolves to: an AUTHOR rule first (case-sensitive,
 *  §3 `<counter-style-name>` is a custom-ident), else the §6 table. */
const styleFor = (name, author) => author[name] ?? PREDEFINED[name];

/** §4: is `value` inside the style's range? Author entries carry `ranges`
 *  (a list of [lo, hi]); the §6 table carries one `range` pair or null. */
function inRange(style, value) {
  const ranges = style.ranges ?? (style.range ? [style.range] : null);
  return !ranges || ranges.some(([lo, hi]) => value >= lo && value <= hi);
}

/**
 * §7.1 "generate a counter representation" for `value` in counter style
 * `name`, including §4 range checking and the §7.1.4 fallback chain.
 *
 * @param author the document's resolved `@counter-style` table
 *   (counter-style-author.mjs buildAuthorTable); `{}` when none.
 * @returns the representation STRING, or null when `name` is neither an
 *   author rule nor in the §6 table this bake transcribes (the honest
 *   "unsupported" answer — the caller declines to stamp rather than
 *   substituting decimal, which would silently overwrite whatever the
 *   native's own table knows).
 */
export function counterRepresentation(name, value, depth = 0, author = {}) {
  const style = styleFor(name, author);
  // Unknown keyword, a bullet-extending author rule (out of scope), or a
  // fallback chain deep enough to be a table bug.
  if (!style || style.bullet || depth > 4) return null;
  // §4: outside `range` the style does not apply — recurse into `fallback`
  // (css3-counter-styles-008: armenian 10000 → decimal "10000").
  if (!inRange(style, value)) return counterRepresentation(style.fallback, value, depth + 1, author);
  // §7.1.1: a NEGATIVE counter value renders as the `negative` prefix plus
  // the representation of its ABSOLUTE value (plus the negative suffix,
  // §3.1.4 — `negative: '(' ')'` paints "(3)"). Only the SIGNED systems
  // take the sign; `cyclic` wraps and `fixed` falls back. Before this
  // branch the `n > 0` loops in §2.3/§2.4 returned the EMPTY STRING and the
  // marker collapsed to its bare suffix: `<ol start="-1">` stamped "."
  // where Blink paints "-1." (MEASURED, and live in the corpus via
  // css-lists/list-style-type-string-001b).
  const signed = value < 0 && SIGNED_SYSTEMS.has(style.system);
  const magnitude = signed ? -value : value;
  const neg = style.negative ?? { prefix: NEGATIVE_PREFIX, suffix: '' };
  let rep = style.system === 'numeric' ? numericRepresentation(magnitude, style.symbols)
    : style.system === 'alphabetic' ? alphabeticRepresentation(magnitude, style.symbols)
      : style.system === 'additive' ? additiveRepresentation(magnitude, style.add)
        : style.system === 'cyclic' ? cyclicRepresentation(value, style.symbols)
          : style.system === 'fixed' ? fixedRepresentation(value, style.symbols, style.first ?? 1)
            : style.system === 'symbolic' ? symbolicRepresentation(magnitude, style.symbols) : null;
  // An additive / fixed table that could not spell the value falls back too.
  if (rep === null) return counterRepresentation(style.fallback, value, depth + 1, author);
  // §3.1.6 `pad`: left-pad with the pad symbol up to the pad length
  // (decimal-leading-zero is `pad: 2 "0"`). §7.1 step 4 counts the
  // `negative` prefix AND suffix toward that length BEFORE they are added
  // (step 5) — Blink paints `decimal-leading-zero` -1 as "-1." (not
  // "-01."), 0 as "00." (MEASURED), and an author `pad: 3 '0'` on
  // `extends decimal` paints 1 as "001" (cssom-pad-setter-invalid's ref).
  const signLen = signed ? [...neg.prefix].length + [...neg.suffix].length : 0;
  if (style.pad) while ([...rep].length + signLen < style.pad.length) rep = style.pad.symbol + rep;
  return signed ? neg.prefix + rep + neg.suffix : rep;
}

/**
 * The full marker STRING for one list item: the §3.1.5 `prefix` +
 * representation + `suffix` of the ORIGINATING style (§7.1.4 — a fallback
 * supplies the representation, never the affixes). Suffixes in the table
 * are already trimmed of their trailing space; see counter-style-table.mjs.
 *
 * @returns null when the style is unsupported (caller declines to stamp).
 */
export function markerStringFor(name, value, author = {}) {
  const rep = counterRepresentation(name, value, 0, author);
  const style = styleFor(name, author);
  return rep === null ? null : (style?.prefix ?? '') + rep + (style?.suffix ?? '');
}

// ── fixture pass ────────────────────────────────────────────────────────────

/** The `list-style-type` in force on a fixture node: its own longhand wins,
 *  else the first counter-style keyword in its `list-style` shorthand
 *  (css-lists-3 §3.4 — the type component is the only one we consume),
 *  else the inherited value the caller carries down. */
export function resolvedListStyleType(props, inherited, author = {}) {
  const own = props?.['list-style-type'];
  // An author name is case-sensitive, a predefined one is not
  // (counter-style-names.mjs). `Custom-Style` used to be lowercased here and
  // then found the author's `custom-style`, which it is not.
  if (typeof own === 'string' && own.trim()) return canonicalStyleName(own.trim());
  const short = props?.['list-style'];
  if (typeof short === 'string' && short.trim()) {
    let sawTypeToken = false;
    for (const raw of short.trim().split(/\s+/)) {
      const token = raw.toLowerCase();
      // Position keywords and <image> producers are OTHER components of the
      // shorthand — skipping them says nothing about the type.
      if (LIST_STYLE_POSITIONS.has(token) || LIST_STYLE_IMAGE_RX.test(token)) continue;
      sawTypeToken = true;
      const name = canonicalStyleName(raw);                       // `list-style: my-disc inside`
      if (author[name] || PREDEFINED[name] || BULLET_STYLES.has(name)) return name;
    }
    // A shorthand RESETS list-style-type; it never inherits (css-cascade-5
    // §2.1). So the two remaining outcomes are both terminal:
    //   • a type token we do not model  ⇒ UNMODELLED_TYPE, i.e. DECLINE.
    //     Falling through to `inherited` here is what made
    //     `ol, ul { list-style: inside "# " }` resolve to the UA `decimal`
    //     and stamp "." / "0." / "1." / "2." over a marker Blink paints as
    //     "#" (css-lists/list-style-type-string-001b, MEASURED) — the exact
    //     silent decimal substitution the longhand path already refuses.
    //   • no type token at all (`list-style: inside`, `list-style: url(x)`)
    //     ⇒ the initial value `disc`, which Blink confirms (both paint a
    //     bullet) and which this bake treats as out of scope.
    return sawTypeToken ? UNMODELLED_TYPE : 'disc';
  }
  return inherited;
}

/** css-display-3 §2 / css-lists-3 §3.1: only a box whose computed `display`
 *  is `list-item` (including the two-value `block flow list-item` spellings)
 *  generates a ::marker. An `<li>` that declares any OTHER display paints no
 *  marker at all — the css-images `gradient-powerless-hue-*` tests put
 *  `display: flex` on their items and Blink shows ZERO markers there, while
 *  the bake was stamping "1." … "4." (MEASURED). An UNDECLARED display is a
 *  list item: that is the `li` UA default. */
function generatesMarker(props) {
  const display = props?.display;
  if (typeof display !== 'string' || !display.trim()) return true;
  return display.toLowerCase().split(/\s+/).includes('list-item');
}

/** The ordinal one `<li>` renders with, per HTML §4.4.8: `value` on the
 *  item wins outright and RESETS the running counter; otherwise the item
 *  continues the sequence, whose origin is `<ol start>` (default 1). */
export function ordinalFor(liAttrs, running) {
  const raw = liAttrs?.value;
  const parsed = raw === undefined || raw === null ? NaN : Number.parseInt(String(raw), 10);
  return Number.isFinite(parsed) ? parsed : running;
}

/** The §6.1 bullets as Chrome's counter() spells them (square is U+25A0 there;
 *  the spec text says U+25AA), read off css-lists/content-property/marker-text-matches-*. */
const BULLET_GLYPH = { disc: '\u2022', circle: '\u25e6', square: '\u25a0' };

/** The symbol of an author style that `extends` a bullet; undefined otherwise. */
function extendedBulletSymbol(bullet, flow) {
  return isDisclosure(bullet) ? disclosureSymbol(bullet, flow) : BULLET_GLYPH[bullet];
}

/** The marker as a CSS <string>, for the two author styles whose marker text
 *  alone would be painted wrong (wave 57, L9 U6); null for every other:
 *   • a `tight` suffix in front of content: every runtime adds the space the
 *     tables trim, and `suffix: ","` never had one ("-2,-2", descriptor-suffix).
 *     With nothing after the marker that space cannot be seen, and the marker
 *     text stays: it already paints cssom-prefix-suffix-setter's "(A)" exactly;
 *   • a redefined predefined name: the web runtime leaves those to the
 *     browser, which never sees the `@counter-style` rule and paints "01."
 *     for "001." (name-case-sensitivity).
 *  css-lists-3 §3.3: a <string> is the whole marker, spaces included. */
function markerAsString(type, marker, author, item) {
  const style = author[type];
  if (!style || !((style.tight && !isEmptyItem(item)) || isPredefinedStyleName(type))) return null;
  return asCssString(style.tight ? marker : `${marker} `);
}

/** Nothing on the wire that could stand after the item's marker: no text, no
 *  boxes, no generated content. */
function isEmptyItem(item) {
  return !item._text && !item._runs && !item._pseudo && Object.keys(item.children ?? {}).length === 0;
}

/** Walk a fixture component subtree, stamping `_markerText` on every `<li>`
 *  under a list container. `inherited` is the list-style-type in force from
 *  ancestors (list-style-* are Inherited: yes, css-lists-3 §3.1).
 *  Mutates in place; returns `{ stamped, declined }` counts. */
export function bakeNode(node, inherited, tally = { stamped: 0, declined: 0 }, author = {}, flows = new Map()) {
  const tag = typeof node?._tag === 'string' ? node._tag.toLowerCase() : null;
  // The container's own declaration (or the UA default for a list tag)
  // becomes the value its children inherit.
  const here = resolvedListStyleType(node?.properties, tag && UA_LIST_STYLE[tag] ? UA_LIST_STYLE[tag] : inherited, author);
  const children = node?.children ? Object.values(node.children) : [];
  // `<ol start>` seeds the running ordinal; every other container starts at 1.
  let running = Number.parseInt(String(node?._attrs?.start ?? ''), 10);
  if (!Number.isFinite(running)) running = 1;
  for (const child of children) {
    let asString = null;                                          // set below, applied after the walk
    const childTag = typeof child?._tag === 'string' ? child._tag.toLowerCase() : null;
    // A non-list-item `<li>` neither paints a marker nor increments the
    // list-item counter (css-lists-3 §4.1), so it is skipped WITHOUT
    // advancing `running` — see generatesMarker().
    if (childTag === 'li' && tag && UA_LIST_STYLE[tag] && generatesMarker(child?.properties)) {
      const type = resolvedListStyleType(child?.properties, here, author);
      const ordinal = ordinalFor(child._attrs, running);
      running = ordinal + 1;
      // A marker image replaces the text marker entirely (css-lists-3
      // §3.3) — nothing to bake, and not a failure either.
      const hasImage = child?.properties?.['list-style-image'] &&
        child.properties['list-style-image'] !== 'none';
      // Plain bullet keywords are out of scope BY DESIGN (see the header);
      // unsupported keywords are a real decline, counted.
      // A quoted type is a `<string>` marker (css-lists-3 §3.3): it carries its own
      // text, so there is no counter to resolve and nothing was declined.
      const isString = typeof type === 'string' && /^["']/.test(type);
      // An author name that `extends` a bullet does need help: no runtime knows
      // it, and all three painted "1." for it.
      const symbol = extendedBulletSymbol(author[type]?.bullet, flows.get(child));
      if (symbol && !hasImage) {
        asString = asCssString(`${symbol} `);
        tally.stamped++;
      } else if (!BULLET_STYLES.has(type) && !author[type]?.bullet && !hasImage && !isString) {
        const marker = markerStringFor(type, ordinal, author);
        asString = marker && markerAsString(type, marker, author, child);
        if (marker) { if (!asString) child._markerText = marker; tally.stamped++; } else { tally.declined++; }
      }
    }
    bakeNode(child, here, tally, author, flows);
    // After the walk, so nothing inside the item inherits its marker's text; and
    // re-inserted last, so it also wins over a `list-style` shorthand.
    if (asString) {
      delete child.properties?.['list-style-type'];
      child.properties = { ...child.properties, 'list-style-type': asString };
    }
  }
  return tally;
}

/** True when the fixture contains at least one list container with an `li`
 *  child — the gate that keeps every non-list fixture byte-identical. */
export function fixtureHasList(fixture) {
  const json = JSON.stringify(fixture?.components ?? {});
  return json.includes('"_tag":"li"') && /"_tag":"(ol|ul|menu|dir)"/.test(json);
}

/**
 * Bake one fixture in place.
 *
 * @param fixture the extracted fixture object (`{ components, _wpt }`).
 * @param html    the AUTHORED test source, for the dynamic-signal gate.
 *                Omit to skip that gate (unit tests supply fixtures only).
 * @returns `{ status: 'skipped'|'bailed'|'baked', stamped, declined, reason? }`
 */
export function bakeCounterStyles(fixture, html = '') {
  if (!fixtureHasList(fixture)) return { status: 'skipped', stamped: 0, declined: 0 };
  // Dynamic markers are out of contract — bail the whole fixture LOUDLY
  // rather than baking a subset that a counter-reset would have moved.
  if (touchesListItemCounter(html)) {
    markLossy(fixture);
    return { status: 'bailed', stamped: 0, declined: 0, reason: 'dynamic counters' };
  }
  // Wave 52 (lane L6 T7) — the author `@counter-style` table and the
  // script verdict. A script the recogniser cannot read (attachShadow,
  // external src, anything not a CSSCounterStyleRule setter) bails exactly
  // as the old `<script` substring did. A setter-only script is inert when
  // every assignment is one the CSSOM ignores (the 8 gate `-invalid` tests —
  // "Invalid values should be ignored"); since wave 56 a setter that takes
  // effect (the 7 valid cssom tests) is APPLIED to the rules before the table
  // is built, because the reference shows the document after the script ran.
  const rules = extractCounterStyleRules(html);
  const script = cssomScriptVerdict(html, rules);
  if (script.kind === 'foreign') {
    markLossy(fixture);
    return { status: 'bailed', stamped: 0, declined: 0, reason: 'dynamic counters (<script>)' };
  }
  const settled = script.kind === 'cssom' && script.mutates
    ? applyCssomSetters(rules, script.assignments) : rules;
  // null: the setter reaches a sheet whose rule indexes we cannot trust.
  if (settled === null) {
    markLossy(fixture, SCRIPT_MUTATION_REASON);
    return { status: 'bailed', stamped: 0, declined: 0,
      reason: `${SCRIPT_MUTATION_REASON} (a CSSOM counter-style setter takes effect after load)` };
  }
  const author = buildAuthorTable(settled);
  // Same discipline for the two MEASURED marker-override signals: a
  // `::marker { content }` rule replaces the counter text and `<ol reversed>`
  // re-anchors the whole run downward. See REVERSED_LIST_RX for the tests
  // each one was silently mis-stamping.
  if (markerContentReplaced(html) || REVERSED_LIST_RX.test(html)) {
    markLossy(fixture);
    return { status: 'bailed', stamped: 0, declined: 0, reason: 'marker override (::marker / reversed)' };
  }
  // …and for a document that turns some NON-`<li>` box into a list item,
  // which shifts every ordinal this `<li>`-only walker computes after it.
  if (NON_LI_LIST_ITEM_RX.test(html)) {
    markLossy(fixture);
    return { status: 'bailed', stamped: 0, declined: 0, reason: 'non-<li> list items' };
  }
  const tally = { stamped: 0, declined: 0 };
  for (const root of Object.values(fixture.components ?? {})) bakeNode(root, null, tally, author, flowsOf(fixture.components));
  // Declines are the honest record that some item kept a marker we could
  // not resolve; stamps alone never make a fixture lossy (the string is
  // the spec's own answer, computed, not approximated).
  if (tally.declined > 0) markLossy(fixture);
  if (tally.stamped > 0) { fixture._wpt ??= {}; fixture._wpt.counterStyleBaked = true; }
  return { status: 'baked', ...tally };
}

/** Roll the decline up to the fixture's `_wpt` block, matching the bidi
 *  bake's stamp discipline (ref fixtures carry no `lossy` field and are
 *  left untouched by design). */
function markLossy(fixture, extraReason = null) {
  // Read-only probe FIRST: the old `fixture._wpt ??= {}` ran before the
  // guard, so a fixture with no `_wpt` at all came out of a BAIL carrying a
  // brand-new empty `_wpt: {}` — i.e. not byte-identical, which is exactly
  // what the bail contract promises.
  if (!fixture?._wpt || !('lossy' in fixture._wpt)) return;
  fixture._wpt.lossy = true;
  // `extraReason` (SCRIPT_MUTATION_REASON) rides beside the bake's own
  // reason so the manifest names the wall, not just "unsupported".
  fixture._wpt.lossyReasons = [...new Set([...(fixture._wpt.lossyReasons ?? []),
    COUNTER_STYLE_LOSSY_REASON, ...(extraReason ? [extraReason] : [])])];
}
