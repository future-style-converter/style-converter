// CornerShapesApplier.ts — CornerShapesConfig → inline CSS. The browser draws the shapes itself.

import type { CSSProperties } from 'react';
import { CORNER_SHAPE_KEYS, type CornerShapeLonghand, type CornerShapesConfig } from './CornerShapesConfig';

export function applyCornerShapes(config: CornerShapesConfig): Partial<CSSProperties> {
  const out: Record<string, string> = {};
  for (const [type, css] of Object.entries(config)) out[CORNER_SHAPE_KEYS[type as CornerShapeLonghand]] = css;
  // csstype has no corner-shape keys yet, hence the cast.
  return out as Partial<CSSProperties>;
}
