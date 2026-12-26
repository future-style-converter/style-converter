// ClipCornerRadius.ts — `closest-corner` / `farthest-corner` radii of circle()
// and ellipse() (css-shapes-1 §3.1) as px, for browsers that lack the keywords.
//
// Chrome 155 answers false to CSS.supports('clip-path',
// 'circle(closest-corner)'), so emitting the keyword leaves the element
// unclipped (WPT css-masking/clip-path/clip-path-circle-closest-corner). When
// the box and the centre are plain px the radius is a plain distance, so it is
// computed here. When they are not (padding, borders, limits, percentages), the
// keyword is emitted as authored and ClipCornerMeasured.ts resolves it from the
// laid-out box — never a guessed radius.

import { extractLength } from '../../core/types/LengthValue';                       // shared length parser
import type { IRPropertyLike } from '../_shared';                                    // {type, data} pair

/** The two keywords this file resolves; ClipPathExtractor passes them through otherwise. */
export const CORNER_KEYWORDS = ['closest-corner', 'farthest-corner'] as const;
const isCorner = (v: unknown): v is string =>
  typeof v === 'string' && (CORNER_KEYWORDS as readonly string[]).includes(v.toLowerCase());

/** Size of the box the shape is drawn in, px. */
export interface ReferenceBox { w: number; h: number }

/** Absolute px of an IR length, or undefined for every other kind. */
function px(raw: unknown): number | undefined {
  const v = extractLength(raw);
  return v.kind === 'exact' ? v.px : undefined;
}

// Properties that make the border box differ from the declared width/height:
// padding and border add to a content-box size, min/max clamp it.
const BOX_MODIFIER = /^(Padding|(Min|Max)(Width|Height|InlineSize|BlockSize)$|Border\w*Width$)/;

/**
 * The element's border box in px, when its own declarations settle it: exact
 * Width and Height and nothing non-zero that would change them.
 */
function definiteBorderBox(properties: IRPropertyLike[]): ReferenceBox | undefined {
  let w: number | undefined;
  let h: number | undefined;
  for (const p of properties) {                                                      // later declarations win
    if (p.type === 'Width') w = px(p.data);
    else if (p.type === 'Height') h = px(p.data);
    else if (BOX_MODIFIER.test(p.type) && px(p.data) !== 0) return undefined;         // size not settled here
  }
  return w === undefined || h === undefined ? undefined : { w, h };
}

/** Centre offset from the near edge on one axis; absent means the 50% default. */
function centre(raw: unknown, edge: unknown, extent: number): number | undefined {
  if (raw === undefined) return extent / 2;
  const v = extractLength(raw);
  const offset = v.kind === 'exact' ? v.px
    : v.kind === 'relative' && v.unit === 'percent' ? (extent * v.value) / 100
    : undefined;                                                                      // em/vw/calc: no metrics here
  if (offset === undefined) return undefined;
  return edge === 'right' || edge === 'bottom' ? extent - offset : offset;            // far-edge anchor
}

/**
 * `shape` with its corner keywords replaced by `{px}` radii, or `shape` itself
 * when it has none or the box / centre is not known in px. `position` is the
 * shape's `at` bag (undefined without one), as ClipPathExtractor reads it;
 * `measured` the reference box once the page is laid out.
 */
export function resolveCornerRadii(
  shape: Record<string, unknown>,
  position: Record<string, unknown> | undefined,
  properties: IRPropertyLike[],
  measured?: ReferenceBox,
): Record<string, unknown> {
  const keys = ['r', 'rx', 'ry'].filter((k) => isCorner(shape[k]));
  if (keys.length === 0) return shape;                                                // the common case
  const box = measured ?? definiteBorderBox(properties);
  if (!box) return shape;
  const cx = centre(position?.x, position?.xEdge, box.w);
  const cy = centre(position?.y, position?.yEdge, box.h);
  if (cx === undefined || cy === undefined) return shape;
  const out = { ...shape };
  for (const k of keys) {
    // Each axis picks its nearer (farther) edge on its own: the four corners
    // are every pairing of the two. An ellipse uses the same distance on both
    // axes (the WPT reference has rx 247.487, the distance itself).
    const pick = (shape[k] as string).toLowerCase() === 'farthest-corner' ? Math.max : Math.min;
    const dx = pick(Math.abs(cx), Math.abs(box.w - cx));
    const dy = pick(Math.abs(cy), Math.abs(box.h - cy));
    out[k] = { px: Math.round(Math.hypot(dx, dy) * 1000) / 1000 };                    // 3 decimals, no float tail
  }
  return out;
}
