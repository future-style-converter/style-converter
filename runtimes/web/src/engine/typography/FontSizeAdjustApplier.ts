// FontSizeAdjustApplier.ts — emits CSS declarations from a FontSizeAdjustConfig.
// Web is the privileged platform for typography: native CSS `fontSizeAdjust`
// handles every variant we parse.  This file only formats and returns.

import type { CSSProperties } from 'react';
import type { FontSizeAdjustConfig } from './FontSizeAdjustConfig';

// Output type narrowed to the exactly one CSS key this applier owns.
export type FontSizeAdjustStyles = Pick<CSSProperties, 'fontSizeAdjust'>;

export function applyFontSizeAdjust(config: FontSizeAdjustConfig): FontSizeAdjustStyles {
  if (config.value === undefined) return {};                        // unset -> empty
  // As a string: React writes a bare number as a length ("0.7px"), and the browser refuses that.
  return { fontSizeAdjust: String(config.value) } as FontSizeAdjustStyles;                 // single-key output
}
