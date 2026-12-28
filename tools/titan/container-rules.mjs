// tools/titan/container-rules.mjs — which elements the rules of an @container block apply to (wave 60).
//
// WHY. The condition asks for the size of an ancestor, which only layout knows, so the reader dropped the block and a
// card never got its wide layout. The pages we read stand still, so the question has one answer: Chrome is asked for
// it, and the block's rules then take part in the cascade like any other, for exactly those elements. Nothing about
// containers has to be evaluated on a phone.
//
// THE QUESTION. Each block gets a custom property that does not inherit; its rules set it; the computed style says for
// every element (and its ::before / ::after) whether the block is on. An element is named by its place among its
// siblings, from <body> down: `0/3/1`.

import { withImpliedBodies } from './implied-tbody.mjs';

/** The element's place as the reader knows it: from the walker's own sibling numbers, and with the <tbody> the browser
 *  counts and the source may leave out. */
export function placeOf(ancestors, pos) {
  ({ chain: ancestors, pos } = withImpliedBodies(pos?.siblings?.[pos.sibIndex]?.tag, pos, ancestors));
  const chain = [...(ancestors ?? []).filter((a) => !a.pos?.isRoot && a.tag !== 'html' && a.tag !== 'body').map((a) => a.pos), pos];
  return chain.every((p) => p?.domSibIndex !== undefined) ? chain.map((p) => p.domSibIndex).join('/') : null;
}

/** In the page: for every @container block in sheet order, the places it is on for. */
export function inPageContainerPlaces() {
  const blocks = [];
  const walk = (rules, inside) => {
    for (const rule of rules ?? []) {
      if (rule instanceof CSSMediaRule && !matchMedia(rule.conditionText).matches) continue;   // the reader skips these too
      if (rule instanceof CSSSupportsRule && !CSS.supports(rule.conditionText)) continue;
      let here = inside;
      if (rule instanceof CSSContainerRule) { here = [...inside, blocks.length]; blocks.push(here); }
      if (rule.style && rule.selectorText) for (const n of here) rule.style.setProperty(`--cq-${n}`, '1', 'important');
      if (rule.cssRules) walk(rule.cssRules, here);
      if (rule.styleSheet) walk(rule.styleSheet.cssRules, here);
    }
  };
  // The sheets the reader takes, in the same order (document-sheets.mjs); one for print holds blocks it drops.
  for (const s of document.styleSheets) if (!s.disabled && (!s.media.mediaText || matchMedia(s.media.mediaText).matches)) walk(s.cssRules, []);
  blocks.forEach((_, n) => CSS.registerProperty({ name: `--cq-${n}`, syntax: '*', inherits: false }));
  const skip = new Set(['TITLE', 'META', 'LINK', 'STYLE', 'SCRIPT', 'BASE', 'HEAD']);
  const places = blocks.map(() => []);
  const visit = (el, path) => {
    for (const [pseudo, end] of [[null, ''], ['::before', '::before'], ['::after', '::after']]) {
      const cs = getComputedStyle(el, pseudo);
      blocks.forEach((_, n) => { if (cs.getPropertyValue(`--cq-${n}`)) places[n].push(path + end); });
    }
    let i = 0;
    for (const kid of el.children) { if (!skip.has(kid.tagName)) { visit(kid, path ? `${path}/${i}` : String(i)); i += 1; } }
  };
  if (blocks.length) visit(document.body, '');
  return places;
}
