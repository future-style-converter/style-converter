// TouchActionExtractor.ts — folds IR `TouchAction` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { keywordListCss } from '../core/types/WireObjectCss';
import type { TouchActionConfig } from './TouchActionConfig';
export function extractTouchAction(properties: IRPropertyLike[]): TouchActionConfig {
  return { value: foldLast(properties, 'TouchAction', firstOf(keywordListCss)) };
}
