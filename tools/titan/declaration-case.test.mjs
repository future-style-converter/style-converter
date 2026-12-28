// tools/titan/declaration-case.test.mjs — declarations in capitals (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { inLowerCase } from './declaration-case.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

test('names, keywords, units and functions have no case', () => {
  assert.deepEqual(inLowerCase('BORDER', '2PX Dashed RGB(200,0,0)'), ['border', '2px dashed rgb(200,0,0)']);
  assert.deepEqual(inLowerCase('FONT', '13PX/18PX Arial'), ['font', '13px/18px Arial']);
  assert.deepEqual(inLowerCase('COLOR', 'CURRENTCOLOR'), ['color', 'currentColor']);
  assert.deepEqual(inLowerCase('TRANSFORM', 'TRANSLATEX(4PX)'), ['transform', 'translateX(4px)']);
  assert.deepEqual(inLowerCase('Color', 'VAR(--Main)'), ['color', 'var(--Main)']);
});

test('what the author named, text, addresses and colours stay', () => {
  for (const [name, value] of [['--Main', '#06C'], ['font-family', 'Ahem'], ['content', '"AB"'], ['background-image', 'url(A.PNG)'],
    ['grid-area', 'Head'], ['animation-name', 'Slide'], ['color', '#FFE'], ['color', 'currentColor'], ['background', 'Canvas'], ['color', 'LinkText'], ['color', 'canvastext'],
    ['transform', 'translateX(4px) rotateY(3deg)'], ['text-rendering', 'optimizeLegibility']]) assert.deepEqual(inLowerCase(name, value), [name, value]);
});

test('a style attribute and a sheet in capitals count', () => {
  const { components } = buildComponents('<body><a STYLE=\'COLOR:#c0c;Text-Decoration:None\'>x</a></body>', parseCss('A{MARGIN:4PX}'), 't');
  const [link] = Object.values(components).filter((c) => c._tag === 'a' || /__0$/.test(c.name ?? '') || c.properties?.color);
  assert.equal(link.properties.color, '#c0c');
  assert.equal(link.properties['text-decoration'], 'none');
  assert.equal(link.properties.margin, '4px');
});
