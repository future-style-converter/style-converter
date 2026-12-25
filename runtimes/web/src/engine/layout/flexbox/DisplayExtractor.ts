// DisplayExtractor.ts — folds IR `Display` properties into a DisplayConfig.
// Every variant in parsing/css/properties/longhands/layout/**/DisplayPropertyParser.kt
// but one is a single keyword; `kebab()` handles the SHOUTY_SNAKE -> kebab-case
// rewrite and drops unknown shapes (returns undefined) so cascade is safe.

import { DisplayConfig, DISPLAY_PROPERTY_TYPE } from './DisplayConfig';
import { foldLast, kebab, type IRPropertyLike } from '../_shared';

// wave-56 L13 (U4): the one TWO-keyword value (css-display-3 §2.4). An enum name
// cannot hold a space, so its kebab form needs the space put back — the browser
// drops `flow-root-list-item` as invalid and the box loses its BFC and marker.
const TWO_KEYWORD: Record<string, string> = { 'flow-root-list-item': 'flow-root list-item' };

/** One Display wire -> its CSS value. */
function displayValue(data: unknown): string | undefined {
  const keyword = kebab(data);                                      // undefined = unknown shape
  return keyword === undefined ? undefined : TWO_KEYWORD[keyword] ?? keyword;
}

export function extractDisplay(properties: IRPropertyLike[]): DisplayConfig {
  // Last-write-wins cascade — identical to every other engine Extractor.
  return { value: foldLast(properties, DISPLAY_PROPERTY_TYPE, displayValue) };
}
