/**
 * DecorationRanges — wave 57 (lane L3): `meta.decorations` entries that cover
 * only PART of the run's text.
 *
 * The extractor flattens `the quick <u>brown</u> fox` to one text and lists
 * the line it lost. DecorationSpans wrapped that line around the whole text,
 * so the sentence was underlined from end to end (css-text-decor/
 * text-decoration-inset-001). An entry now says where its decorating box
 * starts and ends (schema/spec/04-metadata-fields.md); this module cuts the
 * text there and rebuilds the source's nesting, one inline <span> per box.
 */

import { createElement } from 'react';
import type { CSSProperties, ReactNode } from 'react';
import type { IRDecoration } from '../core/ir/IRModels';

/** The entry a span is built from, with its range made explicit. */
interface Box { entry: IRDecoration; start: number; end: number; key: number }

/** Builds one wrapper; DecorationSpans owns the CSS an entry turns into. */
export type WrapBox = (entry: IRDecoration, key: number, content: ReactNode) => ReactNode;

/** True when any entry covers less than the whole run. */
export function hasDecorationRanges(decorations: IRDecoration[] | null | undefined): boolean {
  // The producer writes `start` and `end` together (schema dependentRequired).
  return Array.isArray(decorations) && decorations.some((d) => d?.start != null && d?.end != null);
}

/**
 * The declarations an entry owns itself. `offset`, `thickness` and `style` are
 * absent when the element's own values hold; `runStyle` supplies those.
 */
export function boxModifierStyle(
  entry: IRDecoration,
  runStyle?: { textDecorationStyle?: unknown; textDecorationThickness?: unknown },
): CSSProperties {
  // An untyped bag: `text-decoration-inset` is newer than React's CSS types.
  const style: Record<string, unknown> = {};
  const lineStyle = entry.style ?? runStyle?.textDecorationStyle;
  if (lineStyle !== undefined && lineStyle !== null) style.textDecorationStyle = lineStyle;
  const thickness = entry.thickness ?? runStyle?.textDecorationThickness;
  if (thickness !== undefined && thickness !== null) style.textDecorationThickness = thickness;
  // Inherited (css-text-decor-4 §2.8), so no fallback is needed: without an
  // entry value the span already has the element's.
  if (entry.offset != null) style.textUnderlineOffset = entry.offset;
  // css-text-decor-4 §2.6. A browser that does not know the property drops
  // the declaration, which is what it does with the source page too.
  if (entry.inset != null) style.textDecorationInset = entry.inset;
  return style as CSSProperties;
}

/**
 * Cut `text` at the box edges. Entries come in document order of the source's
 * open tags, so a box is followed by the boxes inside it; siblings start at or
 * after its end. `leaf` builds a stretch of text (its offsets, end exclusive);
 * the default is the bare characters.
 */
export function decoratedText(
  text: string, decorations: IRDecoration[], wrap: WrapBox,
  leaf: (from: number, to: number) => ReactNode[] = (from, to) => [text.slice(from, to)],
): ReactNode {
  const boxes = decorations.map((entry, key) => ({
    entry,
    key,
    // No range = the whole run. Offsets past the text are cut, not trusted.
    start: Math.min(entry?.start ?? 0, text.length),
    end: Math.min(entry?.end ?? text.length, text.length),
  }));
  return pieces(leaf, 0, text.length, boxes, wrap);
}

/** The content of the text's [from, to), with `boxes` built into it. */
function pieces(leaf: (from: number, to: number) => ReactNode[], from: number, to: number, boxes: Box[], wrap: WrapBox): ReactNode[] {
  const out: ReactNode[] = [];
  let at = from;
  let rest = boxes;
  while (rest.length > 0) {
    const [box, ...others] = rest;
    const start = Math.max(box.start, at);
    const end = Math.min(box.end, to);
    // Boxes nested in this one; an equal range nests too (one element that
    // declares two lines).
    const inner = others.filter((b) => b.start >= box.start && b.end <= box.end);
    rest = others.filter((b) => !inner.includes(b));
    // A box that covers no text has nothing to draw a line under.
    if (end <= start) continue;
    if (start > at) out.push(...leaf(at, start));
    out.push(wrap(box.entry, box.key, pieces(leaf, start, end, inner, wrap)));
    at = end;
  }
  if (at < to) out.push(...leaf(at, to));
  return out;
}

/** Same as [createElement] with an array child spread, so that the pieces are
 *  positional children and need no React keys of their own. */
export function decorationBox(line: string, key: number, style: CSSProperties, content: ReactNode): ReactNode {
  // `data-decoration` marks the synthetic box for tooling and tests.
  const props = { key: `decor-${key}`, 'data-decoration': line, style };
  return Array.isArray(content) ? createElement('span', props, ...content) : createElement('span', props, content);
}
