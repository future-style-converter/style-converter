// LineBreaks.ts — wave 60: when a `br` component is a real <br>, and when it draws nothing but its `clear`.
//
// The page reader gives a `br` a height: 0 when it only ends a line, one line when it leaves an empty one. Behind words a
// real <br> ends that line. Behind a block of text or a row of floats the line is already over, and a real <br> opens one of
// its own (CSS 2.1 §9.2.1.1: inline content between two blocks gets a block box around it): `text<br><br>text`, whose two
// texts are boxes here, stood two empty lines apart, and every row of floats with a `<br clear>` behind it one line too low.
// A break that leaves an empty line is always a real <br>: only the browser knows how high that line is.
import type { IRComponent } from '../core/ir/IRModels';
import type { ComposedNode } from './Composer';
import type { CSSProperties } from 'react';

/** The phrase tags of HTML 4.5 and the inline controls: `display: inline` or `inline-block` in the browser's own sheet. */
const INLINE_TAGS = new Set(['span', 'a', 'b', 'i', 'u', 's', 'q', 'em', 'strong', 'small', 'mark', 'sub', 'sup', 'code',
  'kbd', 'samp', 'var', 'cite', 'dfn', 'abbr', 'time', 'data', 'bdi', 'bdo', 'del', 'ins', 'strike', 'tt', 'big', 'font',
  'acronym', 'label', 'output', 'ruby', 'img', 'input', 'select', 'button', 'textarea', 'meter', 'progress']);

const tagOf = (c: IRComponent) => c.meta?.sourceTag?.toLowerCase() ?? '';

/** The keyword of one property, upper case as the wire has it; undefined when not declared or not a keyword. */
function keyword(c: IRComponent, type: string): string | undefined {
  const data = c.properties.find((p) => p.type === type)?.data;
  return typeof data === 'string' ? data.toUpperCase() : undefined;
}

/** Does the sibling at `index` stand behind inline content in its line? `ownText`: the parent's words come first. */
export function followsInline(siblings: ComposedNode[], index: number, ownText: boolean): boolean {
  for (let i = index - 1; i >= 0; i--) {
    const c = siblings[i].component;
    const display = keyword(c, 'Display');
    // Out of the line, or a break itself: what counts is what stands before it.
    if (tagOf(c) === 'br' || display === 'NONE') continue;
    if ((keyword(c, 'Float') ?? 'NONE') !== 'NONE' || /^(ABSOLUTE|FIXED)$/.test(keyword(c, 'Position') ?? '')) continue;
    return display === undefined ? INLINE_TAGS.has(tagOf(c)) : /^(INLINE|CONTENTS|RUBY)/.test(display);
  }
  return ownText;
}

/** True when this `br` only ends a line that is already over. One with a `display` of its own is always a real <br>. */
export function isSpentBreak(component: IRComponent, behindInline: boolean): boolean {
  if (tagOf(component) !== 'br' || behindInline || component.properties.some((p) => p.type === 'Display')) return false;
  const height = component.properties.find((p) => p.type === 'Height' || p.type === 'BlockSize');
  return (height?.data as { px?: unknown } | undefined)?.px === 0;
}

/** Its look: an empty block that clears floats. No margin or border, which a browser does not draw on a <br> either. A
 *  <span>, because a <div> ends the <p> it stands in when the page comes from a server. */
export function spentBreakStyle(styles: Record<string, unknown>): CSSProperties {
  return { display: 'block', width: 0, height: 0, ...(styles.clear ? { clear: styles.clear as CSSProperties['clear'] } : {}) };
}
