// ColorExtractor.ts — folds IR `Color` properties into a ColorConfig.
// Exactly one text-color wins per component; the last Color property overrides.

import { extractColor } from '../core/types/ColorValue';
import type { ColorConfig, ColorPropertyType } from './ColorConfig';
import { COLOR_PROPERTY_TYPE } from './ColorConfig';

// Minimal IR property shape — keeps this module independent of IRModels.
interface IRPropertyLike { type: string; data: unknown; }

// Predicate used by registry + renderer to gate the migrated dispatch path.
export function isColorProperty(type: string): type is ColorPropertyType {
  return type === COLOR_PROPERTY_TYPE;
}

// `initial` as the wire carries it: {original: 'initial'}, with no srgb.
function isInitial(data: unknown): boolean {
  const original = (data as { original?: unknown } | null)?.original;
  return typeof original === 'string' && original.toLowerCase() === 'initial';
}

// Entry point: last write wins, unknown shapes dropped silently.
export function extractTextColor(properties: IRPropertyLike[]): ColorConfig {
  const cfg: ColorConfig = {};                                        // blank accumulator
  for (const p of properties) {                                       // single pass
    if (!isColorProperty(p.type)) continue;                           // skip unrelated types
    // Wave 57: `color` is inherited, so a dropped `initial` would show the parent's colour
    // (css-cascade/initial-color-background-001: a red W). css-cascade-4 §7.1: emit the keyword.
    if (isInitial(p.data)) {
      cfg.color = { kind: 'dynamic', dynamicKind: 'initial', raw: 'initial' };
      continue;
    }
    const color = extractColor(p.data);                               // parse IR payload
    if (color.kind === 'unknown') continue;                           // drop unparseable
    cfg.color = color;                                                // record — last wins
  }
  return cfg;
}
