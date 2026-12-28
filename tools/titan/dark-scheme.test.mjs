// tools/titan/dark-scheme.test.mjs — Canvas and CanvasText under `color-scheme: dark`.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const CSS = '.box { background: Canvas; color: CanvasText } .dark { color-scheme: dark } .both { color-scheme: light dark }';
const props = (html, css = CSS) => { const c = buildComponents(`<body>${html}</body>`, parseCss(css), 't', { css }).components.t__0;
  return (c.children ? Object.values(c.children)[0] : c).properties; };

test('the scheme of the element or of an ancestor decides', () => {
  assert.deepEqual(props('<div class="box dark">x</div>'), { background: 'rgb(18, 18, 18)', color: 'rgb(255, 255, 255)', 'color-scheme': 'dark' });
  assert.equal(props('<div class="dark"><p class="box">x</p></div>').background, 'rgb(18, 18, 18)');
  assert.equal(props('<div class="box both">x</div>').background, 'Canvas');
  assert.equal(props('<div class="box">x</div>').background, 'Canvas');
});
