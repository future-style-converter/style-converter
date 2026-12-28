// tools/titan/var-substitution.mjs — var() put in place by the rules of css-variables-1 §3 (wave 60).
//
// Text in, text out: this file knows nothing of elements or rules (custom-properties.mjs does). An environment is a
// Map from a custom property's name to its text; a name that is missing is "guaranteed-invalid" (§2.2).

/** Index just behind the string or comment that starts at `i`, or `i` when none starts there. */
function skipOpaque(src, i) {
  if (src[i] === '\\') return i + 2;
  if (src[i] === '"' || src[i] === "'") {
    let j = i + 1;
    while (j < src.length && src[j] !== src[i]) j += src[j] === '\\' ? 2 : 1;
    return j + 1;
  }
  if (src.startsWith('/*', i)) { const e = src.indexOf('*/', i + 2); return e < 0 ? src.length : e + 2; }
  return i;
}

/** The var() calls that stand in `src` outside other var() calls: `{ start, end, name, fallback }`; `fallback` is
 *  null when no comma is there (an empty one is a valid, empty fallback). Null for a call that cannot be read. */
export function varCalls(src) {
  const out = [];
  for (let i = 0; i < src.length;) {
    const past = skipOpaque(src, i);
    if (past !== i) { i = past; continue; }
    const m = /^var\(/i.exec(src.slice(i, i + 4));
    if (!m || /[-\w]/.test(src[i - 1] ?? '')) { i++; continue; }
    let depth = 1;
    let comma = -1;
    let j = i + 4;
    while (j < src.length && depth > 0) {
      const next = skipOpaque(src, j);
      if (next !== j) { j = next; continue; }
      if (src[j] === '(') depth++;
      else if (src[j] === ')') depth--;
      else if (src[j] === ',' && depth === 1 && comma < 0) comma = j;
      j++;
    }
    const close = depth === 0 ? j - 1 : j;                      // the end of the sheet closes an open call
    const name = src.slice(i + 4, comma < 0 ? close : comma).replace(/\/\*[\s\S]*?\*\//g, '').trim();
    if (!/^--[^\s(){};,]*$/.test(name)) return null;
    out.push({ start: i, end: j, name, fallback: comma < 0 ? null : src.slice(comma + 1, close).trim() });
    i = j;
  }
  return out;
}

export const hasVar = (value) => typeof value === 'string' && /(?<![-\w])var\(/i.test(value);

/** `value` with every var() replaced, or null when the declaration is invalid at computed-value time (§3.1). */
export function substitute(value, env) {
  if (!hasVar(value)) return value;
  const calls = varCalls(value);
  if (calls === null) return null;
  let out = '';
  let at = 0;
  // Tokens never grow together over a border (§3): `1var(--u)` with `px` is a number and a word, not `1px`.
  const add = (text) => { out += /[-\w%#.]$/.test(out) && /^[-\w%.]/.test(text) && text ? ` ${text}` : text; };
  for (const call of calls) {
    add(value.slice(at, call.start));
    const own = env.get(call.name);
    const text = own !== undefined ? own : call.fallback === null ? null : substitute(call.fallback, env);
    if (text === null) return null;
    add(text);
    at = call.end;
  }
  add(value.slice(at));
  return out.trim();
}

/** Every name `value` mentions, in fallbacks too: they all count for a cycle (§2.3). */
function namesIn(value) {
  const calls = hasVar(value) ? varCalls(value) : [];
  return (calls ?? []).flatMap((c) => [c.name, ...namesIn(c.fallback ?? '')]);
}

/**
 * The environment of one element.
 * @param {Record<string,string>} own the custom properties its cascade ended with, as written
 * @param {Map<string,string>} parent the environment of its parent
 * @param {Map<string,{initial?:string,inherits:boolean}>} registered the document's `@property` rules
 */
export function environment(own, parent, registered = new Map()) {
  const env = new Map(parent);
  for (const [name, reg] of registered) {
    if (!reg.inherits || !env.has(name)) { if (reg.initial === undefined) env.delete(name); else env.set(name, reg.initial); }
  }
  const mine = new Map();
  for (const [name, raw] of Object.entries(own)) {
    const word = raw.trim().toLowerCase();
    const inherits = registered.get(name)?.inherits !== false;
    if (word === 'inherit' || (inherits && (word === 'unset' || word.startsWith('revert')))) {
      if (parent.has(name)) env.set(name, parent.get(name));
    } else if (word === 'initial' || word === 'unset' || word.startsWith('revert')) {
      const initial = registered.get(name)?.initial;
      if (initial === undefined) env.delete(name); else env.set(name, initial);
    } else mine.set(name, raw);
  }
  // A property that refers to itself, directly or in a round, is invalid; so is everyone in the round.
  const uses = new Map([...mine].map(([name, raw]) => [name, namesIn(raw).filter((n) => mine.has(n))]));
  const inRound = (name) => {
    const seen = new Set();
    const walk = (n) => uses.get(n).some((m) => m === name || (!seen.has(m) && (seen.add(m), walk(m))));
    return walk(name);
  };
  const done = new Set();
  const settle = (name) => {
    if (done.has(name)) return;
    done.add(name);
    if (inRound(name)) { env.delete(name); return; }
    for (const used of uses.get(name)) settle(used);
    const text = substitute(mine.get(name), env);
    if (text === null) env.delete(name); else env.set(name, text);
  };
  // A round is taken out first: whoever only looks into it must find nothing there, whatever the order.
  for (const name of mine.keys()) if (inRound(name)) { done.add(name); env.delete(name); }
  for (const name of mine.keys()) settle(name);
  return env;
}
