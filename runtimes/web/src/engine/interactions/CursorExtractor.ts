// CursorExtractor.ts — folds IR `Cursor` values; the object shape is read in WireObjectCss.ts.
import { firstOf, foldLast, type IRPropertyLike } from '../_phase10_shared';
import { cursorCss } from '../core/types/WireObjectCss';
import type { CursorConfig } from './CursorConfig';
export function extractCursor(properties: IRPropertyLike[]): CursorConfig {
  return { value: foldLast(properties, 'Cursor', firstOf(cursorCss)) };
}
