// A size the converter cannot turn into pixels reaches the browser as the author wrote it (schema/spec/02-values.md,
// "Math functions"): em and the like as value and unit, calc()/min()/clamp() as {expr} or in a property's own raw form.
// The payloads are the converter's output for the CSS in the first column.
import { describe, expect, it } from 'vitest';
import { buildStyles } from '../../src/core/renderer/StyleBuilder';
import { extractLength as legacyLength } from '../../src/core/types/ValueExtractors';
import { rawMath, rawMathLength, splitAtBlanks } from '../../src/engine/core/types/RawMath';

const CALC = 'calc(1em + 2px)';
const EXPR = { expr: CALC };
const EM = { original: { v: 1.5, u: 'EM' } };
const RAW = { type: 'raw', value: CALC };
const RAW2 = { type: 'raw', value: `${CALC} 3em` };

const table: Array<[css: string, type: string, data: unknown, key: string, want: string]> = [
  ['background-size: 1.5em 1.5em', 'BackgroundSize', [{ w: EM, h: EM }], 'backgroundSize', '1.5em 1.5em'],
  ['background-size: calc() auto', 'BackgroundSize', [{ w: EXPR }], 'backgroundSize', CALC],
  ['background-position-x: 1.5em', 'BackgroundPositionX', { type: 'length', ...EM }, 'backgroundPositionX', '1.5em'],
  ['background-position-x: calc()', 'BackgroundPositionX', RAW, 'backgroundPositionX', CALC],
  ['background-position-x: right 1.5em', 'BackgroundPositionX', { type: 'edge-offset', edge: 'RIGHT', offset: EM }, 'backgroundPositionX', 'calc(100% - 1.5em)'],
  ['background: calc() 3em', 'BackgroundPosition', [RAW2], 'backgroundPosition', `${CALC} 3em`],
  ['background: top calc()', 'BackgroundPosition', [{ type: 'raw', value: `top ${CALC}` }], 'backgroundPosition', `${CALC} top`],
  ['background: top 1px right calc()', 'BackgroundPosition', [{ type: 'raw', value: `top 1px right ${CALC}` }], 'backgroundPosition', `right ${CALC} top 1px`],
  ['border-top-width: calc()', 'BorderTopWidth', EXPR, 'borderTopWidth', CALC],
  ['border-top-width: 1lh', 'BorderTopWidth', { px: 0, original: { original: { v: 1, u: 'LH' } } }, 'borderTopWidth', '1lh'],
  ['border-top-width: 1.5em, size known', 'BorderTopWidth', { px: 24, original: EM }, 'borderTopWidth', '24px'],
  ['border-end-end-radius: calc()', 'BorderEndEndRadius', { raw: CALC }, 'borderEndEndRadius', CALC],
  ['border-end-end-radius: calc() 3em', 'BorderEndEndRadius', { raw: `${CALC} 3em` }, 'borderEndEndRadius', `${CALC} calc(3em)`],
  ['row-gap: calc()', 'RowGap', RAW, 'rowGap', CALC],
  ['column-gap: calc()', 'ColumnGap', RAW, 'columnGap', CALC],
  ['letter-spacing: calc()', 'LetterSpacing', { px: 0, original: { type: 'length', ...EXPR } }, 'letterSpacing', CALC],
  ['word-spacing: calc()', 'WordSpacing', { px: 0, original: { type: 'length', ...EXPR } }, 'wordSpacing', CALC],
  ['mask-size: calc() 3em', 'MaskSize', { width: RAW2, height: RAW2 }, 'maskSize', `${CALC} 3em`],
  ['mask-position-x: calc()', 'MaskPositionX', { type: 'length', ...EXPR }, 'maskPositionX', CALC],
  ['mask-border-width: 1.5em', 'MaskBorderWidth', { type: 'length', ...EM }, 'maskBorderWidth', '1.5em'],
  ['mask-border-width: calc() 3em', 'MaskBorderWidth', RAW2, 'maskBorderWidth', `${CALC} 3em`],
  ['mask-border-outset: calc()', 'MaskBorderOutset', RAW, 'maskBorderOutset', CALC],
  ['transform-origin: calc() 3em', 'TransformOrigin', `${CALC} 3em`, 'transformOrigin', `${CALC} 3em`],
  ['filter: blur(calc())', 'Filter', { raw: `blur(${CALC})` }, 'filter', `blur(${CALC})`],
  ['clip-path: circle(calc())', 'ClipPath', { type: 'circle', ...EXPR }, 'clipPath', `circle(${CALC})`],
  ['offset-distance: calc()', 'OffsetDistance', RAW, 'offsetDistance', CALC],
  ['offset-anchor: calc() 3em', 'OffsetAnchor', RAW2, 'offsetAnchor', `${CALC} 3em`],
  ['offset-position: calc() 3em', 'OffsetPosition', RAW2, 'offsetPosition', `${CALC} 3em`],
];

