// RawMath.ts — values the converter handed on as the author's text because a math function or var() stands in them:
// {type:'raw', value:'calc(1em + 2px) 3em'}, {raw:'…'} or the bare text (schema/spec/02-values.md, "Math functions").
// The browser resolves every unit in them, so the text is emitted as it is.
// Everything else that arrives as raw text stays out: it is a value this runtime has no reading for.

const FUNCTIONS = '(?:-webkit-)?calc|min|max|clamp|round|mod|rem|abs|sign|hypot|pow|sqrt|exp|log|a?sin|a?cos|a?tan|atan2|progress|var|env|attr';
const ANYWHERE = new RegExp(`(?<![-\\w])(?:${FUNCTIONS})\\(`, 'i');
const AT_START = new RegExp(`^(?:${FUNCTIONS})\\(`, 'i');

/** The text of a raw payload with a math function or var() in it, else undefined. */
export function rawMath(data: unknown): string | undefined {
  const o = data as { type?: unknown; value?: unknown; raw?: unknown } | null;
  const text = typeof data === 'string' ? data
    : o === null || typeof o !== 'object' ? undefined
    : o.type === 'raw' ? o.value ?? o.raw : o.raw;
  return typeof text === 'string' && ANYWHERE.test(text) ? text.trim() : undefined;
}

/**
 * The same for a property that takes a number or an angle, whose text stands under `expr`: {expr}, {type:'…Expression',
 * expr} or {original:{type:'expression', expr}} (`opacity: calc(0.25 + 0.25)`, schema/spec/02-values.md).
 */
export function mathExpression(data: unknown): string | undefined {
  const o = data as { expr?: unknown; original?: { expr?: unknown } } | null;
  const text = o === null || typeof o !== 'object' ? undefined : o.expr ?? o.original?.expr;
  return typeof text === 'string' && ANYWHERE.test(text) ? text.trim() : rawMath(data);
}

/** [text] cut at the characters [cut] matches that stand outside parentheses and quotes. */
function splitOutside(text: string, cut: RegExp): string[] {
  const out: string[] = [];
  let depth = 0;
  let quote = '';
  let part = '';
  for (const c of text) {
    if (quote) { if (c === quote) quote = ''; } else if (c === '"' || c === "'") quote = c;
    else if (c === '(') depth++;
    else if (c === ')') depth--;
    if (depth === 0 && !quote && cut.test(c)) { out.push(part); part = ''; } else part += c;
  }
  return [...out, part].map((p) => p.trim()).filter((p) => p !== '');
}

/** The parts between blanks: `calc(1em + 2px) 3em` has two. */
export const splitAtBlanks = (text: string): string[] => splitOutside(text, /\s/);

/** The parts between commas: `url(a,b.png), none` has two. */
export const splitAtCommas = (text: string): string[] => splitOutside(text, /,/);

/** The same payload when the text is ONE function, which can stand where a length does. */
export function rawMathLength(data: unknown): string | undefined {
  const text = rawMath(data);
  return text !== undefined && AT_START.test(text) && splitAtBlanks(text).length === 1 ? text : undefined;
}
