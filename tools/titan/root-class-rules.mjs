// tools/titan/root-class-rules.mjs — rules that reach <html> or <body> by a class, an id or an attribute (wave 60).
//
// WHY. The page's own box is no element of the tree the reader walks: propsForBodyRoot collects the rules for it, and it
// knew the names `body`, `html`, `:root` and `*` only. `<body class="text-slate-900">`, `body.home { … }` and
// `html[data-theme=dark] body { … }`, which every framework writes, left the page without its colour and its font.
// Such a rule is handed on under the plain name of the element it matches.

/** A selector propsForBodyRoot reads by itself: one compound without class, id or attribute. */
const PLAIN = /^[^\s>+~.#[]+$/;

/**
 * @param rules parseCss's list
 * @param {(selector: string, scope: 'html' | 'body') => string | null} match the reader's own matcher for the element:
 *        '' for the element itself, a pseudo-element's name, or null
 * @param specificity of a rule, and `compare` for two of them
 * @returns the same array when no such rule reaches either element; else the plain ones first and these behind them,
 *          weaker ones first (css-cascade-4 §6.1)
 */
export function withRootClassRules(rules, match, specificity, compare) {
  const named = [];
  for (const rule of rules) {
    const selector = rule.selector.trim();
    if (PLAIN.test(selector) || rule.blocks) continue;               // an @container block is Chrome's to answer
    for (const scope of ['body', 'html']) {
      const at = match(selector, scope);
      if (at === null) continue;
      named.push({ ...rule, selector: at ? `${scope}::${at}` : scope, specificity: specificity(rule) });
      break;
    }
  }
  return named.length ? [...rules, ...named.sort((a, b) => compare(a.specificity, b.specificity))] : rules;
}