// css-cascade-4 §7: a CSS-wide keyword reaches the browser, in every form the converter writes it.
const wide: Array<[css: string, type: string, data: unknown, key: string, want: string]> = [
  ['block-size: inherit', 'BlockSize', 'inherit', 'blockSize', 'inherit'],
  ['height: inherit', 'Generic', { propertyName: 'height', rawValue: 'inherit', _unmapped: true }, 'height', 'inherit'],
  ['max-block-size: unset', 'Generic', { propertyName: 'max-block-size', rawValue: 'unset', _unmapped: true }, 'maxBlockSize', 'unset'],
  ['box-sizing: inherit', 'Generic', { propertyName: 'box-sizing', rawValue: 'inherit', _unmapped: true }, 'boxSizing', 'inherit'],
  ['border-top-left-radius: inherit', 'Generic', { propertyName: 'border-top-left-radius', rawValue: 'inherit', _unmapped: true }, 'borderTopLeftRadius', 'inherit'],
  ['padding-top: inherit', 'PaddingTop', 'inherit', 'paddingTop', 'inherit'],
  ['margin-top: initial', 'MarginTop', { expr: 'initial' }, 'marginTop', 'initial'],
  ['top: inherit', 'Top', { expr: 'inherit' }, 'top', 'inherit'],
  ['border-top-width: inherit', 'BorderTopWidth', { px: 3, original: 'inherit' }, 'borderTopWidth', 'inherit'],
  ['background-image: inherit', 'BackgroundImage', ['inherit'], 'backgroundImage', 'inherit'],
  ['max-width: 2rex', 'MaxWidth', { type: 'length', original: { v: 2, u: 'REX' } }, 'maxWidth', '2rex'],
  ['row-gap: -webkit-calc()', 'RowGap', { type: 'raw', value: `-webkit-${CALC}` }, 'rowGap', `calc(-webkit-${CALC})`],
];

describe('a CSS-wide keyword and the root units', () => {
  it.each(wide)('%s', (_css, type, data, key, want) => {
    expect(buildStyles([{ type, data }] as never)).toMatchObject({ [key]: want });
  });
  it('a keyword of another property is still no size', () =>
    expect(buildStyles([{ type: 'BlockSize', data: 'stretchy' }] as never)).toEqual({}));
});

// css-backgrounds-3 §2.6: a position has one, two or four parts; three (`calc(100% - 10px) bottom calc(1em)`) is none.
describe('background-position with one typed axis and one raw edge', () => {
  const edge = (e: string, px: number) => ({ type: 'edge-offset', edge: e, offset: { px } });
  const raw = (value: string) => ({ type: 'raw', value });
  it.each([
    ['right 10px bottom calc(1em)', edge('RIGHT', 10), raw('bottom calc(1em)'), 'calc(100% - 10px) calc(100% - calc(1em))'],
    ['right calc(1em) bottom 2px', raw('right calc(1em)'), edge('BOTTOM', 2), 'calc(100% - calc(1em)) calc(100% - 2px)'],
    ['right 10% bottom calc(1em)', { type: 'percentage', percentage: 90 }, raw('bottom calc(1em)'), '90% calc(100% - calc(1em))'],
    ['left calc(1em) top 2px', raw('left calc(1em)'), { type: 'length', px: 2 }, 'calc(1em) 2px'],
  ])('%s', (_css, x, y, want) => {
    const out = buildStyles([{ type: 'BackgroundPositionX', data: x }, { type: 'BackgroundPositionY', data: y }] as never);
    expect(out.backgroundPosition).toBe(want);
  });
});

describe('a background-image list kept as text', () => {
  const image = (raw: string) => buildStyles([{ type: 'BackgroundImage', data: [{ raw }] }] as never).backgroundImage;
  it('may begin with a picture', () => {
    expect(image('url(a.png), linear-gradient(red, blue calc(100% - 22px))')).toBe('url("a.png"), linear-gradient(red, blue calc(100% - 22px))');
    expect(image(`URL( 'b c.png' ), linear-gradient(red, blue calc(1em))`)).toBe('url("b c.png"), linear-gradient(red, blue calc(1em))');
    // A pattern with two open runs of spaces needed 2.5 s for 2,000 spaces; 20,000 would outlast the time limit of a test.
    expect(image(`url(${' '.repeat(20_000)}x)y, linear-gradient(red, blue calc(1em))`)).toBeUndefined();
    expect(image(`none, url("data:image/png;base64,AA=="), radial-gradient(red, blue ${CALC})`))
      .toBe(`none, url("data:image/png;base64,AA=="), radial-gradient(red, blue ${CALC})`);
  });
  it('is refused when one layer has no reading', () => expect(image(`url(a.png), what(${CALC})`)).toBeUndefined());
});

describe('a size in em or calc() reaches the browser', () => {
  it.each(table)('%s', (_css, type, data, key, want) => {
    expect(buildStyles([{ type, data }] as never)).toMatchObject({ [key]: want });
  });

  it('a gradient stop and a gradient centre', () => {
    const color = { srgb: { r: 0, g: 0, b: 0 }, original: 'black' };
    const layer = { type: 'radial-gradient', shape: 'circle', pos: { x: EXPR, y: EM }, stops: [{ color, position: 40, positionLength: EXPR }] };
    const css = (buildStyles([{ type: 'MaskImage', data: [layer] }] as never) as { maskImage: string }).maskImage;
    expect(css).toContain(`at ${CALC} 1.5em`);
    expect(css).toMatch(/\) calc\(1em \+ 2px\)\)$/);
  });

  it('raw text without a function stays out', () => {
    expect(rawMath({ type: 'raw', value: 'spagetti 3px' })).toBeUndefined();
    expect(rawMath({ type: 'raw', value: 'minmax(1px, 1fr)' })).toBeUndefined();
    expect(rawMathLength(RAW2)).toBeUndefined();
    expect(buildStyles([{ type: 'RowGap', data: { type: 'raw', value: 'spagetti' } }] as never)).toEqual({});
  });

  it('blanks inside a function do not split', () =>
    expect(splitAtBlanks('calc(1em + (2px * 3))  3em')).toEqual(['calc(1em + (2px * 3))', '3em']));

  it('the older reader of the layout helpers', () => {
    expect(legacyLength(EXPR)).toBe(CALC);
    expect(legacyLength(RAW)).toBe(CALC);
  });
});
