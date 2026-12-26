// CornerShapesConfig.ts — the eight css-borders-4 `corner-*-shape` longhands, one record.
// They share one grammar and one wire form, so they share one triplet.

/** IR type → React style key. */
export const CORNER_SHAPE_KEYS = {
  CornerTopLeftShape: 'cornerTopLeftShape',
  CornerTopRightShape: 'cornerTopRightShape',
  CornerBottomRightShape: 'cornerBottomRightShape',
  CornerBottomLeftShape: 'cornerBottomLeftShape',
  CornerStartStartShape: 'cornerStartStartShape',
  CornerStartEndShape: 'cornerStartEndShape',
  CornerEndEndShape: 'cornerEndEndShape',
  CornerEndStartShape: 'cornerEndStartShape',
} as const;

export type CornerShapeLonghand = keyof typeof CORNER_SHAPE_KEYS;

/** Each declared corner's `<corner-shape-value>`, already in CSS spelling. */
export type CornerShapesConfig = Partial<Record<CornerShapeLonghand, string>>;
