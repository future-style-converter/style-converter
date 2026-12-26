// FillExtractor.ts — folds IR `Fill` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { paintCss } from '../core/types/WireObjectCss';
import type { FillConfig } from './FillConfig';
export function extractFill(properties: IRPropertyLike[]): FillConfig {
  return { value: foldLast(properties, 'Fill', firstOf(paintCss)) };
}
