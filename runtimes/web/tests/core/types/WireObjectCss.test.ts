// Wave 58 lane L20 U1 — typed wire objects the web runtime used to drop. Every
// `data` below is copied from a converted document (the test named beside it)
// or from the converter's output for the fixture suites.
import { describe, expect, it } from 'vitest';
import { buildStyles } from '../../../src/core/renderer/StyleBuilder';

const css = (type: string, data: unknown) => buildStyles([{ type, data }] as never);
const red = { srgb: { r: 1, g: 0, b: 0 }, original: 'red' };

describe('wire objects of the WPT corpus reach the browser', () => {
  it.each([
    ['CaptionSide', { type: 'bottom' }, { captionSide: 'bottom' }],                              // CSS2/css21-errata/s-11-1-1b-002
    ['OverflowClipMargin', { type: 'length', px: 40 }, { overflowClipMargin: '40px' }],          // css-view-transitions/inline-child-with-filter
    ['Color', { original: 'unset' }, { color: 'unset' }],                                        // css-ui/accent-color-parent-currentcolor
    ['BorderTopColor', { original: 'inherit' }, { borderTopColor: 'inherit' }],                  // CSS2/cascade/inherit-computed-001
    ['MaxHeight', { type: 'fit-content', maxSize: null }, { maxHeight: 'fit-content' }],         // css-position/position-absolute-fit-content
    ['GridTemplateColumns', [{ repeat: 'auto-fill', tracks: [{ px: 90 }] }],
      { gridTemplateColumns: 'repeat(auto-fill, 90px)' }],                                       // css-values/calc-size/calc-size-grid-repeat
    ['GridTemplateRows', 'auto', { gridTemplateRows: 'auto' }],                                  // css-contain/contain-inline-size-grid-stretches-auto-rows
    ['ScrollSnapType', { axis: 'BOTH', strictness: 'MANDATORY' }, { scrollSnapType: 'both mandatory' }],
  ])('%s %j', (type, data, want) => {
    expect(css(type, data)).toEqual(want);
  });
});

describe('wire objects of the fixture suites', () => {
  it.each([
    ['OverflowClipMargin', { type: 'box-with-length', box: 'content-box', length: { px: 8 } }, 'content-box 8px'],
    ['OverflowClipMargin', { type: 'padding-box' }, 'padding-box'],
    ['PointerEvents', { type: 'visible-painted' }, 'visible-painted'],
    ['TouchAction', ['PAN_Y', 'PINCH_ZOOM'], 'pan-y pinch-zoom'],
    ['OverscrollBehavior', { x: 'CONTAIN', y: 'NONE' }, 'contain none'],
    ['ScrollSnapAlign', { block: 'START', inline: null }, 'start'],
    ['ScrollbarColor', { type: 'colors', thumb: red, track: red }, 'rgba(255, 0, 0, 1) rgba(255, 0, 0, 1)'],
    ['ScrollbarGutter', { type: 'stable', bothEdges: true }, 'stable both-edges'],
    ['ScrollbarGutter', { type: 'stable' }, 'stable'],
    ['ListStyleImage', { type: 'url', url: 'bullet.png' }, 'url("bullet.png")'],
    ['Fill', { type: 'app.irmodels.properties.svg.FillProperty.FillValue.None' }, 'none'],
    ['Fill', { type: 'app.irmodels.properties.svg.FillProperty.FillValue.ContextStroke' }, 'context-stroke'],
    ['Fill', { type: 'app.irmodels.properties.svg.FillProperty.FillValue.UrlReference', url: '#g', fallback: red },
      'url("#g") rgba(255, 0, 0, 1)'],
    ['Stroke', { type: 'app.irmodels.properties.svg.StrokeProperty.StrokeValue.ColorValue', ...red }, 'rgba(255, 0, 0, 1)'],
    ['StrokeDasharray', { type: 'app.irmodels.properties.svg.StrokeDasharrayProperty.DasharrayValue.Lengths',
      list: [{ px: 8 }, { px: 4 }] }, '8px 4px'],
    ['StrokeDasharray', { type: 'x.Numbers', list: [4, 2] }, '4 2'],
    ['StrokeDashoffset', { type: 'x.PercentageValue', percentage: 25 }, '25%'],
    ['PaintOrder', ['STROKE', 'FILL'], 'stroke fill'],
    ['ContainerName', { type: 'multiple', names: ['sidebar', 'card'] }, 'sidebar card'],
    ['Container', { name: 'myContainer', type: 'SIZE' }, 'myContainer / size'],
    // `container: none / size`: the name is left out of the wire, and `size` alone would be read as one.
    ['Container', { type: 'SIZE' }, 'none / size'],
    ['Container', { type: 'INLINE_SIZE' }, 'none / inline-size'],
    ['Container', { type: 'NORMAL' }, 'none / normal'],
    ['ContainerName', { type: 'none' }, 'none'],
    ['Cursor', { url: 'arrow.png', fb: 'pointer' }, 'url("arrow.png"), pointer'],
    ['GridTemplateColumns', 'subgrid', 'subgrid'],
    ['LineHeight', { original: { type: 'expression', expr: 'calc(1em + 4px)' } }, 'calc(1em + 4px)'],
  ])('%s %j → %s', (type, data, want) => {
    expect(Object.values(css(type, data))).toEqual([want]);
  });

  it('an unreadable dash entry drops the whole list, not one entry', () => {
    expect(css('StrokeDasharray', { type: 'x.Lengths', list: [{ px: 8 }, { nope: 1 }] })).toEqual({});
  });
  it('a tag beside other keys names a shape and is not a value', () => {
    expect(css('CaptionSide', { type: 'something', extra: 1 })).toEqual({});
  });
});
