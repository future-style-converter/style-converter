// CanvasBodyFont.ts — wave 64: the font and the line height of <body> on the box its blocks stand in.
//
// The body-root component is an empty box beside those blocks. Each block brings the inherited values itself, but a line
// between them has only the font of the box around it: an empty line (`<br><br>`) in a page of `line-height: 30px` was 20 px
// high, and words beside a small badge stood on the wrong height (the strut of CSS 2.1 §10.8.1).
import type { CSSProperties } from 'react';
import type { IRDocument } from '@style-converter/web/core/ir/IRModels';
import { buildStyles } from '@style-converter/web/core/renderer/StyleBuilder';

const OF_A_LINE = ['fontFamily', 'fontSize', 'fontWeight', 'fontStyle', 'lineHeight'] as const;

/** A value that means the same one level further in. Every block beside the body-root has its own copy of what it inherits,
 *  and a copy of `1.5em`, `120%` or `bolder` counts from the box around it: it would count twice. A `calc()` of other units means the same there. */
const standsAlone = (v: unknown): boolean => typeof v === 'number' || !/%|[\d.](?:em|lh|ex|ch|cap|ic)\b|^(?:larger|smaller|bolder|lighter)$/i.test(String(v));

/** What `doc`'s body says about its lines; empty when it says nothing. */
export function bodyFontStyle(doc: IRDocument): CSSProperties {
  const body = doc.components.find((c) => c.meta?.role === 'body-root');
  if (!body) return {};
  const own = buildStyles(body.properties) as Record<string, unknown>;
  return Object.fromEntries(OF_A_LINE.filter((k) => own[k] !== undefined && standsAlone(own[k])).map((k) => [k, own[k]]));
}
