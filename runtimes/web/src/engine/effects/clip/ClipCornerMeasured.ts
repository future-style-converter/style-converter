// ClipCornerMeasured.ts — wave 58 L20: the corner radii of circle() and
// ellipse() (css-shapes-1 §3.1) on a box whose size only layout knows: with
// padding, borders, min or max, a percentage, or `auto`. The declarations do
// not even say which `box-sizing` the page has. ClipCornerRadius.ts has the
// arithmetic and serves the boxes whose declared px settle it.

import type { IRPropertyLike } from '../_shared';
import { CORNER_KEYWORDS, type ReferenceBox } from './ClipCornerRadius';
import { extractClipPath } from './ClipPathExtractor';

const hasCorner = (value: unknown): value is string =>
  typeof value === 'string' && CORNER_KEYWORDS.some((k) => value.includes(k));

/** True when the emitted clip-path still has a corner keyword (Chrome 155 knows neither). */
export function needsMeasuredCorner(style: Record<string, unknown>): boolean {
  return hasCorner(style.clipPath);
}

/** Used size of the reference box named in the value; computed styles, so no transform is in it. */
function referenceBox(box: HTMLElement, value: string): ReferenceBox | null {
  const style = box.ownerDocument.defaultView!.getComputedStyle(box);
  const sum = (...names: string[]) => names.reduce((n, k) => n + (parseFloat(style.getPropertyValue(k)) || 0), 0);
  const pad = { w: sum('padding-left', 'padding-right'), h: sum('padding-top', 'padding-bottom') };
  const line = { w: sum('border-left-width', 'border-right-width'), h: sum('border-top-width', 'border-bottom-width') };
  const own = { w: parseFloat(style.width), h: parseFloat(style.height) };           // resolved values are used px
  if (Number.isNaN(own.w) || Number.isNaN(own.h)) return null;                       // an inline box: `auto`
  const outer = style.boxSizing === 'border-box';
  const at = (k: 'w' | 'h') => {
    const border = own[k] + (outer ? 0 : pad[k] + line[k]);
    if (/content-box|fill-box/.test(value)) return border - pad[k] - line[k];        // css-masking-1 §5.1
    return /padding-box/.test(value) ? border - line[k] : border;
  };
  return { w: at('w'), h: at('h') };
}

/** React ref (19: returns its cleanup) that writes the px radii, again whenever the box changes size. */
export function clipCornerRef(properties: IRPropertyLike[]): (box: HTMLElement | null) => (() => void) | undefined {
  return (box) => {
    if (!box) return undefined;
    const resolve = () => {
      const authored = extractClipPath(properties).value ?? '';
      const size = /margin-box|view-box/.test(authored) ? null : referenceBox(box, authored);
      const value = size ? extractClipPath(properties, size).value : undefined;
      if (value === undefined || hasCorner(value)) console.warn(`[clip-path] left unclipped: ${authored}`);
      else box.style.clipPath = value;
    };
    resolve();
    if (typeof ResizeObserver === 'undefined') return undefined;
    const observer = new ResizeObserver(resolve);
    observer.observe(box, { box: 'border-box' });
    return () => observer.disconnect();
  };
}
