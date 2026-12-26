// tools/titan/nested-rules.mjs — style rules written inside a style rule
// (css-nesting-1), for extract-fixture.mjs parseCss. Wave 58 L17.
//
// THE DEFECT, seen in css-anchor-position/anchor-fixed-pos-descendant:
// `p > span { …; &::before { content: ""; … } }` was read as one list of
// declarations. The generated box was lost and its declarations were written
// on the span, one of them under the name `&::before { content`.

/** Cut a rule body into its own declarations and the rules nested in it.
 *  Returns `{ own, nested: [{ selectors, body }] }`; `own` is the untouched
 *  body when nothing is nested. A nested at-rule is left out of both, as
 *  parseCss leaves out the at-rules it does not know at the top level. */
export function splitNestedRules(body) {
  if (!body.includes('{')) return { own: body, nested: [] };
  const own = [];
  const nested = [];
  let quote = null;
  let depth = 0;       // `{` and `(` nesting outside strings
  let start = 0;       // where the current declaration or prelude began
  let open = -1;       // the `{` of the nested rule being read
  for (let i = 0; i < body.length; i++) {
    const ch = body[i];
    if (ch === '\\') { i++; continue; }
    if (quote) { if (ch === quote) quote = null; continue; }
    if (ch === '"' || ch === "'") { quote = ch; continue; }
    if (ch === '(') { depth++; continue; }
    if (ch === ')') { depth--; continue; }
    if (ch === '{') {
      // `--x: { … }` is a custom property whose value holds braces.
      if (depth === 0 && !/^\s*--[-\w]*\s*:/.test(body.slice(start, i))) open = i;
      depth++;
    } else if (ch === '}') {
      depth--;
      if (depth === 0 && open >= 0) {
        const prelude = body.slice(start, open).trim();
        if (prelude && !prelude.startsWith('@')) nested.push({ selectors: prelude, body: body.slice(open + 1, i) });
        open = -1;
        start = i + 1;
      }
    } else if (ch === ';' && depth === 0) {
      own.push(body.slice(start, i));
      start = i + 1;
    }
  }
  own.push(body.slice(start));
  return { own: own.join(';'), nested };
}

/** One nested selector written out for one parent selector, or null when the
 *  text cannot stand for it. `&` means `:is(<parent>)` (css-nesting-1 §3.2);
 *  putting the parent's text there says the same as long as nothing but the
 *  parent's own compound is on its left, or the parent is one compound. */
export function nestedSelector(selector, parent) {
  const sel = selector.trim();
  if (!sel || /::?(?:before|after|marker)\b/.test(parent)) return null;   // nothing nests in a pseudo-element
  if (!sel.includes('&')) return `${parent} ${sel}`;             // relative, also `> b`
  const simple = !/[\s>+~]/.test(parent);
  if (/&[-\w]/.test(sel)) return null;                            // `&div` would join two names
  if (!simple && sel.lastIndexOf('&') > 0) return null;           // `.a &` with a two-part parent
  return sel.replaceAll('&', parent);
}
