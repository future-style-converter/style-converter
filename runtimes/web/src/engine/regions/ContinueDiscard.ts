// ContinueDiscard.ts — wave-56 L7-U6: `continue: discard` on a multi-column
// box (css-overflow-4 §5 "continue"): content from the first OVERFLOW column
// onward is not rendered, later spanners and rows included.
//
// Chromium does not implement the property, so ContinueApplier's pass-through
// has no effect and there is no CSS spelling: which child starts in an
// overflow column is only known after layout. This measures once, after the
// fonts are ready, and hides those children — what the Compose and SwiftUI
// runtimes' multicol layouts do by not placing them.
//
// LIMITS, all reported with a console.warn: only ELEMENT children can be
// hidden, so bare text lines in an overflow column stay painted
// (discard-multicol-001, -002, -004); a child that STARTS inside the box and
// runs on into an overflow column is kept whole (hiding it would lose visible
// content); vertical and right-to-left multicol boxes are left alone (no
// carrier to measure against).

/** True when [style] is a multicol box asking for `continue: discard`. */
export function needsOverflowDiscard(style: Record<string, unknown>): boolean {
  // The keyword ContinueApplier emitted, plus any property that makes columns.
  return style.continue === 'discard'
    && (style.columnCount !== undefined || style.columnWidth !== undefined || style.columns !== undefined);
}

/** Hide the element children from the first one that begins past the box. */
export function discardOverflowColumns(box: HTMLElement): void {
  const computed = box.ownerDocument.defaultView!.getComputedStyle(box);
  // Overflow columns leave through the right edge only in horizontal LTR.
  const mode = computed.writingMode || 'horizontal-tb';
  if (mode !== 'horizontal-tb' || computed.direction === 'rtl') {
    console.warn(`[continue: discard] not simulated for ${mode} ${computed.direction}`);
    return;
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
  if (first >= 0) for (const child of children.slice(first)) child.style.display = 'none';
  // Still wider than itself: say so instead of passing it off as done. Only the
  // width is measured, so the causes in LIMITS are named as possible ones; a
  // wide unbreakable child in a visible column would overflow the same way.
  if (box.scrollWidth > box.clientWidth) {
    console.warn('[continue: discard] the box still overflows sideways after the pass: '
      + 'text lines or a straddling child may remain in an overflow column');
  }
}

/** React ref callback for such a box; module-level so it runs once per mount. */
export function discardOverflowRef(box: HTMLElement | null): void {
  // React passes null on unmount — nothing to undo on a removed element.
  if (!box) return;
  // Line breaking with a fallback face could move a child across the edge.
  const fonts = box.ownerDocument.fonts;
  if (fonts && fonts.status !== 'loaded') void fonts.ready.then(() => discardOverflowColumns(box));
  else discardOverflowColumns(box);
}
