// OverscrollBehaviorExtractor.ts — folds IR `OverscrollBehavior` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { keywordPairCss } from '../core/types/WireObjectCss';
import type { OverscrollBehaviorConfig } from './OverscrollBehaviorConfig';
export function extractOverscrollBehavior(properties: IRPropertyLike[]): OverscrollBehaviorConfig {
  return { value: foldLast(properties, 'OverscrollBehavior', firstOf(keywordPairCss('x', 'y'))) };
}
