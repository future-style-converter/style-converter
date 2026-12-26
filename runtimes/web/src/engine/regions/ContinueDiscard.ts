// ContinueDiscard.ts — wave-56 L7-U6: `continue: discard` on a multi-column
// box (css-overflow-4 §5 "continue"): content from the first OVERFLOW column
// onward is not rendered, later spanners and rows included.
//
// Chromium does not implement the property, so ContinueApplier's pass-through
// has no effect and there is no CSS spelling: which child starts in an
// overflow column is only known after layout. This measures after the fonts are
// ready and again at every new width, and hides those children — what the Compose and SwiftUI
// runtimes' multicol layouts do by not placing them.
//
// Wave 58 L20: text goes too, from its first line in an overflow column on
// (discard-multicol-001), and `block-ellipsis` marks the last line that stays
// (-002). LIMIT, reported with a console.warn: vertical and right-to-left
// multicol boxes are left alone (no carrier to measure against).

import { inkUnits, lineBoxes, type InkUnit } from '../typography/ClampLines';
import { applyCut, findCut } from '../typography/ClampCut';
import { drawnAsLaidOut, placedRef } from '../typography/PlacedAfterLayout';

/** True when [style] is a multicol box asking for `continue: discard`. */
export function needsOverflowDiscard(style: Record<string, unknown>): boolean {
  // The keyword ContinueApplier emitted, plus any property that makes columns.
  return style.continue === 'discard'
    && (style.columnCount !== undefined || style.columnWidth !== undefined || style.columns !== undefined);
}

/**
 * Hide the element children from the first one that begins past the box, then
 * the text. `marker` is the used `block-ellipsis` string, '' for none. Returns
 * the undo: at another width other content is in the overflow columns.
 */
export function discardOverflowColumns(box: HTMLElement, marker = ''): (() => void) | null {
  const computed = box.ownerDocument.defaultView!.getComputedStyle(box);
  // Overflow columns leave through the right edge only in horizontal LTR.
  const mode = computed.writingMode || 'horizontal-tb';
  if (mode !== 'horizontal-tb' || computed.direction === 'rtl') {
    console.warn(`[continue: discard] not simulated for ${mode} ${computed.direction}`);
    return null;
  }
  if (!drawnAsLaidOut(box)) {
    console.warn('[continue: discard] not simulated for a scaled or turned box');
    return null;
  }
  // Right edge of the content box: overflow columns start beyond it (§8 of
  // css-multicol-1: they are added in the inline direction).
  const edge = box.getBoundingClientRect().right
    - (parseFloat(computed.borderRightWidth) || 0)
    - (parseFloat(computed.paddingRight) || 0);
  const children = Array.from(box.children) as HTMLElement[];
  const first = children.findIndex((child) => {
    // Out-of-flow boxes are placed by their insets, not by column flow.
    const position = box.ownerDocument.defaultView!.getComputedStyle(child).position;
    if (position === 'absolute' || position === 'fixed') return false;
    // The FIRST fragment says which column the child begins in.
    const start = child.getClientRects()[0];
    // Half a pixel of slack for sub-pixel column widths.
    return start !== undefined && start.left >= edge - 0.5;
  });
  // "and any subsequent content": every later sibling goes with it.
  const hidden = first < 0 ? [] : children.slice(first).map((child) => ({ child, before: child.style.display }));
  for (const { child } of hidden) child.style.display = 'none';
  const undoText = discardOverflowText(box, edge, marker);
  // Still wider than itself: say so instead of passing it off as done. Only the
  // width is measured; a wide unbreakable child in a visible column does it too.
  if (box.scrollWidth > box.clientWidth) {
    console.warn('[continue: discard] the box still overflows sideways after the pass');
  }
  return () => {
    undoText?.();
    // A display that React has written since stays (the applyCut rule).
    for (const { child, before } of hidden) if (child.style.display === 'none') child.style.display = before;
  };
}

/** Empty the text from the first character that lies in an overflow column; returns the undo, null when none does. */
function discardOverflowText(box: HTMLElement, edge: number, marker: string): (() => void) | null {
  const visible: InkUnit[] = [];
  let overflows = false;
  for (const unit of inkUnits(box)) {
    if (unit.rect.left >= edge - 0.5) { overflows = true; break; }
    visible.push(unit);
  }
  if (!overflows || visible.length === 0) return null;
  // The columns were filled one after another; with less text left, balancing
  // would spread the lines anew, and an automatic height would shrink.
  // The used px of the styles: a rect is a border box, `height` may be a content box.
  const { height } = box.ownerDocument.defaultView!.getComputedStyle(box);
  const saved = [box.style.columnFill, box.style.height];
  const last = visible[visible.length - 1];
  const line = lineBoxes(box, Infinity).find((units) => units.some((u) => u.node === last.node && u.offset === last.offset))!
    .filter((u) => u.rect.left < edge - 0.5);
  const cut = marker ? findCut(line, marker, box, columnRight(box, last.rect.left)) : { keep: line.length, text: '' };
  const undoCut = applyCut(box, line, cut, false);
  box.style.columnFill = 'auto';
  box.style.height = height;
  return () => { undoCut(); [box.style.columnFill, box.style.height] = saved; };
}

/** Right edge of the column that holds `x` (css-multicol-1 §3.4, the used column width). */
function columnRight(box: HTMLElement, x: number): number {
  const style = box.ownerDocument.defaultView!.getComputedStyle(box);
  const px = (v: string) => parseFloat(v) || 0;
  const left = box.getBoundingClientRect().left + px(style.borderLeftWidth) + px(style.paddingLeft);
  const width = box.clientWidth - px(style.paddingLeft) - px(style.paddingRight);
  const gap = style.columnGap === 'normal' ? px(style.fontSize) : px(style.columnGap);
  // `column-width` gives as many columns as fit, `column-count` a maximum.
  const fit = px(style.columnWidth) ? Math.max(1, Math.floor((width + gap) / (px(style.columnWidth) + gap))) : Infinity;
  const column = (width + gap) / Math.min(fit, px(style.columnCount) || Infinity);
  return left + (Math.floor((x - left + 0.5) / column) + 1) * column - gap;
}

/** The marker `block-ellipsis` asks for, from the applier's value: a keyword or a CSS string. */
function markerOf(blockEllipsis: unknown): string {
  if (typeof blockEllipsis !== 'string' || blockEllipsis === 'none') return '';
  return blockEllipsis === 'auto' ? '\u2026' : blockEllipsis.replace(/^(["'])(.*)\1$/, '$2');
}

/** React ref for such a box. */
export function discardOverflowRef(blockEllipsis?: unknown) {
  const marker = markerOf(blockEllipsis);
  return placedRef((box) => discardOverflowColumns(box, marker));
}
