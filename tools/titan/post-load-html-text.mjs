// tools/titan/post-load-html-text.mjs — text a script placed directly under <html>, outside the body.
//
// WHY. css-writing-modes/direction-propagation-body-contain-root runs `documentElement.insertBefore(textNode, body)`. The
// HTML parser never builds that shape (it moves such text into the body), so every walker of this pipeline starts at the
// body, and the page's only line of text was missing on all three platforms.
//
// WHY A COMPONENT OF ITS OWN. The text is a child of <html>, so it inherits from <html>, not from the body. The test is
// about exactly that: the body is `direction: rtl`, the text must stay left aligned. Nesting it in the body component, or
// leaving its direction open, would lose the point. So it becomes a root component next to the body's children, and each
// inherited property whose value on <html> differs from the body's is written on it.
import { rootInheritedBakeProps } from './extract-fixture.mjs';

/** Inherited properties compared between <html> and <body>: the ones a body rule is seen to set in the corpus (the
 *  extractor's own bake-down list) plus the two that change how a line of text is laid out. */
export const HTML_TEXT_PROPERTIES = [
  'direction', 'writing-mode', 'white-space', 'color', 'font-family', 'font-size', 'font-style', 'font-weight',
  'letter-spacing', 'line-height', 'text-align', 'visibility', 'word-spacing',
];

/** Runs inside the page (no outside references). Returns `[{ side: 'before'|'after', text, styles }]`, one entry per run of
 *  text beside the body, in document order. `styles` holds only the values that differ from the body's. */
export function inPageHtmlText(names) {
  const root = document.documentElement, body = document.body;
  if (!body || getComputedStyle(root).display === 'none') return [];       // nothing of <html> is painted
  const own = getComputedStyle(root), bodys = getComputedStyle(body), styles = {};
  for (const n of names) if (own.getPropertyValue(n) !== bodys.getPropertyValue(n)) styles[n] = own.getPropertyValue(n);
  const out = [];
  let side = 'before', open = false;                                       // `open`: the last node extended a run
  for (const node of root.childNodes) {
    if (node === body) { side = 'after'; open = false; continue; }
    if (node.nodeType === 8) continue;                                     // a comment does not end a run of text
    if (node.nodeType !== 3) { open = false; continue; }                   // <head> and other elements do
    if (open) out[out.length - 1].text += node.data;
    else out.push({ side, text: node.data, styles });
    open = true;
  }
  return out;
}

/** Insert the runs into the fixture as `<stem>__htmltext<N>` components: `before` ones ahead of the first body child (after
 *  the body-root entry, which paints the canvas behind everything), `after` ones at the end. Returns how many were added;
 *  with none the fixture is untouched. */
export function insertHtmlText(fixture, stem, runs) {
  const bodyId = `${stem}__body`;
  const bodyProps = fixture.components[bodyId]?.properties;
  const made = { before: [], after: [] };
  let n = 0;
  for (const run of runs) {
    const text = run.text.replace(/[ \t\n\r\f]+/g, ' ').replace(/^ | $/g, '');   // the CSS collapse every other text gets
    if (!text) continue;                                                          // white space makes no line box here
    const properties = { ...run.styles };
    // What <html> itself declares sits in the merged html+body bag. The other root components get those values copied on
    // (they are siblings of the body on the wire); this one needs the same copy, minus the keys that differ (set above).
    if (bodyProps) Object.assign(properties, rootInheritedBakeProps(bodyProps, properties) ?? {});
    made[run.side].push([`${stem}__htmltext${n++}`, { properties, _text: text }]);
  }
  if (n === 0) return 0;
  const all = Object.entries(fixture.components);
  // A sized body holds its children itself (extract-fixture's slotting): then it is a real box in the flow, not only the
  // canvas entry, and text before it must come before it.
  const isCanvasOnly = ([id, c]) => id === bodyId && !c.children;
  const head = all.filter(isCanvasOnly), rest = all.filter((e) => !isCanvasOnly(e));
  fixture.components = Object.fromEntries([...head, ...made.before, ...rest, ...made.after]);
  return n;
}
