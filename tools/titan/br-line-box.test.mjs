// tools/titan/br-line-box.test.mjs — what a `<br>` clears and how high its
// line is (wave 58 L17). Quoted corpus pages.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, extractInlineStyle, parseCss, stripComments } from './extract-fixture.mjs';
import { inheritedLineBoxPx } from './br-line-box.mjs';

const built = (html) => {
  const src = stripComments(html);
  return buildComponents(src, parseCss(extractInlineStyle(src)), 't').components;
};
const all = (map, tag) => Object.values(map ?? {}).flatMap((c) => [...(c._tag === tag ? [c.properties] : []), ...all(c.children, tag)]);

test('floats-clear-multicol-000: the clear attribute is a clear declaration', () => {
  const html = (br) => `<div><div style="float:left; height:250px"></div></div><div>${br}</div>`;
  assert.deepEqual(all(built(html('<br clear="all">')), 'br'), [{ width: '0px', height: '0px', clear: 'both' }]);
  assert.equal(all(built(html('<br clear="LEFT">')), 'br')[0].clear, 'left');
  assert.equal(all(built(html('<br clear="none">')), 'br')[0].clear, undefined);
  assert.equal(all(built(html('<br clear="all" style="clear: none">')), 'br')[0].clear, 'none');
});

test('flex-abspos-staticpos-fallback-justify-content-001: the second clearing break is an empty line', () => {
  const heights = (body) => all(built(`<style>br { clear: both } .c { float: left }</style><div>${body}</div>`), 'br').map((p) => p.height);
  assert.deepEqual(heights('<div class=c></div><br><br>'), ['0px', '20px']);
  // With a float or a text between them the second one has something to clear or to end.
  assert.deepEqual(heights('<div class=c></div><br><div class=c></div><br>'), ['0px', '0px']);
  assert.deepEqual(heights('<div class=c></div><br>text<br>'), ['0px', '0px']);
});

test('baseline-007: an empty line has the inherited line height and is not cut by columns', () => {
  const brs = all(built(`<div style="display:flex; align-items:baseline; line-height:40px;">
    <div style="width:50px;"><div style="height:60px;"></div><br></div>
    <div style="columns:3; width:50px;"><div style="height:90px;"></div><div style="column-span:all; height:30px;"></div><br></div></div>`), 'br');
  assert.deepEqual(brs, [{ width: '0px', height: '40px' }, { width: '0px', height: '40px', 'break-inside': 'avoid' }]);
});

test('inheritedLineBoxPx: a number is inherited as a number, a length as a length', () => {
  const chain = (...bags) => bags.map(([tag, bag]) => ({ tag, bag }));
  assert.equal(inheritedLineBoxPx(chain(['div', {}], ['body', { 'line-height': '2em' }])), '32px');
  assert.equal(inheritedLineBoxPx(chain(['div', { 'font-size': '10px' }], ['body', { 'line-height': '2' }])), '20px');
  assert.equal(inheritedLineBoxPx(chain(['div', { 'font-size': '10px' }], ['body', { 'line-height': '150%' }])), '24px');
  // Unknown: no declaration, `normal`, a font size that is not in the declarations.
  assert.equal(inheritedLineBoxPx(chain(['div', {}], ['body', {}])), null);
  assert.equal(inheritedLineBoxPx(chain(['div', {}], ['body', { 'line-height': 'normal' }])), null);
  assert.equal(inheritedLineBoxPx(chain(['h1', {}], ['body', { 'line-height': '2' }])), null);
  assert.equal(inheritedLineBoxPx(chain(['div', { 'font-size': '2em' }], ['body', { 'line-height': '2' }])), null);
});
