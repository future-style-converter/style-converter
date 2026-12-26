// PlacedAfterLayout.ts — wave 58 L49: when a pass that reads line boxes may run,
// and how it is undone. For `line-clamp` (LineClampPlacement.ts) and
// `continue: discard` (engine/regions/ContinueDiscard.ts).

/** A transform that only moves: the rects of the page then still add up like its lengths. */
const movesOnly = (transform: string): boolean => {
  if (!transform || transform === 'none') return true;
  const m = /^matrix\(([^)]*)\)$/.exec(transform)?.[1].split(',').map(Number);
  return m !== undefined && [1, 0, 0, 1].every((v, i) => Math.abs(m[i] - v) < 1e-6);
};

/**
 * Do the rects of `box` show it as it was laid out? Rects are drawn (css-transforms-1
 * §3: a transform changes no layout), so under a scale they have other lengths
 * than the styles, and under a turn or a mirror the letters of one line stand
 * below or before each other.
 */
export function drawnAsLaidOut(box: HTMLElement): boolean {
  const view = box.ownerDocument.defaultView!;
  for (let el: Element | null = box; el; el = el.parentElement) {
    const { transform, rotate, scale, offsetPath } = view.getComputedStyle(el);
    // A motion path turns the box along itself (motion-1 §2.5 `offset-rotate`).
    if (!movesOnly(transform) || !/^(none|0deg)?$/.test(rotate ?? '') || !/^(none|1( 1)*)?$/.test(scale ?? '')
      || !/^(none)?$/.test(offsetPath ?? '')) return false;
  }
  // What no computed style says: the viewBox of an <svg> around it. The first
  // fragment, because a box may continue in another column.
  const drawn = box.getClientRects()[0]?.width;
  return drawn === undefined || Math.abs(drawn - box.offsetWidth) <= 1;
}

/**
 * React ref for a box that `place` changes after layout; `place` returns its undo,
 * or null (React 19: the function the ref returns is the cleanup). A new function
 * per render on purpose: React then undoes and redoes the pass whenever the text
 * or the styles may have changed.
 */
export function placedRef(place: (box: HTMLElement) => (() => void) | null) {
  return (box: HTMLElement | null): (() => void) | undefined => {
    if (!box) return undefined;
    let [undo, live, width]: [(() => void) | null, boolean, number] = [null, true, -1];
    const run = () => {
      if (!live) return;
      undo?.();                                                        // never on its own output
      undo = place(box);
      width = box.offsetWidth;
    };
    // A fallback face would give other line ends.
    const { fonts } = box.ownerDocument;
    if (fonts && fonts.status !== 'loaded') void fonts.ready.then(run);
    else run();
    // Another width means other lines; the passes themselves never change the width.
    const observer = typeof ResizeObserver === 'undefined' ? null
      : new ResizeObserver(() => { if (width >= 0 && box.offsetWidth !== width) run(); });
    observer?.observe(box);
    return () => { live = false; observer?.disconnect(); undo?.(); undo = null; };
  };
}
