// MeasuredPasses.ts — wave 58 L20: the features the browser lacks and that need
// the laid-out page: `continue: discard` on multicol, the end of a `line-clamp`
// box, `overflow: hidden` on a table with a caption. An element has one `ref`, so the choice is made here.

import { discardOverflowRef, needsOverflowDiscard } from '../engine/regions/ContinueDiscard';
import { captionClipRef, needsCaptionClip } from '../engine/table/TableCaptionClip';
import { clampRequest, lineClampRef } from '../engine/typography/LineClampPlacement';
import type { IRProperty } from '../core/ir/IRModels';

/** `{ ref }` for a box that needs a pass, `{}` for every other one (no prop appears). */
export function measuredPassProps(
  style: Record<string, unknown>, properties: IRProperty[], elementName: string,
): { ref?: (box: HTMLElement | null) => void | (() => void) } {
  if (needsOverflowDiscard(style)) return { ref: discardOverflowRef(style.blockEllipsis) };
  if (needsCaptionClip(style, elementName)) return { ref: captionClipRef };
  const clamp = clampRequest(style, properties);
  return clamp ? { ref: lineClampRef(clamp) } : {};
}
