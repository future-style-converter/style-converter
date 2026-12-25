// tools/titan/counter-style-names.mjs — wave 57, lane L9 (U6).
//
// How a `<counter-style-name>` is compared (css-counter-styles-3 §3): an author
// name is a custom-ident and case-sensitive, but the names the spec predefines
// are matched ASCII case-insensitively and lowercased on parsing. Chrome's
// reference for css-counter-styles/counter-style-at-rule/name-case-sensitivity
// shows both halves: `Hiragana` is `hiragana`, `Custom-Style` is not
// `custom-style`. One function, so the marker bake, the `counter()` bake and
// the author table cannot disagree about it.

import { PREDEFINED, BULLET_STYLES } from './counter-style-table.mjs';

/** The §7 names our table has no algorithm for. They still ARE predefined: a
 *  document that uses one must be refused, never read as an undefined name. */
const UNTRANSCRIBED = ['japanese-informal', 'japanese-formal', 'korean-hangul-formal',
  'korean-hanja-informal', 'korean-hanja-formal', 'simp-chinese-informal', 'simp-chinese-formal',
  'trad-chinese-informal', 'trad-chinese-formal', 'cjk-earthly-branch', 'cjk-heavenly-stem',
  'ethiopic-numeric', 'cjk-ideographic'];

/** Every predefined name, lowercase (`none` included: BULLET_STYLES has it). */
const PREDEFINED_NAMES = new Set([...Object.keys(PREDEFINED), ...BULLET_STYLES, ...UNTRANSCRIBED]);

/** True when `name` spells a predefined style, in any letter case. */
export const isPredefinedStyleName = (name) => PREDEFINED_NAMES.has(String(name).toLowerCase());

/** The spelling a style is looked up under: lowercase for a predefined name,
 *  the author's own spelling for every other. */
export const canonicalStyleName = (name) =>
  (isPredefinedStyleName(name) ? String(name).toLowerCase() : String(name));
