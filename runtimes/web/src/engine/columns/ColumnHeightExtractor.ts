// ColumnHeightExtractor.ts — folds IR `ColumnHeight` ("auto" or a length object, like ColumnWidth).
import { foldLast, lengthOrKeyword, type IRPropertyLike } from '../_phase10_shared';
import type { ColumnHeightConfig } from './ColumnHeightConfig';
export function extractColumnHeight(properties: IRPropertyLike[]): ColumnHeightConfig {
  return { value: foldLast(properties, 'ColumnHeight', lengthOrKeyword) };   // last declaration wins
}
