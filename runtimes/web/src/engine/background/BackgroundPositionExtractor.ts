// BackgroundPositionExtractor.ts — collects BackgroundPositionX + Y IR
// properties into one config.  Shapes observed in fixtures:
//   { type: 'keyword', value: 'LEFT'|'RIGHT'|'TOP'|'BOTTOM'|'CENTER' }
//   { type: 'percentage', percentage: N }
//   { type: 'length', px: N }
// Plus the SHORTHAND wire: the `background` shorthand emits a single
// `BackgroundPosition` whose data is a tagged PositionValue LIST — pinned
// against live converter output of `background: red url(…) right bottom`:
//   [{ "type": "two-value", "x": { "type": "right" }, "y": { "type": "bottom" } }]
// (EdgeValue keywords are encoded AS the discriminator tag, unlike the
// longhand's { type:'keyword', value:'…' } shape — see converter
// irmodels/properties/background/BackgroundPositionProperty.kt).

import { extractLength, isWholeVarExpression, toCssLength } from '../core/types/LengthValue';
import { rawMath, splitAtBlanks } from '../core/types/RawMath';
import type {
  BackgroundPositionConfig,
  BackgroundPositionPropertyType,
} from './BackgroundPositionConfig';
import {
  BACKGROUND_POSITION,
  BACKGROUND_POSITION_X,
  BACKGROUND_POSITION_Y,
  BACKGROUND_POSITION_BLOCK,
  BACKGROUND_POSITION_INLINE,
} from './BackgroundPositionConfig';

// Minimal IR property shape.
interface IRPropertyLike { type: string; data: unknown; }

// Registry predicate — matches either physical or logical axis.
export function isBackgroundPositionProperty(
  type: string,
): type is BackgroundPositionPropertyType {
  return type === BACKGROUND_POSITION           // combined shorthand product
      || type === BACKGROUND_POSITION_X
      || type === BACKGROUND_POSITION_Y
      || type === BACKGROUND_POSITION_BLOCK
      || type === BACKGROUND_POSITION_INLINE;
}

// A length in any unit, or a math function; null for everything else.
function lengthCss(data: unknown): string | null {
  const v = extractLength(data);
  return v.kind === 'exact' || v.kind === 'relative' || v.kind === 'calc' ? toCssLength(v) : null;
}

// `right 10px`: {type:'edge-offset', edge:'RIGHT'|'BOTTOM', offset:{px}} — an offset inwards from the far edge, the
// same shape in both wires. Written as calc(), which every property that takes one axis alone accepts too.
function parseEdgeOffset(obj: Record<string, unknown>): string | null {
  const offset = lengthCss(obj.offset);                               // `1em` and `calc(…)` as well as px
  if (offset === null) return null;
  const far = obj.edge === 'RIGHT' || obj.edge === 'BOTTOM';
  return far ? `calc(100% - ${offset})` : offset;
}

// A whole position with a math function or var() in it, as the author wrote it: one, two or four parts.
function applyRaw(text: string, cfg: BackgroundPositionConfig): void {
  const p = splitAtBlanks(text);
  const vertical = (s: string) => /^(?:top|bottom)$/i.test(s);
  // `var(--pos)` alone may hold both axes, which this config cannot say.
  if (p.length === 1 && isWholeVarExpression(p[0])) console.warn(`[background-position] no reading for '${text}'`);
  else if (p.length === 1) { cfg.x = p[0]; cfg.y = 'center'; }
  else if (p.length === 2) [cfg.x, cfg.y] = vertical(p[0]) ? [p[1], p[0]] : p;
  // `right calc(1em + 2px) top 3px`: an edge and its offset together are one axis.
  else if (p.length === 4) {
    const [a, b] = [`${p[0]} ${p[1]}`, `${p[2]} ${p[3]}`];
    [cfg.x, cfg.y] = vertical(p[0]) ? [b, a] : [a, b];
  } else console.warn(`[background-position] no reading for '${text}'`);
}

// Convert one shorthand-wire EdgeValue into a per-axis CSS token, or null on
// unknown shapes.  The tag itself IS the keyword for edge/center variants
// (kotlinx @SerialName encodes `data object Left` as {"type":"left"}), while
// length/percentage carry a payload field mirroring the longhand primitives.
function parseEdge(edge: unknown): string | null {
  if (edge === null || typeof edge !== 'object') return null;         // wire is always an object
  const obj = edge as Record<string, unknown>;
  switch (obj.type) {
    case 'left': case 'right':                                        // horizontal edge keywords…
    case 'top': case 'bottom':                                        // …vertical edge keywords…
    case 'center':                                                    // …and the shared centre keyword
      return obj.type;                                                // tag doubles as the CSS token
    case 'length':                                                    // IRLength, any unit or a math function
      return lengthCss(obj);                                          // e.g. {type:'length',px:10} → '10px'
    case 'percentage':                                                // IRPercentage payload
      return typeof obj.percentage === 'number' ? `${obj.percentage}%` : null; // e.g. 25 → '25%'
    case 'edge-offset':                                               // `right 10px`
      return parseEdgeOffset(obj);
    default:
      return null;                                                    // unknown variant → caller drops axis
  }
}

