/**
 * TextStyles — wave 58: the bold and the slanted words of a sentence
 * (`meta.textStyles`, schema/spec/04-metadata-fields.md).
 *
 * The extractor folds a bare `<strong>` or `<em>` into the sentence around it
 * and lists what the browser's own style sheet gave it. The inline <span>s
 * built here put it back: `font-weight: bolder` counts from the element's
 * weight in the browser itself (css-fonts-4 §2.2.1), so nothing is resolved.
 */

import { createElement } from 'react';
import type { ReactNode } from 'react';
import type { IRTextStyle } from '../core/ir/IRModels';

/** text[from, to) with its styled words in spans; `styles` are in text order. */
export function styledText(text: string, styles: IRTextStyle[], from: number, to: number): ReactNode[] {
  const out: ReactNode[] = [];
  let at = from;
  styles.forEach((s, i) => {
    // A decorating box may cut a styled word in two; each part gets a span.
    const start = Math.max(s.start, at);
    const end = Math.min(s.end, to);
    if (end <= start) return;
    if (start > at) out.push(text.slice(at, start));
    const style = {
      ...(s.fontWeight === 'bolder' ? { fontWeight: 'bolder' } : {}),
      ...(s.fontStyle === 'italic' ? { fontStyle: 'italic' } : {}),
    };
    out.push(createElement('span', { key: `style-${i}-${start}`, 'data-text-style': '', style }, text.slice(start, end)));
    at = end;
  });
  if (at < to) out.push(text.slice(at, to));
  return out;
}
