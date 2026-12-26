// PaintOrderExtractor.ts — folds IR `PaintOrder` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { keywordListCss } from '../core/types/WireObjectCss';
import type { PaintOrderConfig } from './PaintOrderConfig';
export function extractPaintOrder(properties: IRPropertyLike[]): PaintOrderConfig {
  return { value: foldLast(properties, 'PaintOrder', firstOf(keywordListCss)) };
}
