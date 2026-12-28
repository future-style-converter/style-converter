// FontStretchApplier.ts — emits CSS declarations from a FontStretchConfig.
//
// Wave 60: written as declared. It used to be dropped so that web looked like
// the phones, which had no face of another width; but the picture to match is
// Chrome's (css-fonts-4 §2.5), and a family that has a condensed face
// ("Helvetica Neue", "Roboto") is drawn with it there. A family without one,
// such as the harness's Inter, is drawn as before.

import type { CSSProperties } from 'react';
import type { FontStretchConfig } from './FontStretchConfig';

// Output type narrowed to the exactly one CSS key this applier owns.
export type FontStretchStyles = Pick<CSSProperties, 'fontStretch'>;

export function applyFontStretch(config: FontStretchConfig): FontStretchStyles {
  if (config.value === undefined) return {};                        // unset -> empty
  return { fontStretch: config.value } as FontStretchStyles;        // single-key output
}
