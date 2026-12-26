// ListStyleImageExtractor.ts — folds IR `ListStyleImage` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { urlCss } from '../core/types/WireObjectCss';
import type { ListStyleImageConfig } from './ListStyleImageConfig';
export function extractListStyleImage(properties: IRPropertyLike[]): ListStyleImageConfig {
  return { value: foldLast(properties, 'ListStyleImage', firstOf(urlCss)) };
}
