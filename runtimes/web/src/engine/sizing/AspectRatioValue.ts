// AspectRatioValue.ts — typed shape + extractor for the CSS `aspect-ratio`
// property.  The IR emits three distinct shapes (confirmed against the
// sizing/aspect-ratio.json fixture after running the Kotlin converter):
//   "auto"                                              -> { isAuto: true,  ratio: 0 }
//   { ratio:{w,h},          normalizedRatio: w/h }      -> { isAuto: false, ratio: w/h }
//   { ratio:{value:N},      normalizedRatio: N }        -> { isAuto: false, ratio: N }
//   { ratio:{auto,w,h},     normalizedRatio: w/h }      -> { isAuto: false, ratio: w/h }
// The last form is `aspect-ratio: auto 16/9` (css-sizing-4 §5.1): a replaced
// element uses its natural ratio and only falls back to 16/9 without one, so
// the `auto` keyword has to survive to the browser.

import { mathExpression } from '../core/types/RawMath';

// Output consumed by the SizeApplier to emit `aspectRatio: '<ratio>'` inline.
export interface AspectRatioValue {
  // 0 when isAuto is true (sentinel); width / height otherwise.
  ratio: number;
  // Set when the IR emitted the bare string "auto" (no explicit ratio).
  isAuto: boolean;
  // Set (true) only for `auto <ratio>`; absent otherwise. The applier must
  // re-emit the keyword or an <img> loses its natural ratio.
  autoFallback?: true;
  // `calc(1 + 1) / 1` as written, when there is math in it: the browser works it out.
  text?: string;
}

// Pure extractor — returns null for anything we don't recognise so the caller
// can simply skip emitting an aspectRatio style.  Never throws.
export function extractAspectRatio(data: unknown): AspectRatioValue | null {
  // Shape #1 — bare string "auto".
  if (data === 'auto') return { ratio: 0, isAuto: true };
  // Everything else must be an object envelope.
  if (typeof data !== 'object' || data === null) return null;
  // Cast once so subsequent field accesses stay readable.
  const d = data as Record<string, unknown>;
  // `auto && <ratio>` carries the keyword as ratio.auto; spread it onto
  // whichever concrete branch below produces the number.
  const keep = (d.ratio as { auto?: unknown } | undefined)?.auto === true
    ? { autoFallback: true as const }
    : {};
  // Preferred path — Kotlin already did the division for us, so trust it.
  if (typeof d.normalizedRatio === 'number') {
    return { ratio: d.normalizedRatio, isAuto: false, ...keep };
  }
  // Fallback path — compute from the nested { w, h } pair if present.
  const r = d.ratio as Record<string, unknown> | undefined;
  if (r && typeof r === 'object') {
    // w/h pair takes precedence over the single-number `value` form.
    if (typeof r.w === 'number' && typeof r.h === 'number' && r.h !== 0) {
      return { ratio: (r.w as number) / (r.h as number), isAuto: false, ...keep };
    }
    // Single numeric ratio (e.g. `aspect-ratio: 1.5`).
    if (typeof r.value === 'number') {
      return { ratio: r.value, isAuto: false };
    }
  }
  const text = mathExpression(data);
  if (text !== undefined) return { ratio: 0, isAuto: false, text };
  // Unrecognised shape — caller should not emit anything.
  return null;
}
