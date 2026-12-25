// ColumnHeightApplier.ts — emits { columnHeight }: Chrome lays the rows of columns out itself.
import type { CSSProperties } from 'react';
import type { ColumnHeightConfig } from './ColumnHeightConfig';
export function applyColumnHeight(c: ColumnHeightConfig): CSSProperties {
  // csstype has no key for this Level 2 property yet, hence the cast.
  return c.value === undefined ? {} : { columnHeight: c.value } as CSSProperties;
}
