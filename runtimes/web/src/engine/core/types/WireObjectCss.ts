// WireObjectCss.ts — CSS text for the typed wire objects that carry a value the
// browser understands as it stands. Before wave 58 the extractors below ran
// them through `keywordOrRaw`, which knows strings, {keyword}, {value} and
// {raw} only, so the declaration was dropped without a word
// (CSS2/css21-errata/s-11-1-1b-002: `caption-side: bottom` drew on top).
// One function per wire shape; each returns undefined for anything else.

import { extractColor } from './ColorValue';
import { extractLength, toCssLength } from './LengthValue';
import { colorToCss } from '../../color/DynamicColorCss';

type Bag = Record<string, unknown>;
const bag = (data: unknown): Bag | undefined =>
  data && typeof data === 'object' && !Array.isArray(data) ? data as Bag : undefined;

/** 'PAN_X' / 'ContextFill' / 'pan-x' → 'pan-x' / 'context-fill' / 'pan-x'. */
const kebab = (s: string): string =>
  (/[a-z]/.test(s) ? s.replace(/([a-z])([A-Z])/g, '$1-$2') : s).replace(/_/g, '-').toLowerCase();

/**
 * A Kotlin `data object`: the tag is the whole value (`{type:'bottom'}`), some
 * written with the full class name (`{type:'app…FillValue.None'}`). Only when
 * `type` is the ONLY key: with a second key the tag names a shape, not a value.
 */
export function tagOnlyKeyword(data: unknown): string | undefined {
  const o = bag(data);
  if (!o || typeof o.type !== 'string' || Object.keys(o).length !== 1) return undefined;
  return kebab(o.type.slice(o.type.lastIndexOf('.') + 1)) || undefined;
}

/** ['PAN_Y','PINCH_ZOOM'] → 'pan-y pinch-zoom' (touch-action, paint-order). */
export function keywordListCss(data: unknown): string | undefined {
  if (!Array.isArray(data) || data.length === 0 || !data.every((d) => typeof d === 'string')) return undefined;
  return data.map(kebab).join(' ');
}

/** Two enum longhands in one bag, the second optional: {x:'CONTAIN',y:null} → 'contain'. */
export function keywordPairCss(first: string, second: string) {
  return (data: unknown): string | undefined => {
    const o = bag(data);
    if (typeof o?.[first] !== 'string') return undefined;
    const tail = o[second];
    return typeof tail === 'string' ? `${kebab(o[first])} ${kebab(tail)}` : kebab(o[first]);
  };
}

/** {type:'url', url[, fallback]} → `url("…")` with an optional paint fallback. */
export function urlCss(data: unknown): string | undefined {
  const o = bag(data);
  if (typeof o?.url !== 'string') return undefined;
  const fallback = o.fallback === undefined || o.fallback === null ? undefined : extractColor(o.fallback);
  // JSON.stringify escapes the quote and the backslash, the two characters CSS needs escaped.
  const url = `url(${JSON.stringify(o.url)})`;
  return fallback && fallback.kind !== 'unknown' ? `${url} ${colorToCss(fallback)}` : url;
}

/** SVG paint: a colour, a paint server, or one of the bare keywords. */
export function paintCss(data: unknown): string | undefined {
  const color = extractColor(data);
  return color.kind !== 'unknown' ? colorToCss(color) : urlCss(data) ?? tagOnlyKeyword(data);
}

/** stroke-dasharray `{list:[…]}` and stroke-dashoffset `{number}` / `{percentage}` / a length. */
export function dashCss(data: unknown): string | undefined {
  if (typeof data === 'number') return String(data);
  const o = bag(data);
  if (!o) return undefined;
  if (Array.isArray(o.list)) {
    const parts = o.list.map(dashCss);
    // One unreadable entry would shift the pattern: drop the declaration whole.
    return parts.length > 0 && parts.every((p) => p !== undefined) ? parts.join(' ') : undefined;
  }
  if (typeof o.number === 'number') return String(o.number);
  if (typeof o.percentage === 'number') return `${o.percentage}%`;
  const len = extractLength(o);
  return len.kind === 'unknown' ? tagOnlyKeyword(o) : toCssLength(len);
}

/** overflow-clip-margin: `<visual-box> || <length>` (css-overflow-4 §3.2). */
export function clipMarginCss(data: unknown): string | undefined {
  const o = bag(data);
  if (!o) return undefined;
  const len = extractLength(o.type === 'box-with-length' ? o.length : o);
  if (len.kind === 'unknown') return tagOnlyKeyword(o);
  return typeof o.box === 'string' ? `${kebab(o.box)} ${toCssLength(len)}` : toCssLength(len);
}

/** scrollbar-color {type:'colors', thumb, track}. */
export function scrollbarColorCss(data: unknown): string | undefined {
  const o = bag(data);
  const [thumb, track] = [extractColor(o?.thumb), extractColor(o?.track)];
  return thumb.kind === 'unknown' || track.kind === 'unknown' ? undefined : `${colorToCss(thumb)} ${colorToCss(track)}`;
}

/** scrollbar-gutter {type:'stable', bothEdges}. */
export function scrollbarGutterCss(data: unknown): string | undefined {
  const o = bag(data);
  return o?.type === 'stable' && o.bothEdges === true ? 'stable both-edges' : tagOnlyKeyword(data);
}

/**
 * container-name {type:'single', name} / {names}; container {name, type} →
 * '<name> / <type>'. The converter leaves an absent name out ({type:'SIZE'}):
 * it must be written as `none`, a bare `size` would be a container NAME.
 */
export function containerCss(data: unknown): string | undefined {
  const o = bag(data);
  if (Array.isArray(o?.names)) return o.names.join(' ') || undefined;
  if (typeof o?.name !== 'string') {
    const size = typeof o?.type === 'string' && /^(SIZE|INLINE_SIZE|NORMAL)$/.test(o.type);
    return size ? `none / ${kebab(o!.type as string)}` : undefined;
  }
  return o.type === 'single' || typeof o.type !== 'string' ? o.name : `${o.name} / ${kebab(o.type)}`;
}

/** cursor {url, fb}: the image, then the keyword CSS requires behind it. */
export function cursorCss(data: unknown): string | undefined {
  const o = bag(data);
  const url = urlCss(data);
  return url && typeof o?.fb === 'string' ? `${url}, ${kebab(o.fb)}` : undefined;
}
