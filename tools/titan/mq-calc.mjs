// tools/titan/mq-calc.mjs — evaluate the `calc()` a media feature may use for its length (css-values-4 section 10).
//
// WHY. css-values/calc-in-media-queries-001 and -002 hide their green page behind `@media (min-width: calc(100px))`.
// The media-query evaluator in extract-fixture.mjs refused every calc(), so the rule counted as "not proven" and the
// red page shipped. A media query sees no element, so its calc() holds only absolute lengths and numbers: four
// operators and parentheses decide it completely. Anything else (min(), var(), a unit we do not know) returns null,
// which every caller reads as "not proven", never as false.

/** Split a calc body into tokens, or null when a character fits no token. A `+`/`-` that touches the next digit is
 *  part of that number (css-syntax-3), so `1px +1px` becomes two values in a row, which the parser then rejects. */
function tokenize(src) {
  const rx = /\s*(?:([+-]?(?:\d+\.?\d*|\.\d+)[a-z%]*)|(calc\(|\()|(\))|([*/])|([+-])(?=\s))/iy;
  const out = [];
  let at = 0;
  const text = src.trimEnd();
  while (at < text.length) {
    rx.lastIndex = at;
    const m = rx.exec(text);
    if (!m) return null;                                       // not a token of this small grammar
    // `+` and `-` need white space on BOTH sides (section 10.1); the regex checks the right side, this the left.
    if (m[5] && !/^\s/.test(m[0])) return null;
    out.push(m[1] ? { value: m[1] } : { op: m[2] ? '(' : (m[3] ?? m[4] ?? m[5]) });
    at = rx.lastIndex;
  }
  return out;
}

/** The px value of a whole `calc(…)` text, or null when it is not a length we can prove.
 *  `lengthPx` is the caller's own length reader, so units mean the same inside and outside calc(). Values carry their
 *  type (`len` 1 = length, 0 = plain number), because `calc(5)` or `calc(1px * 1px)` is invalid, not 5 or 1. */
export function calcLengthPx(text, lengthPx) {
  const m = /^calc\(([\s\S]*)\)$/i.exec(text.trim());
  const tokens = m && tokenize(m[1]);
  if (!tokens?.length) return null;
  let i = 0;
  const factor = () => {                                       // a value or a parenthesised sum
    const t = tokens[i++];
    if (t?.op === '(') {
      const inner = sum();
      return tokens[i++]?.op === ')' ? inner : null;           // unbalanced → not provable
    }
    if (!t?.value) return null;
    if (/[a-z%]$/i.test(t.value)) {                            // has a unit: must be a length the caller knows
      const px = lengthPx(t.value);
      return px === null ? null : { v: px, len: 1 };
    }
    return { v: Number.parseFloat(t.value), len: 0 };          // a plain number, `0` included (section 10.8)
  };
  const product = () => {
    let a = factor();
    while (a && (tokens[i]?.op === '*' || tokens[i]?.op === '/')) {
      const op = tokens[i++].op;
      const b = factor();
      if (!b) return null;
      if (op === '*') a = a.len + b.len > 1 ? null : { v: a.v * b.v, len: a.len + b.len };
      else a = b.len || b.v === 0 ? null : { v: a.v / b.v, len: a.len };   // divide by a non-zero number only
    }
    return a;
  };
  const sum = () => {
    let a = product();
    while (a && (tokens[i]?.op === '+' || tokens[i]?.op === '-')) {
      const sign = tokens[i++].op === '+' ? 1 : -1;
      const b = product();
      if (!b || b.len !== a.len) return null;                  // a length plus a number has no type
      a = { v: a.v + sign * b.v, len: a.len };
    }
    return a;
  };
  const r = sum();
  return r && r.len === 1 && i === tokens.length ? r.v : null; // leftover tokens mean a syntax error
}
