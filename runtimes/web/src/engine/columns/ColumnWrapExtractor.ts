// ColumnWrapExtractor.ts — folds IR `ColumnWrap` (AUTO | NOWRAP | WRAP) to the CSS keyword.
import { foldLast, keywordOrRaw, type IRPropertyLike } from '../_phase10_shared';
import type { ColumnWrapConfig } from './ColumnWrapConfig';
export function extractColumnWrap(properties: IRPropertyLike[]): ColumnWrapConfig {
  return { value: foldLast(properties, 'ColumnWrap', keywordOrRaw) };        // last declaration wins
}
