// tools/titan/calc-fold.mjs — a calc() whose lengths all have one unit is one length (wave 60).
//
// `calc(var(--gap) * 2)` reads `calc(8px * 2)` once var() is in place. The value is known, so it goes out as `16px`,
// which every property parser of the converter reads. Mixed units (`100% - 2rem`) stay as written.

import { calcLengthPx } from './mq-calc.mjs';

/** Where the call that opens at `open` (its bracket) closes, or -1. */
function closing(src, open) {
  let depth = 0;
  for (let i = open; i < src.length; i++) {
    if (src[i] === '(') depth++;
    else if (src[i] === ')' && --depth === 0) return i;
  }
  return -1;
}

/** `value` with every calc() of one unit worked out. */
export function foldCalcs(value) {
  let out = value;
  for (let from = 0; ;) {
    const m = /(?<![-\w])calc\(/i.exec(out.slice(from));
    if (!m) return out;
    const start = from + m.index;
    const end = closing(out, start + m[0].length - 1);
    if (end < 0) return out;
    const call = out.slice(start, end + 1).replace(/(?<=[(\s*/+-])calc\(/gi, '(').replace(/^\(/, 'calc(');
    const units = new Set([...call.matchAll(/(?<![-\w#.])(?:\d+\.?\d*|\.\d+)([a-z%]*)/gi)].map((u) => u[1].toLowerCase()));
    units.delete('');
    const n = units.size === 1 ? calcLengthPx(call, (token) => Number.parseFloat(token)) : null;
    if (n === null || !Number.isFinite(n)) { from = start + m[0].length; continue; }
    const text = `${+n.toFixed(4)}${[...units][0]}`;
    out = out.slice(0, start) + text + out.slice(end + 1);
    from = start + text.length;
  }
}
