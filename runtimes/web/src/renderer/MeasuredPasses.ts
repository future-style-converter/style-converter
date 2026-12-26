// MeasuredPasses.ts — wave 58 L20: the features the browser lacks and that need
// the laid-out page: `continue: discard` on multicol, the end of a `line-clamp`
// box, corner radii in `clip-path`, an inherited `currentColor` on a 3D border,
// `overflow: hidden` on a table with a caption.
// An element has one `ref`, so they meet here.

import { threeDColorRef } from '../engine/borders/ThreeDCurrentColor';
import { clipCornerRef, needsMeasuredCorner } from '../engine/effects/clip/ClipCornerMeasured';
import { discardOverflowRef, needsOverflowDiscard } from '../engine/regions/ContinueDiscard';
import { captionClipRef, needsCaptionClip } from '../engine/table/TableCaptionClip';
import { clampRequest, lineClampRef } from '../engine/typography/LineClampPlacement';
import type { IRProperty } from '../core/ir/IRModels';

/** A React ref callback; the function it may return is its cleanup (React 19). */
type Pass = (box: HTMLElement | null) => void | (() => void);

/** `{ ref }` for a box that needs a pass, `{}` for every other one (no prop appears). */
export function measuredPassProps(style: Record<string, unknown>, properties: IRProperty[], elementName: string): { ref?: Pass } {
  const passes: Pass[] = [];
  // Discarding decides the lines, so a clamp on the same box would fight it.
  const clamp = needsOverflowDiscard(style) ? null : clampRequest(style, properties);
  if (needsOverflowDiscard(style)) passes.push(discardOverflowRef(style.blockEllipsis));
  if (clamp) passes.push(lineClampRef(clamp));
  if (needsMeasuredCorner(style)) passes.push(clipCornerRef(properties));
  if (needsCaptionClip(style, elementName)) passes.push(captionClipRef);
  const border = threeDColorRef(style);
  if (border) passes.push(border);
  if (passes.length < 2) return passes.length ? { ref: passes[0] } : {};
  return {
    ref: (box) => {
      const undo = passes.map((pass) => pass(box));
      return () => { for (const step of undo) step?.(); };
    },
  };
}
