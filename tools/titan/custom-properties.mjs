// tools/titan/custom-properties.mjs — custom properties in the cascade, inherited, and put in place of var() (wave 60).
//
// WHY. The reader skipped every `--name` declaration, and nothing downstream can look one up: the wire carried
// `var(--brand)` without a definition, so colours, borders, corners and spaces of every page that uses them were lost.
// The page's rules and the tree are only known here, so the value is worked out here (css-variables-1 §2 and §3).
//
// A document without `var(` gets no scope at all and is read exactly as before.

import { foldCalcs } from './calc-fold.mjs';
import { environment, hasVar, substitute } from './var-substitution.mjs';

const EMPTY = new Map();

/** `@property --x { inherits: …; initial-value: … }` (css-properties-values-api-1 §3), by name. */
export function registeredProperties(css) {
  const out = new Map();
  for (const [, name, body] of css.matchAll(/@property\s+(--[-\w]+)\s*\{([^}]*)\}/gi)) {
    const initial = /(?:^|;)\s*initial-value\s*:\s*([^;]*)/i.exec(body)?.[1].trim();
    out.set(name, { inherits: !/(?:^|;)\s*inherits\s*:\s*false/i.test(body), ...(initial === undefined ? {} : { initial }) });
  }
  return out;
}

/** Put the values of `env` into one bag of declarations. A declaration that turns out invalid is `unset`
 *  (css-variables-1 §3): the value it had beaten in the cascade does not come back. */
function settleBag(bag, env) {
  for (const [name, value] of Object.entries(bag)) {
    if (!hasVar(value)) continue;
    const text = substitute(value, env);
    bag[name] = text === null || text === '' ? 'unset' : foldCalcs(text);
  }
}

/**
 * The document's custom properties, or null when nothing in it says var().
 *
 * @param {string} source  the page
 * @param {string} css     its style sheets
 * @param {object} tools   the reader's own `parseCss` and `cascade` (propsForElement), so that layers, importance,
 *                         specificity and media rules count here exactly as they do for every other property
 * @param {object} roots   `{ html, body }`, each `{ tag, attrs, pos }`
 */
export function customPropertyScope(source, css, { parseCss, cascade }, roots) {
  if (!hasVar(css) && !hasVar(source)) return null;
  const rules = parseCss(css, { custom: true });
  const registered = registeredProperties(css);
  const start = environment({}, EMPTY, registered);
  const known = new WeakMap();                                  // chain entry → its environment
  const own = (el, chain) => cascade(rules, el.tag, el.attrs, chain, el.pos, { customOnly: true });

  /** The environment of the last element of `chain` (outermost first). */
  const envOf = (chain) => {
    if (chain.length === 0) return start;
    const el = chain[chain.length - 1];
    if (known.has(el)) return known.get(el);
    const up = chain.slice(0, -1);
    const env = environment(own(el, up).props, envOf(up), registered);
    known.set(el, env);
    return env;
  };

  return {
    /** Resolve every var() of one element's cascade result, its generated boxes included. */
    settle(result, tag, attrs, chain, pos) {
      const bags = Object.entries(result.pseudo ?? {}).filter(([, bag]) => Object.values(bag).some(hasVar));
      if (bags.length === 0 && !Object.values(result.props).some(hasVar)) return;
      const mine = own({ tag, attrs, pos }, chain ?? []);
      const env = environment(mine.props, envOf(chain ?? []), registered);
      settleBag(result.props, env);
      for (const [name, bag] of bags) settleBag(bag, environment(mine.pseudo[name] ?? {}, env, registered));
    },
    /** The keyframes of an animation as this element reads them: var() in a keyframe takes the element's own values
     *  (css-variables-1 §3). The same map when none of them says var(). */
    settleKeyframes(map, tag, attrs, chain, pos) {
      const says = (frames) => frames.some((f) => Object.values(f.props).some(hasVar));
      if (!Object.values(map ?? {}).some(says)) return map;
      const env = environment(own({ tag, attrs, pos }, chain ?? []).props, envOf(chain ?? []), registered);
      return Object.fromEntries(Object.entries(map).map(([name, frames]) => [name, !says(frames) ? frames : frames.map((f) => {
        const props = { ...f.props };
        settleBag(props, env);
        return { ...f, props };
      })]));
    },
    /** The rules of the root scope, read against the element each one names (propsForBodyRoot merges the two). */
    settleRootRules: (list) => list.map((rule) => {
      if (!Object.values(rule.props).some(hasVar)) return rule;
      const props = { ...rule.props };
      settleBag(props, envOf(/(?:^|[^-\w.#])body\b/i.test(rule.selector) ? [roots.html, roots.body] : [roots.html]));
      return { ...rule, props };
    }),
  };
}
