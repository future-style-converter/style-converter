// StrokeExtractor.ts — folds IR `Stroke` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { paintCss } from '../core/types/WireObjectCss';
import type { StrokeConfig } from './StrokeConfig';
export function extractStroke(properties: IRPropertyLike[]): StrokeConfig {
  return { value: foldLast(properties, 'Stroke', firstOf(paintCss)) };
}
