// The eight css-borders-4 corner-shape longhands, on the wire golden all runtimes share.
import { describe, it, expect } from 'vitest';
import golden from '../../../../../schema/conformance/fixtures/v2/corner-shapes.json';
import { applyBordersPhase5 } from '../../../src/engine/borders/_dispatch';
import { cssPropertyName } from '../../../src/core/renderer/CssText';
import { CORNER_SHAPE_KEYS } from '../../../src/engine/borders/radius/CornerShapesConfig';
import { migratedProperties } from '../../../src/engine/PropertyRegistry';

const shapes = (properties: { type: string; data: unknown }[]) =>
  Object.fromEntries(Object.entries(applyBordersPhase5(properties)).filter(([k]) => k.startsWith('corner')));

describe('corner shapes', () => {
  it('are claimed by the registry and spelled as the browser knows them', () => {
    for (const [type, key] of Object.entries(CORNER_SHAPE_KEYS)) {
      expect(migratedProperties.has(type)).toBe(true);
      expect(cssPropertyName(key)).toMatch(/^corner-(top|bottom|start|end)-(left|right|start|end)-shape$/);
    }
  });

  it('the golden keeps each corner its own shape', () => {
    expect(golden.components.map((c) => shapes(c.properties as { type: string; data: unknown }[]))).toEqual([
      { cornerTopLeftShape: 'scoop', cornerTopRightShape: 'scoop', cornerBottomRightShape: 'scoop', cornerBottomLeftShape: 'scoop' },
      { cornerTopLeftShape: 'notch', cornerTopRightShape: 'superellipse(-1.5)', cornerBottomRightShape: 'square', cornerBottomLeftShape: 'bevel' },
      { cornerStartStartShape: 'squircle', cornerEndEndShape: 'superellipse(0.5)' },
    ]);
  });

  it('an unknown shape sets nothing', () => {
    expect(shapes([{ type: 'CornerTopLeftShape', data: 'WOBBLE' }, { type: 'CornerTopRightShape', data: { a: 1 } }])).toEqual({});
  });
});
