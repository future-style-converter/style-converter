// tools/titan/bare-button-bake.mjs — wave 58: a button the author did not style stays a plain button.
//
// The rule of text-field-bake.mjs for a second control. The overlay wrote the browser's own `2px outset` border, padding
// and grey of css-gaps/flex/flex-gap-decorations-023's `<button>` as if the author had asked for them: Chromium then
// gives the native look up, and the native runtimes drew that border around their own button. A value that equals the one
// of a PRISTINE button (in a closed shadow root, out of reach of every page style) says nothing and is not written.
import { BOX, FRAME, bareFieldSuppression } from './text-field-bake.mjs';

/** Outside FRAME and BOX: a button centres and sizes itself on every platform, so its size is written only when declared. */
const SIZE = ['width', 'height'];

/** PAGE FUNCTION (serialised): computed style of a button no page rule reaches. */
function inPageBareButton(names) {
  const host = document.createElement('div');
  document.documentElement.appendChild(host);
  const button = document.createElement('button');
  host.attachShadow({ mode: 'closed' }).appendChild(button);
  const cs = getComputedStyle(button);
  const styles = Object.fromEntries(names.map((n) => [n, cs.getPropertyValue(n)]));
  host.remove();
  return { styles };
}

/** The pristine snapshot, or null for a page without a button. */
export async function readBareButton(page, records) {
  if (!records.some((r) => r.tag === 'button')) return null;
  return page.evaluate(inPageBareButton, [...FRAME, ...BOX]);
}

/** The computed names the overlay must NOT write for this element (empty for everything but an unstyled button). */
export function bareButtonSuppression(tag, styles, props, bare) {
  const same = bareFieldSuppression(tag === 'button', styles, props, bare);
  // The content decides an unsized button, so its used size never equals the empty pristine one.
  if (same.size > 0) for (const name of SIZE) if (props?.[name] === undefined) same.add(name);
  return same;
}
