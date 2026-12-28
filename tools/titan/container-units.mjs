// tools/titan/container-units.mjs — `width: 50cqw` in px (wave 60).
//
// WHY. A container unit is a hundredth of an ancestor's size (css-contain-3, "Container Relative Lengths"), which only
// layout knows. It went out as it was written: the web runtime asks its own wrappers, and a phone has no containers, so
// half of a card of 200px was drawn 195px wide. A page we read stands still, and Chrome is asked, as for the rules of an
// @container block (container-rules.mjs): what one of each unit measures at every element, and at its ::before / ::after.

const USED = /(?<![-\w.#])([+-]?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?)(cqw|cqh|cqi|cqb|cqmin|cqmax)\b/gi;

export const usesContainerUnits = (source) => new RegExp(USED.source, 'i').test(source);

/** In the page: `[path, {cqw: px, …}]` of every element, `path::before` of its generated boxes. */
export function inPageContainerUnits() {
  const units = ['cqw', 'cqh', 'cqi', 'cqb', 'cqmin', 'cqmax'];
  // A hundred of each, or a small container would be read with the browser's rounding.
  for (const unit of units) CSS.registerProperty({ name: `--unit-${unit}`, syntax: '<length>', inherits: false, initialValue: '0px' });
  const sheet = document.createElement('style');
  sheet.textContent = `*, *::before, *::after { ${units.map((unit) => `--unit-${unit}: 100${unit} !important;`).join(' ')} }`;
  document.head.append(sheet);
  const skip = new Set(['TITLE', 'META', 'LINK', 'STYLE', 'SCRIPT', 'BASE', 'HEAD']);
  const found = [];
  const visit = (el, path) => {
    for (const pseudo of [null, '::before', '::after']) {
      const cs = getComputedStyle(el, pseudo);
      found.push([path + (pseudo ?? ''), Object.fromEntries(units.map((unit) => [unit, parseFloat(cs.getPropertyValue(`--unit-${unit}`)) / 100]))]);
    }
    let i = 0;
    for (const kid of el.children) { if (!skip.has(kid.tagName)) { visit(kid, path ? `${path}/${i}` : String(i)); i += 1; } }
  };
  visit(document.body, '');
  sheet.remove();
  return found;
}

const settle = (props, one) => {
  if (!props || !one) return;
  for (const [name, value] of Object.entries(props)) {
    if (typeof value !== 'string' || !/cq(?:[whib]|min|max)\b/i.test(value) || /^content$/.test(name)) continue;
    props[name] = value.replace(USED, (_, n, unit) => `${Number((Number(n) * one[unit.toLowerCase()]).toFixed(3))}px`);
  }
};

/** Write the units of an element and of its generated boxes in px. @param {Map<string, Object>} answers by place */
export function settleContainerUnits(props, pseudo, answers, place) {
  settle(props, answers.get(place));
  for (const [name, bag] of Object.entries(pseudo ?? {})) settle(bag, answers.get(`${place}::${name}`) ?? answers.get(place));
}

