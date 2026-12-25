// ColumnWrapApplier.ts — emits { columnWrap }: Chrome lays the rows of columns out itself.
import type { CSSProperties } from 'react';
import type { ColumnWrapConfig } from './ColumnWrapConfig';
export function applyColumnWrap(c: ColumnWrapConfig): CSSProperties {
  // csstype has no key for this Level 2 property yet, hence the cast.
  return c.value === undefined ? {} : { columnWrap: c.value } as CSSProperties;
}
