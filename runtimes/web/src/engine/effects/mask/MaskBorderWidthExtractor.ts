// MaskBorderWidthExtractor.ts — IR variant shapes -> CSS token.
import { extractLength, toCssLength } from '../../core/types/LengthValue';
import { rawMath } from '../../core/types/RawMath';
import { foldLast, type IRPropertyLike } from '../_shared';
import type { MaskBorderWidthConfig } from './MaskBorderWidthConfig';
import { MASK_BORDER_WIDTH_PROPERTY_TYPE } from './MaskBorderWidthConfig';

function parseOne(data: unknown): string | undefined {
  if (!data || typeof data !== 'object') return undefined;                            // require wrapper
  const o = data as Record<string, unknown>;
  switch (o.type) {
    case 'auto':   return 'auto';                                                     // keyword
    case 'length': {                                                                  // px, any other unit, calc()
      const v = extractLength(o);
      return v.kind === 'unknown' ? undefined : toCssLength(v);
    }
    case 'raw':    return rawMath(o);                                                 // several values with calc()
    case 'number': return typeof o.value === 'number' ? String(o.value) : undefined;  // unitless multiplier
    case 'multi':  return `${o.top} ${o.right} ${o.bottom} ${o.left}`;                // already CSS strings
    default:        return undefined;
  }
}

export function extractMaskBorderWidth(properties: IRPropertyLike[]): MaskBorderWidthConfig {
  return { value: foldLast(properties, MASK_BORDER_WIDTH_PROPERTY_TYPE, parseOne) };
}
