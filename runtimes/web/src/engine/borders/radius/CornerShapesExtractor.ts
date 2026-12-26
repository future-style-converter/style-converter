// CornerShapesExtractor.ts — `Corner*Shape` IR properties → CornerShapesConfig.
// Wire (CornerShapeValue.kt): an UPPERCASE keyword, or a bare number for `superellipse(<number>)`.

import { CORNER_SHAPE_KEYS, type CornerShapeLonghand, type CornerShapesConfig } from './CornerShapesConfig';

interface IRPropertyLike { type: string; data: unknown; }

const TYPES = new Set(Object.keys(CORNER_SHAPE_KEYS));
const KEYWORDS = new Set(['round', 'scoop', 'bevel', 'notch', 'square', 'squircle']);

/** One wire value in CSS spelling; undefined for a shape this runtime does not know. */
function shapeToCss(data: unknown): string | undefined {
  if (typeof data === 'number') return `superellipse(${data})`;
  const keyword = typeof data === 'string' ? data.toLowerCase() : '';
  return KEYWORDS.has(keyword) ? keyword : undefined;
}

export function extractCornerShapes(properties: IRPropertyLike[]): CornerShapesConfig {
  const cfg: CornerShapesConfig = {};
  for (const p of properties) {
    if (!TYPES.has(p.type)) continue;
    const css = shapeToCss(p.data);
    if (css) cfg[p.type as CornerShapeLonghand] = css;   // the last recognised declaration wins
  }
  return cfg;
}
