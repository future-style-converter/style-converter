// tools/titan/counter-style-scope.mjs — wave 57, lane L9 (U6).
//
// Two questions about a whole document that both counter bakes ask of the
// AUTHORED source before they trust their own arithmetic.

import { parseCounterReset, parseCounterPairs } from './counter-functions.mjs';
import { extractCounterStyleRules, buildAuthorTable, cssomScriptVerdict } from './counter-style-author.mjs';

/** One `counter-reset|set|increment: value` declaration. */
const COUNTER_DECL_RX = /\bcounter-(reset|set|increment)\s*:([^;{}"']*)/gi;
/** Any mention at all, to notice one the expression above did not read. */
const COUNTER_WORD_RX = /\bcounter-(?:reset|set|increment)\b/gi;

/**
 * Does the document change the `list-item` counter, the one list markers show
 * (css-lists-3 §4.1)? A counter of any other name cannot move a marker:
 * counter-style-at-rule/descriptor-suffix resets `p` beside two plain lists,
 * and giving up there cost the picture a third of its text.
 *
 * True as well when a declaration cannot be read (`var()`, a script string):
 * then nobody knows which counter it names.
 */
export function touchesListItemCounter(html) {
  const css = String(html).replace(/\/\*[\s\S]*?\*\//g, '');          // a comment declares nothing
  const decls = [...css.matchAll(COUNTER_DECL_RX)];
  // A mention outside a declaration (a script, `transition-property`) is unread.
  if (decls.length !== (css.match(COUNTER_WORD_RX) ?? []).length) return true;
  return decls.some(([, prop, raw]) => {
    const value = raw.replace(/!\s*important\s*$/i, '').trim();
    const pairs = prop.toLowerCase() === 'reset' ? parseCounterReset(value) : parseCounterPairs(value, 0);
    return pairs === null || pairs.some((p) => p.name === 'list-item');
  });
}

/**
 * The author `@counter-style` table for `counter()`, or null when the source
 * does not show every rule: no source given, an imported or linked sheet, or a
 * script that may change a rule. With null a caller must refuse a name it does
 * not know; with a table such a name is undefined, which §2 calls `decimal`.
 */
export function documentAuthorTable(html) {
  if (!html || /@import\b|<link\b[^>]*\bstylesheet\b/i.test(html)) return null;
  const rules = extractCounterStyleRules(html);
  const script = cssomScriptVerdict(html, rules);
  // A setter-only script whose every value is invalid leaves the rules alone.
  if (script.kind === 'foreign' || script.mutates) return null;
  return buildAuthorTable(rules);
}
