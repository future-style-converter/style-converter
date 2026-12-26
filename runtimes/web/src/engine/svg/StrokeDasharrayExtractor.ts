// StrokeDasharrayExtractor.ts — folds IR `StrokeDasharray` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { dashCss } from '../core/types/WireObjectCss';
import type { StrokeDasharrayConfig } from './StrokeDasharrayConfig';
export function extractStrokeDasharray(properties: IRPropertyLike[]): StrokeDasharrayConfig {
  return { value: foldLast(properties, 'StrokeDasharray', firstOf(dashCss)) };
}
