// tools/titan/bidi-first-fragments.mjs — `::first-letter` and `::first-line` in a text that is turned round (wave 60).
//
// WHY. first-fragment-bake.mjs writes the piece as an element, and leaves out a text that bidi-bake.mjs is going to place
// piece by piece. That pass measured the pieces where the browser put them, the drop cap of a Hebrew article too, but
// gave each the style of the paragraph: a small black letter alone at the edge. It knows here which piece is which.
// Runs INSIDE the test page; no function may use a name from outside itself.

export const stylesFragments = (source) => /::?first-(?:letter|line)\b/i.test(source);

/**
 * One text node as `[{ style, chars }]`, the first letter and the first line of its block with their own style.
 * @param {{c: string, rects: {y: number, h: number}[]}[]} chars the text node's characters with their boxes
 * @param {Object} style what the whole node is drawn with (the names of getComputedStyle)
 */
export function inPageFragmentPieces(node, chars, style) {
  let block = node.parentElement;
  while (block && /^(?:inline|contents)$/.test(getComputedStyle(block).display)) block = block.parentElement;
  if (!block) return [{ style, chars }];
  const own = getComputedStyle(block);
  /** What the rule changes, for a text that has the block's own value (css-pseudo-4 §2.1.1: the rest it inherits). */
  const said = (kind) => {
    const cs = getComputedStyle(block, `::${kind}`);
    const names = Object.keys(style).filter((name) => cs[name] !== own[name] && style[name] === own[name]);
    return names.length ? Object.fromEntries(names.map((name) => [name, cs[name]])) : null;
  };
  const line = said('first-line'), letter = said('first-letter');
  if (!line && !letter) return [{ style, chars }];
  const texts = document.createTreeWalker(block, NodeFilter.SHOW_TEXT);
  let first = texts.nextNode();
  while (first && !first.data.trim()) first = texts.nextNode();
  // css-pseudo-4 §2.2: the letter with the punctuation around it.
  const lead = first === node && letter ? /^\s*\p{P}*[\p{L}\p{N}\p{S}]\p{M}*\p{P}*/u.exec(node.data)?.[0] : null;
  const letters = lead ? [...lead].length : 0;
  // The line of the text behind the letter; a floated letter is higher than its line.
  const range = document.createRange();
  range.setStart(first, first === node && lead ? Math.min(lead.length, first.length) : 0);
  range.setEnd(first, first.length);
  const top = [...range.getClientRects()].find((r) => r.width > 0);
  const onLine = (c) => c.rects.length === 0 ? null : !!top && c.rects[0].y < top.top + top.height / 2;
  const out = [];
  let last = null, before = false;
  chars.forEach((c, i) => {
    const inLine = line ? onLine(c) ?? before : false;               // a character without a box stays with the one before
    before = inLine;
    const kind = `${i < letters}${inLine}`;
    if (kind !== last) out.push({ style: { ...style, ...(inLine ? line : {}), ...(i < letters ? letter : {}) }, chars: [] });
    last = kind;
    out.at(-1).chars.push(c);
  });
  return out;
}
