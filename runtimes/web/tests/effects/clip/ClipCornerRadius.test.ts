// ClipCornerRadius.test.ts — corner-distance radii of circle() / ellipse().
// The three documents are the verbatim per-test IR of WPT css-masking/
// clip-path/clip-path-*-corner (colour dropped); the numbers are the
// references' own: a 250px circle, and an ellipse of 247.487 x 125.
import { describe, it, expect } from 'vitest';
import { extractClipPath } from '../../../src/engine/effects/clip/ClipPathExtractor';

const p = (type: string, data: unknown) => ({ type, data });
const box = (w: number, h: number) => [
  p('Width', { type: 'length', px: w }), p('Height', { type: 'length', px: h }),
];
const at = (x: number, y: number) => ({ x: { px: x }, y: { px: y } });
const css = (props: { type: string; data: unknown }[]) => extractClipPath(props).value;

describe('closest-corner / farthest-corner', () => {
  it('resolves the three corpus shapes to their references', () => {
    expect(css([...box(350, 450), p('ClipPath', { type: 'circle', r: 'closest-corner', pos: at(150, 200) })]))
      .toBe('circle(250px at 150px 200px)');
    expect(css([...box(200, 300), p('ClipPath', { type: 'circle', r: 'farthest-corner', pos: at(200, 150) })]))
      .toBe('circle(250px at 200px 150px)');
    expect(css([...box(250, 275), p('ClipPath',
      { type: 'ellipse', rx: 'farthest-corner', ry: 'closest-corner', pos: at(175, 100) })]))
      .toBe('ellipse(247.487px 125px at 175px 100px)');
  });

  it('uses the default centre, percent centres and far-edge offsets', () => {
    // 30/40 half extents → 50 from the centre to every corner.
    expect(css([...box(60, 80), p('ClipPath', { type: 'circle', r: 'closest-corner' })])).toBe('circle(50px)');
    const pct = (v: number) => ({ original: { v, u: 'PERCENT' } });
    expect(css([...box(60, 80), p('ClipPath',
      { type: 'circle', r: 'farthest-corner', pos: { x: pct(50), y: pct(50) } })])).toBe('circle(50px at 50% 50%)');
    // 3px from the right and 4px from the bottom edge: 5 to that corner.
    expect(css([...box(60, 80), p('ClipPath',
      { type: 'circle', r: 'closest-corner', pos: { ...at(3, 4), xEdge: 'right', yEdge: 'bottom' } })]))
      .toBe('circle(5px at right 3px bottom 4px)');
  });

  it('keeps the authored keyword when the border box is not settled in px', () => {
    const shape = p('ClipPath', { type: 'circle', r: 'closest-corner', pos: at(1, 2) });
    const verbatim = 'circle(closest-corner at 1px 2px)';
    expect(css([shape])).toBe(verbatim);                                              // auto size
    expect(css([...box(60, 80), p('PaddingLeft', { px: 5 }), shape])).toBe(verbatim); // padding grows the box
    expect(css([...box(60, 80), p('MaxWidth', { type: 'length', px: 5 }), shape])).toBe(verbatim);
    expect(css([...box(60, 80), p('PaddingLeft', { px: 0 }), shape])).not.toBe(verbatim); // a zero band changes nothing
    // Another reference box: the border-box distance would be wrong.
    expect(css([...box(60, 80), p('ClipPath', { 'geometry-box': 'margin-box', shape: { type: 'circle', r: 'closest-corner' } })]))
      .toBe('circle(closest-corner) margin-box');
  });
});
