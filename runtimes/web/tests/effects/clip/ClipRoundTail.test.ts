// ClipRoundTail.test.ts — the `round …` tail of inset() / rect() / xywh() when
// it has several radii (wire field `roundCorners`). First case: the per-test IR
// of WPT css-masking/clip-path/clip-path-inset-round-rendering, whose corners
// were lost before the field existed.
import { describe, it, expect } from 'vitest';
import { extractClipPath } from '../../../src/engine/effects/clip/ClipPathExtractor';

const pct = (v: number) => ({ original: { v, u: 'PERCENT' } });
const px = (v: number) => ({ px: v });
const css = (data: unknown) => extractClipPath([{ type: 'ClipPath', data }]).value;

describe('multi-value round', () => {
  it('re-emits the corpus value', () => {
    const side = pct(11.2923);
    expect(css({ type: 'inset', t: side, r: side, b: side, l: side,
      roundCorners: { h: [pct(50), pct(50), px(0), px(0)] } }))
      .toBe('inset(11.2923% 11.2923% 11.2923% 11.2923% round 50% 50% 0px 0px)');
  });
  it('writes the vertical set after a slash, on every shape', () => {
    const roundCorners = { h: [px(10), px(20), px(10), px(20)], v: [px(5), px(6), px(5), px(6)] };
    const tail = 'round 10px 20px 10px 20px / 5px 6px 5px 6px';
    expect(css({ type: 'xywh', x: px(1), y: px(2), w: px(30), h: px(40), roundCorners }))
      .toBe(`xywh(1px 2px 30px 40px ${tail})`);
    expect(css({ type: 'rect', t: px(1), r: px(30), b: px(40), l: px(2), roundCorners }))
      .toBe(`rect(1px 30px 40px 2px ${tail})`);
  });
  it('leaves the one-value form alone', () => {
    expect(css({ type: 'xywh', x: px(1), y: px(2), w: px(3), h: px(4), round: px(5) }))
      .toBe('xywh(1px 2px 3px 4px round 5px)');
  });
});