// Fold the shorthand PositionValue list into the config.  One entry is the
// place of every layer (x/y); of several, each belongs to the image at its
// index (css-backgrounds-3 §2.1), and one that cannot be read is the initial 0%.
function applyShorthandList(data: unknown, cfg: BackgroundPositionConfig): void {
  if (!Array.isArray(data) || data.length === 0) return;              // wire is a non-empty array
  delete cfg.layers;                                                  // an earlier list is replaced
  if (data.length > 1) {
    cfg.layers = data.map((entry) => {
      const one: BackgroundPositionConfig = {};
      applyEntry(entry, one);
      return { x: one.x ?? '0%', y: one.y ?? '0%' };
    });
  }
  applyEntry(data[0], cfg);
}

function applyEntry(entry: unknown, cfg: BackgroundPositionConfig): void {
  const first = entry as Record<string, unknown> | null;
  if (first === null || typeof first !== 'object') return;            // defensive: entries are objects
  switch (first.type) {
    case 'center':                                                    // one-value `center` — both axes centred
      cfg.x = 'center'; cfg.y = 'center';                             // CSS: `center` ≡ `center center`
      break;
    case 'two-value': {                                               // explicit x + y pair (the common case)
      const x = parseEdge(first.x);                                   // horizontal component
      const y = parseEdge(first.y);                                   // vertical component
      if (x !== null) cfg.x = x;                                      // only overwrite on a parsed value…
      if (y !== null) cfg.y = y;                                      // …so unknown axes keep prior state
      break;
    }
    case 'keyword': {                                                 // one-value keyword, e.g. `left` / `top`
      const kw = typeof first.keyword === 'string' ? first.keyword.toLowerCase() : null;
      if (kw === null) break;                                         // malformed payload → drop
      // CSS one-value rule (css-backgrounds-3 §2.6): the missing axis is
      // `center`; top/bottom name the vertical axis, everything else horizontal.
      if (kw === 'top' || kw === 'bottom') { cfg.x = 'center'; cfg.y = kw; }
      else { cfg.x = kw; cfg.y = 'center'; }
      break;
    }
    default: {
      const text = rawMath(first);                                    // math or var(): the browser resolves it
      if (text !== undefined) applyRaw(text, cfg);
      break;                                                          // any other raw text has no reading
    }
  }
}

// One axis as the author wrote it. `bottom calc(1em)` beside a plain value of the other axis would be a position of
// three parts, which is no position (css-backgrounds-3 §2.6): the edge goes into calc(), as for a typed offset.
function rawAxis(text: string | undefined): string | undefined {
  const [edge, offset, more] = splitAtBlanks(text ?? '');
  if (offset === undefined || more !== undefined || !/^(?:left|right|top|bottom)$/i.test(edge)) return text;
  return /^(?:right|bottom)$/i.test(edge) ? `calc(100% - ${offset})` : offset;
}

// Parse a single axis payload into a CSS token, or null on unknown shapes.
function parseAxis(data: unknown): string | null {
  if (data === null || data === undefined) return null;               // missing
  if (typeof data === 'string') return data.toLowerCase();            // defensive bare string
  if (typeof data === 'number') return `${data}%`;                    // bare number -> percentage
  if (typeof data !== 'object') return null;                          // other primitives rejected
  const obj = data as Record<string, unknown>;
  if (obj.type === 'keyword' && typeof obj.value === 'string') {      // LEFT/RIGHT/TOP/BOTTOM/CENTER
    return obj.value.toLowerCase();                                   // CSS expects lowercase keywords
  }
  if (obj.type === 'percentage' && typeof obj.percentage === 'number') {
    return `${obj.percentage}%`;                                      // explicit percentage payload
  }
  if (obj.type === 'percentage' && typeof obj.value === 'number') {
    return `${obj.value}%`;                                           // alternate 'value' key
  }
  if (obj.type === 'edge-offset') return parseEdgeOffset(obj);        // `right 10px`
  return lengthCss(obj) ?? rawAxis(rawMath(obj)) ?? null;             // {px}, {original:{v,u}}, {expr}, raw math
}

// Entry point — last X/Y write wins (CSS cascade).
export function extractBackgroundPosition(
  properties: IRPropertyLike[],
): BackgroundPositionConfig {
  const cfg: BackgroundPositionConfig = {};                           // blank accumulator
  for (const p of properties) {
    if (!isBackgroundPositionProperty(p.type)) continue;              // filter
    if (p.type === BACKGROUND_POSITION) {                             // shorthand tagged-list wire
      applyShorthandList(p.data, cfg);                                // folds both axes at once
      continue;                                                       // handled — skip axis parse
    }
    const token = parseAxis(p.data);                                  // parse one axis
    if (token === null) continue;                                     // unknown shape -> drop
    // Logical → physical fold: block→Y, inline→X (LTR horizontal mode).
    if (p.type === BACKGROUND_POSITION_X || p.type === BACKGROUND_POSITION_INLINE) cfg.x = token;
    else cfg.y = token;
    // An axis declared after a list holds for every layer.
    const side = p.type === BACKGROUND_POSITION_X || p.type === BACKGROUND_POSITION_INLINE ? 'x' : 'y';
    cfg.layers?.forEach((layer) => { layer[side] = token; });
  }
  return cfg;
}
