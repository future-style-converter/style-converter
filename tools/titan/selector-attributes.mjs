// tools/titan/selector-attributes.mjs — attribute selectors for the static
// matcher (extract-fixture.mjs parseCompound / compoundMatches), wave 58 L17.
//
// THE DEFECT, seen in css-writing-modes/forms/input-range-zero-inline-size:
// `input[type=range] { visibility: hidden }` was refused as a whole, and the
// live pass does not read `visibility`, so the web picture showed blue slider
// thumbs where the reference shows nothing.
//
// Selectors-4 §6: `[name]`, `[name=value]` and the operators ~= |= ^= $= *=,
// each with an optional `i` / `s` flag. Anything else is null, and the caller
// drops the rule as before.

/** Attributes whose VALUES compare case-insensitively in an HTML document
 *  (HTML Living Standard, "Case-sensitivity of selectors"). */
const CASELESS_VALUES = new Set(('accept accept-charset align alink axis bgcolor charset checked clear '
  + 'codetype color compact declare defer dir direction disabled enctype face frame hreflang http-equiv '
  + 'lang language link media method multiple nohref noresize noshade nowrap readonly rel rev rules scope '
  + 'scrolling selected shape target text type valign valuetype vlink').split(' '));

// name, then optionally: operator, a quoted string or an identifier, a flag.
// An identifier cannot begin with a digit, so `[data-n=1]` is invalid CSS.
const BLOCK = new RegExp('^\\[\\s*([-\\w]+)\\s*'
  + '(?:([~|^$*]?=)\\s*(?:"([^"\\\\]*)"|\'([^\'\\\\]*)\'|(-?[A-Za-z_][-\\w]*|--[-\\w]*))\\s*([iIsS])?\\s*)?\\]');

/** Read the attribute selector that starts at `at` in a compound. Returns
 *  `{ end, name, op, value, caseless }` (`end` is the index after `]`), or
 *  null when it is not one we can decide: an escape, a namespace, a value torn
 *  by the comma split of a selector list. */
export function readAttributeSelector(compound, at) {
  const m = BLOCK.exec(compound.slice(at));
  if (!m) return null;
  const name = m[1].toLowerCase();                 // HTML attribute names are caseless
  const flag = m[6]?.toLowerCase();
  return {
    end: at + m[0].length, name, op: m[2] ?? null, value: m[3] ?? m[4] ?? m[5] ?? null,
    caseless: flag === 'i' || (flag !== 's' && CASELESS_VALUES.has(name)),
  };
}

/** Does an element with this attribute bag (lower-case names) match? */
export function attributeSelectorMatches(sel, attrs) {
  if (!Object.hasOwn(attrs ?? {}, sel.name)) return false;
  if (sel.op === null) return true;
  const fold = (s) => (sel.caseless ? s.toLowerCase() : s);
  const have = fold(String(attrs[sel.name]));
  const want = fold(sel.value);
  switch (sel.op) {
    case '=': return have === want;
    // One word of a space-separated list; an empty or spaced value is none.
    case '~=': return want !== '' && !/\s/.test(want) && have.split(/\s+/).includes(want);
    case '|=': return have === want || have.startsWith(`${want}-`);
    // §6.2: with the empty string these three match nothing.
    case '^=': return want !== '' && have.startsWith(want);
    case '$=': return want !== '' && have.endsWith(want);
    case '*=': return want !== '' && have.includes(want);
    default: return false;
  }
}
