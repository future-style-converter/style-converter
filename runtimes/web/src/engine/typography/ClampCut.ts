// ClampCut.ts — ends a line at a soft wrap opportunity, puts the block-overflow
// marker behind it and removes what follows from the picture
// (css-overflow-4 §5.3 `block-ellipsis`, §5.4 `continue`).
//
// The Compose and SwiftUI runtimes apply the same rule to their own text
// layout (GreedyLineBreaker.clampLines): hide back to the last opportunity
// that leaves room for the marker; when none does, the marker stands alone.

import { blockOf, wrapOpportunities, type InkUnit } from './ClampLines';

/** Layout rounding, in CSS px. */
const SLACK = 0.05;

export interface Cut {
  /** Units of the line that stay; 0 = the marker stands alone. */
  keep: number;
  /** The marker, after a visible hyphen when the line is cut at a soft one. */
  text: string;
}

/** Width of `text` in the block's own font (the marker sits in its root inline box). */
export function markerWidth(block: HTMLElement, text: string): number {
  const probe = block.ownerDocument.createElement('span');
  probe.style.cssText = 'position:absolute;visibility:hidden;white-space:pre';
  probe.textContent = text;
  block.appendChild(probe);
  const { width } = probe.getBoundingClientRect();
  probe.remove();
  return width;
}

/**
 * How much of `line` stays beside `marker`. `right` is the content edge of the
 * line; `opportunity(unit)` says whether the text may break before that unit;
 * `width(text)` measures a marker. Pure, so the tests need no layout.
 */
export function fitMarker(
  line: InkUnit[], marker: string, right: number,
  opportunity: (unit: InkUnit) => boolean, width: (text: string) => number,
): Cut {
  for (let end = line.length; end > 0; end--) {
    // The line's own end is where it broke already; before it, ask.
    if (end < line.length && !opportunity(line[end])) continue;
    let keep = end;
    while (keep > 0 && line[keep - 1].hangs) keep--;
    if (keep === 0) break;
    // A soft hyphen taken as the break paints (css-text-3 §5.3); not at the
    // line's natural end, where the browser has drawn it.
    const text = (end < line.length && line[end - 1].char === '\u00AD' ? '\u2010' : '') + marker;
    if (line[keep - 1].rect.right + width(text) <= right + SLACK) return { keep, text };
  }
  return { keep: 0, text: marker };
}

/** Inner right edge of a block's content box. */
export function contentRight(block: HTMLElement): number {
  const style = block.ownerDocument.defaultView!.getComputedStyle(block);
  return block.getBoundingClientRect().right
    - (parseFloat(style.borderRightWidth) || 0) - (parseFloat(style.paddingRight) || 0);
}

/** Give the box the border-box height it had, whatever its text is now. */
export function pinHeight(box: HTMLElement, height: number): void {
  const style = box.ownerDocument.defaultView!.getComputedStyle(box);
  const edges = style.boxSizing === 'border-box' ? 0
    : [style.borderTopWidth, style.borderBottomWidth, style.paddingTop, style.paddingBottom]
      .reduce((sum, v) => sum + (parseFloat(v) || 0), 0);
  box.style.setProperty('height', `${height - edges}px`);
}

/** fitMarker on the live page; `right` is given when the line ends elsewhere, as in a column. */
export function findCut(line: InkUnit[], marker: string, box: HTMLElement, right?: number): Cut {
  const block = blockOf(line[0].node, box);
  return fitMarker(line, marker, right ?? contentRight(block), wrapOpportunities(block), (text) => markerWidth(block, text));
}

/**
 * Write the cut into the page: the text after it emptied, the elements after
 * it hidden, the marker inserted. Returns the undo. Nodes are never moved or
 * removed — they belong to React — and an undo leaves a text alone that
 * someone else has changed since.
 */
export function applyCut(box: HTMLElement, line: InkUnit[], cut: Cut, justified: boolean): () => void {
  const undo: Array<() => void> = [];
  const setText = (node: Text, data: string) => {
    const before = node.data;
    node.data = data;
    undo.push(() => { if (node.data === data) node.data = before; });
  };
  const hide = (el: HTMLElement) => {
    const before = el.style.display;
    el.style.display = 'none';
    undo.push(() => { if (el.style.display === 'none') el.style.display = before; });
  };
  // The first thing that goes: the unit after the kept ones, or whatever follows the last kept.
  const last = cut.keep > 0 ? line[cut.keep - 1] : undefined;
  const from = last ?? line[0];
  const block = blockOf(from.node, box);
  const marker = box.ownerDocument.createElement('span');
  marker.dataset.clampMarker = '';
  marker.textContent = cut.text;
  // Behind the outermost inline box that ENDS here: the marker belongs to the
  // block's root inline box, not to the span the text happens to be in.
  let anchor: Node = from.node;
  if (from.node.nodeType === Node.TEXT_NODE) {
    const text = from.node as Text;
    setText(text, text.data.slice(0, last ? last.offset + 1 : from.offset));
  } else if (!last) hide(from.node as HTMLElement);
  while (anchor.parentNode !== block) anchor = anchor.parentNode!;
  // Everything after the cut in tree order, box edge excluded.
  for (let node: Node = from.node; node !== box; node = node.parentNode!) {
    for (let next = node.nextSibling; next; next = next.nextSibling) {
      if (next.nodeType === Node.TEXT_NODE) setText(next as Text, '');
      else if (next.nodeType === Node.ELEMENT_NODE && !outOfFlow(next as HTMLElement)) hide(next as HTMLElement);
    }
  }
  block.insertBefore(marker, anchor.nextSibling);
  undo.push(() => marker.remove());
  // A marker that stands alone keeps the line: with the word that wrapped gone,
  // it may fit on the line before (css-overflow/line-clamp/block-ellipsis-016).
  if (!last && marker.getBoundingClientRect().bottom <= line[0].rect.top + 1) {
    const br = box.ownerDocument.createElement('br');
    block.insertBefore(br, marker);
    undo.push(() => br.remove());
  }
  if (justified) {
    // A line that wrapped is justified, the last line is not. Something
    // unbreakable and wider than the box keeps this one a wrapped line.
    const next = box.ownerDocument.createElement('span');
    next.style.cssText = 'display:inline-block;width:100%;height:0;vertical-align:top';
    block.insertBefore(next, marker.nextSibling);
    undo.push(() => next.remove());
  }
  return () => { for (const step of undo.reverse()) step(); };
}

/** Out-of-flow boxes are placed by their insets; a clamp point does not remove them. */
function outOfFlow(el: HTMLElement): boolean {
  const { position } = el.ownerDocument.defaultView!.getComputedStyle(el);
  return position === 'absolute' || position === 'fixed';
}
