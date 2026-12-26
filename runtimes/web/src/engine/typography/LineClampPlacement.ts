// LineClampPlacement.ts — the end of the last line of a `line-clamp` box.
//
// Chrome has no `line-clamp`, only the legacy `-webkit-line-clamp`, which cuts
// the last line at any character to make room for its ellipsis, puts the
// ellipsis behind spaces that should hang, and needs `overflow: hidden`, which
// also cuts long words at the side. css-overflow-4 §5.3 hides back to a soft
// wrap opportunity ("into the room…", not "into the room unc…":
// css-overflow/line-clamp/block-ellipsis-001) and clips nothing.
//
// The legacy clamp stays in the styles: it finds the right line and the right
// height, and draws the common case (room for the marker) correctly. This pass
// runs after layout and takes over only when it would be wrong.

import { applyCut, contentRight, findCut, pinHeight } from './ClampCut';
import { blockOf, lineBoxes } from './ClampLines';

export interface ClampRequest {
  lines: number;
  /** The author's own `block-ellipsis` string, or U+2026. */
  marker: string;
  /** The author declared `overflow`: the sides stay cut. */
  authorClips: boolean;
}

interface IRPropertyLike { type: string; data: unknown }

/** The clamp the styles ask for, or null when there is none this pass serves. */
export function clampRequest(style: Record<string, unknown>, properties: IRPropertyLike[]): ClampRequest | null {
  const lines = style.WebkitLineClamp;
  // An author `display` of another kind is written later and switches the legacy clamp off.
  if (typeof lines !== 'number' || lines < 1 || style.display !== '-webkit-box') return null;
  const clamp = properties.filter((p) => p.type === 'LineClamp').pop();
  if (!clamp) return null;                                            // the MaxLines shim: `max-lines` alone draws no marker
  const { ellipsis } = clamp.data as { ellipsis?: { type?: string; value?: string } };
  const custom = ellipsis?.type === 'string' ? ellipsis.value : undefined;
  return { lines, marker: custom ?? '\u2026', authorClips: properties.some((p) => /^Overflow([XY]|Block|Inline)?$/.test(p.type)) };
}

/** Place the marker; returns the undo, or null when the browser's own clamp is right. */
export function placeClamp(box: HTMLElement, request: ClampRequest): (() => void) | null {
  const computed = box.ownerDocument.defaultView!.getComputedStyle(box);
  if (computed.writingMode !== 'horizontal-tb' || computed.direction === 'rtl') {
    console.warn(`[line-clamp] left to the browser in ${computed.writingMode} ${computed.direction}`);
    return null;
  }
  const { height } = box.getBoundingClientRect();                      // what the legacy clamp resolves to
  const saved = box.style.cssText;
  const restore = () => { box.style.cssText = saved; };
  // Lay the whole text out, left aligned, so that every rect can be read.
  box.style.setProperty('display', 'flow-root');
  box.style.setProperty('-webkit-line-clamp', 'none');
  const lines = lineBoxes(box, request.lines + 1);
  if (lines.length <= request.lines) { restore(); return null; }      // nothing overflows
  const probe = lines[request.lines - 1];
  const block = blockOf(probe[0].node, box);
  const align = block.ownerDocument.defaultView!.getComputedStyle(block).textAlign;
  // A right-to-left run is not in reading order from left to right.
  if (probe.some((u) => /[\u0590-\u08FF\uFB1D-\uFDFF\uFE70-\uFEFC]/.test(u.char))) {
    console.warn('[line-clamp] left to the browser: right-to-left text on the last line');
    restore();
    return null;
  }
  const blockStyle = block.style.cssText;
  block.style.setProperty('text-align', 'left', 'important');          // justified gaps would read as text width
  const line = lineBoxes(box, request.lines)[request.lines - 1];
  const cut = findCut(line, request.marker, box);
  const wide = lines.slice(0, request.lines).some((l) => l[l.length - 1].rect.right > contentRight(box) + 0.5);
  block.style.cssText = blockStyle;
  // The browser's marker is right when all ink of the line stays, spaces that
  // hang included, the line starts at the left, and no line sticks out.
  const whole = cut.keep > 0 && line[line.length - 1].rect.right - line[cut.keep - 1].rect.right < 0.5;
  if (whole && request.marker === '\u2026' && !(wide && !request.authorClips)
    && /^(start|left|-webkit-auto|-webkit-left)$/.test(align)) { restore(); return null; }
  // A line that ends at a forced break is not justified (css-text-3 §6.1).
  const end = line[line.length - 1];
  const forced = end.char === '\n' || (end.node as Element).localName === 'br';
  const undoCut = applyCut(box, line, cut, align === 'justify' && !forced);
  pinHeight(box, height);
  if (!request.authorClips) box.style.setProperty('overflow', 'visible');
  return () => { undoCut(); restore(); };
}

/**
 * React ref for a clamped box (React 19: the returned function is the
 * cleanup). A new function per render on purpose: React then undoes and redoes
 * the pass whenever the text or the styles may have changed.
 */
export function lineClampRef(request: ClampRequest) {
  return (box: HTMLElement | null): (() => void) | undefined => {
    if (!box) return undefined;
    let [undo, live, width]: [(() => void) | null, boolean, number] = [null, true, -1];
    const place = () => {
      if (!live) return;
      undo?.();
      undo = placeClamp(box, request);
      width = box.getBoundingClientRect().width;
    };
    // A fallback face would give other line ends (the ContinueDiscard rule).
    const { fonts } = box.ownerDocument;
    if (fonts && fonts.status !== 'loaded') void fonts.ready.then(place);
    else place();
    // Another width means other lines; the pass itself never changes the width.
    const observer = typeof ResizeObserver === 'undefined' ? null : new ResizeObserver(() => {
      if (width >= 0 && Math.abs(box.getBoundingClientRect().width - width) > 0.5) place();
    });
    observer?.observe(box);
    return () => { live = false; observer?.disconnect(); undo?.(); undo = null; };
  };
}
