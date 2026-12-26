// StrokeDashoffsetExtractor.ts — folds IR `StrokeDashoffset` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { dashCss } from '../core/types/WireObjectCss';
import type { StrokeDashoffsetConfig } from './StrokeDashoffsetConfig';
export function extractStrokeDashoffset(properties: IRPropertyLike[]): StrokeDashoffsetConfig {
  return { value: foldLast(properties, 'StrokeDashoffset', firstOf(dashCss)) };
}
