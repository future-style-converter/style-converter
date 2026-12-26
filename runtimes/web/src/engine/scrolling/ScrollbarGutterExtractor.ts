// ScrollbarGutterExtractor.ts — folds IR `ScrollbarGutter` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { scrollbarGutterCss } from '../core/types/WireObjectCss';
import type { ScrollbarGutterConfig } from './ScrollbarGutterConfig';
export function extractScrollbarGutter(properties: IRPropertyLike[]): ScrollbarGutterConfig {
  return { value: foldLast(properties, 'ScrollbarGutter', firstOf(scrollbarGutterCss)) };
}
