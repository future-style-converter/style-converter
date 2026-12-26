// ScrollbarColorExtractor.ts — folds IR `ScrollbarColor` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { scrollbarColorCss } from '../core/types/WireObjectCss';
import type { ScrollbarColorConfig } from './ScrollbarColorConfig';
export function extractScrollbarColor(properties: IRPropertyLike[]): ScrollbarColorConfig {
  return { value: foldLast(properties, 'ScrollbarColor', firstOf(scrollbarColorCss)) };
}
