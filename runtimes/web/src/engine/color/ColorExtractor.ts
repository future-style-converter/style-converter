// ColorExtractor.ts — folds IR `Color` properties into a ColorConfig.
// Exactly one text-color wins per component; the last Color property overrides.

import { cssWideColor, extractColor } from '../core/types/ColorValue';
import type { ColorConfig, ColorPropertyType } from './ColorConfig';
import { COLOR_PROPERTY_TYPE } from './ColorConfig';

// Minimal IR property shape — keeps this module independent of IRModels.
interface IRPropertyLike { type: string; data: unknown; }

// Predicate used by registry + renderer to gate the migrated dispatch path.
export function isColorProperty(type: string): type is ColorPropertyType {
  return type === COLOR_PROPERTY_TYPE;
}

// Entry point: last write wins, unknown shapes dropped silently.
export function extractTextColor(properties: IRPropertyLike[]): ColorConfig {
  const cfg: ColorConfig = {};                                        // blank accumulator
  for (const p of properties) {                                       // single pass
    if (!isColorProperty(p.type)) continue;                           // skip unrelated types
    // Wave 57: `color` is inherited, so a dropped `initial` would show the parent's colour
    // (css-cascade/initial-color-background-001: a red W). css-cascade-4 §7.1: emit the keyword.
    // Wave 58: the other CSS-wide words too. `unset` on a control has to beat the browser's own
    // `input { color: fieldtext }` (css-ui/accent-color-parent-currentcolor: a black checkbox).
    const wide = cssWideColor(p.data);
    if (wide) {
      cfg.color = wide;
      continue;
    }
    const color = extractColor(p.data);                               // parse IR payload
    if (color.kind === 'unknown') continue;                           // drop unparseable
    cfg.color = color;                                                // record — last wins
  }
  return cfg;
}
