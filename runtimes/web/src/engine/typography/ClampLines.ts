// ClampLines.ts — reads the line boxes the browser made, for the two features
// that end a box at a chosen line: `line-clamp` (LineClampPlacement.ts) and
// `continue: discard` (engine/regions/ContinueDiscard.ts). css-overflow-4
// §5: a clamp counts the line boxes of the box's own block formatting context.

/** One character, line break or atomic inline box, where the browser put it. */
export interface InkUnit {
  /** The text node, or the element for a `<br>` or an atomic inline box. */
  node: Text | Element;
  /** Offset of the character in the text node; 0 for an element. */
  offset: number;
  /** The character itself; U+FFFC (object replacement) for an element. */
  char: string;
  rect: DOMRect;
  /** Leaves no ink at a line end: most spaces (see spacesStay), and a `<br>`. */
  hangs: boolean;
}

/** White space, OGHAM SPACE MARK included, ZERO WIDTH SPACE and the soft hyphen. */
const HANGS = /[\s\u200B\u00AD]/;

const styleOf = (el: Element): CSSStyleDeclaration => el.ownerDocument.defaultView!.getComputedStyle(el);

/** Block-level boxes that hold line boxes of the SAME formatting context. */
function continuesFlow(style: CSSStyleDeclaration): boolean {
  if (style.display === 'inline' || style.display === 'contents') return true;
  const block = style.display === 'block' || style.display === 'list-item';
  return block && style.overflowX === 'visible' && style.overflowY === 'visible';
}

/**
 * css-text-3 §4.1.3: collapsible spaces vanish at a line end and those of
 * `pre-wrap` hang; the ones of `pre` and `break-spaces` do neither
 * (css-overflow/line-clamp/block-ellipsis-031: "room  …" keeps both).
 */
function spacesStay(style: CSSStyleDeclaration): boolean {
  return style.whiteSpaceCollapse === 'break-spaces'
    || (style.whiteSpaceCollapse === 'preserve' && style.textWrapMode === 'nowrap');
}

/** Every unit in the box's flow, in tree order; `stop` ends the walk early. */
export function* inkUnits(box: Element): Generator<InkUnit> {
  const range = box.ownerDocument.createRange();
  if (typeof range.getClientRects !== 'function') return;             // jsdom: no layout, no lines
  for (const child of Array.from(box.childNodes)) {
    if (child.nodeType === Node.TEXT_NODE) {
      const text = child as Text;
      const stay = spacesStay(styleOf(box));
      for (let i = 0; i < text.data.length; i++) {
        range.setStart(text, i);
        range.setEnd(text, i + 1);
        // A collapsed space has no box. The character after a taken soft hyphen
        // reports the hyphen's box first; the last box with a width is its own.
        const rects = Array.from(range.getClientRects());
        const rect = rects.filter((r) => r.width > 0).pop() ?? rects[0];
        if (rect) yield { node: text, offset: i, char: text.data[i], rect, hangs: !stay && HANGS.test(text.data[i]) };
      }
      continue;
    }
    if (child.nodeType !== Node.ELEMENT_NODE) continue;
    const el = child as Element;
    const style = styleOf(el);
    // Out of flow: no line of this context holds it (CSS 2.1 §9.4.2).
    if (style.display === 'none' || style.float !== 'none'
      || style.position === 'absolute' || style.position === 'fixed') continue;
    if (el.localName === 'br' || (style.display.startsWith('inline') && style.display !== 'inline')) {
      const rect = el.getClientRects()[0];
      if (rect) yield { node: el, offset: 0, char: '\uFFFC', rect, hangs: el.localName === 'br' };
    } else if (continuesFlow(style)) {
      yield* inkUnits(el);
    }
    // Anything else is a formatting context of its own: its lines do not count.
  }
}

/**
 * Units grouped into line boxes, at most `limit` of them. A unit starts a new
 * line when its middle lies below everything on the current one, so a raised
 * or smaller letter stays on its line; or when it is in another column.
 */
export function lineBoxes(box: Element, limit: number): InkUnit[][] {
  const lines: InkUnit[][] = [];
  let [bottom, top] = [-Infinity, Infinity];
  for (const unit of inkUnits(box)) {
    const middle = (unit.rect.top + unit.rect.bottom) / 2;
    if (lines.length === 0 || middle >= bottom || middle < top) {
      if (lines.length === limit) return lines;
      lines.push([]);
      [bottom, top] = [unit.rect.bottom, unit.rect.top];
    }
    lines[lines.length - 1].push(unit);
    bottom = Math.max(bottom, unit.rect.bottom);
    top = Math.min(top, unit.rect.top);
  }
  return lines;
}

/** The block box whose line boxes hold `node`; the marker takes its font from there. */
export function blockOf(node: Node, box: Element): HTMLElement {
  let el = node.parentElement!;
  while (el !== box && /^(inline|contents)/.test(styleOf(el).display)) el = el.parentElement!;
  return el as HTMLElement;
}

const textNodes = (root: Node): Text[] => {
  const walker = root.ownerDocument!.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  const out: Text[] = [];
  while (walker.nextNode()) out.push(walker.currentNode as Text);
  return out;
};

/**
 * Where the text of `block` may break: a set of "text node index:offset" keys,
 * each the first character AFTER a soft wrap opportunity. The browser answers
 * it: a copy laid out at zero width breaks at every opportunity it has, with
 * the element's own `white-space`, `word-break` and language rules. The two
 * emergency breaks do not count (css-overflow-4 §5.3: `overflow-wrap` is
 * ignored when hiding back), nor do automatic hyphens (their glyph is unknown).
 */
export function wrapOpportunities(block: HTMLElement): (unit: InkUnit) => boolean {
  const copy = block.cloneNode(true) as HTMLElement;
  // Inherited, so that descendants follow unless they say otherwise.
  const { style } = copy;
  style.cssText += ';position:absolute!important;visibility:hidden!important;width:0!important;min-width:0!important;'
    + 'padding:0!important;text-indent:0!important;text-align:left!important;overflow-wrap:normal!important;'
    + 'hyphens:manual!important;display:block!important;max-height:none!important;height:auto!important;columns:auto!important;';
  if (styleOf(block).wordBreak === 'break-word') style.setProperty('word-break', 'normal', 'important');
  block.parentElement!.insertBefore(copy, block);
  const copies = textNodes(copy);
  const starts = new Set<string>();
  for (const line of lineBoxes(copy, Infinity)) {
    const first = line[0];
    if (first.node.nodeType === Node.TEXT_NODE) starts.add(`${copies.indexOf(first.node as Text)}:${first.offset}`);
  }
  copy.remove();
  const originals = textNodes(block);
  return (unit) => starts.has(`${originals.indexOf(unit.node as Text)}:${unit.offset}`);
}
