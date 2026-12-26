// OverflowClipMarginExtractor.ts — folds IR `OverflowClipMargin` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { clipMarginCss } from '../core/types/WireObjectCss';
import type { OverflowClipMarginConfig } from './OverflowClipMarginConfig';
export function extractOverflowClipMargin(properties: IRPropertyLike[]): OverflowClipMarginConfig {
  return { value: foldLast(properties, 'OverflowClipMargin', firstOf(clipMarginCss)) };
}
