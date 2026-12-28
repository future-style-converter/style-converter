// tools/titan/dark-scheme.mjs — the system colours of an element with `color-scheme: dark` (wave 60).
//
// WHY. `background: Canvas; color: CanvasText` means white and black in a light scheme and #121212 and white in a dark one
// (css-color-adjust-1 §2.2, css-color-4 §6.2). The scheme is inherited and the wire has no list of system colours, so the
// box went out without a colour. Here the keyword gives way to the colour Chrome uses. A light element is left as it is.
// The capture asks for a light page (`prefers-color-scheme: light`), so `light dark` means light.

const DARK = {
  canvas: 'rgb(18, 18, 18)', canvastext: 'rgb(255, 255, 255)', field: 'rgb(59, 59, 59)', fieldtext: 'rgb(255, 255, 255)',
  buttonface: 'rgb(107, 107, 107)', buttontext: 'rgb(255, 255, 255)', buttonborder: 'rgb(255, 255, 255)',
  linktext: 'rgb(158, 158, 255)', visitedtext: 'rgb(208, 173, 240)',
};
const WORD = new RegExp(`(?<![\\w-])(?:${Object.keys(DARK).join('|')})(?![\\w-])`, 'gi');
const COLOURED = /colou?r|background|border|outline|shadow|fill|stroke|text-decoration/;

const isDark = (scheme) => /\bdark\b/i.test(scheme) && !/\blight\b/i.test(scheme);

/**
 * @param {Object} props the element's declarations, changed in place
 * @param {Array<() => {props: Object}>} above its ancestors, nearest first
 * @param {boolean} asked does the page name a colour scheme at all?
 */
export function settleDarkColours(props, above, asked) {
  if (!asked) return;
  const named = Object.entries(props).filter(([name, value]) => COLOURED.test(name) && !/url\(/i.test(value) && String(value).search(WORD) >= 0);
  if (!named.length) return;
  let scheme = props['color-scheme'];
  for (let i = 0; (scheme === undefined || /^(?:inherit|unset)$/i.test(scheme)) && i < above.length; i += 1) scheme = above[i]().props['color-scheme'];
  if (!isDark(scheme ?? '')) return;
  for (const [name, value] of named) props[name] = String(value).replace(WORD, (w) => DARK[w.toLowerCase()]);
}
