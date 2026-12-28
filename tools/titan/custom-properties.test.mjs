// tools/titan/custom-properties.test.mjs — var() by css-variables-1, in one environment and through a whole page.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { foldCalcs } from './calc-fold.mjs';
import { buildComponents, parseCss, parseKeyframes } from './extract-fixture.mjs';
import { environment, substitute } from './var-substitution.mjs';

const env = (own, parent = {}) => environment(own, new Map(Object.entries(parent)));
const page = (css, body) => buildComponents(body, parseCss(css), 't', { css }).components;

test('a value is put in place, a missing one takes its fallback, without one the declaration is invalid', () => {
  const e = env({ '--c': 'red', '--d': '' });
  assert.equal(substitute('1px solid var(--c)', e), '1px solid red');
  assert.equal(substitute('var(--x, var(--c, blue))', e), 'red');
  assert.equal(substitute('var(--x)', e), null);
  assert.equal(substitute('a var(--x,) b', e), 'a  b');
  assert.equal(substitute('"var(--c)"', e), '"var(--c)"');
  assert.equal(substitute('var(--n)px', env({ '--n': '1' })), '1 px');
});

test('a round of references is invalid for all of its members, and only for them', () => {
  const e = env({ '--a': 'var(--b)', '--b': 'var(--a)', '--c': 'var(--a, 7px)', '--me': 'var(--me, 1px)' }, { '--a': 'old' });
  assert.deepEqual([...e], [['--c', '7px']]);
});

test('css-wide keywords and inheritance', () => {
  const e = env({ '--a': 'inherit', '--b': 'initial', '--c': 'unset' }, { '--a': '1', '--b': '2', '--c': '3', '--d': '4' });
  assert.deepEqual(Object.fromEntries(e), { '--a': '1', '--c': '3', '--d': '4' });
});

test('a calc() of one unit is worked out, a mixed one stays', () => {
  assert.equal(foldCalcs('calc(8px * 2) calc((1rem + 0.5rem) / 2)'), '16px 0.75rem');
  assert.equal(foldCalcs('calc(100% - 2rem)'), 'calc(100% - 2rem)');
});

test('a page: root, media rule, element, style attribute, generated box, body', () => {
  const css = ':root{--c:#111;--gap:8px} @media (min-width:100px){:root{--c:#222}} body{background:var(--c)}'
    + ' .card{--gap:4px} .card p{padding:calc(var(--gap)*2) 0;border:1px solid var(--c);color:var(--none)}'
    + ' p::before{content:"-";margin-right:var(--gap)}';
  const c = page(css, '<body><div class="card"><p style="top:var(--gap)">x</p></div></body>');
  assert.equal(c.t__body.properties.background, '#222');
  const p = c.t__0.children.t__0__0;
  assert.deepEqual(p.properties, { padding: '8px 0', border: '1px solid #222', color: 'unset', top: '4px' });
  assert.equal(p._pseudo.before.properties['margin-right'], '4px');
});

test('a keyframe takes the values of the element it animates (wave 60)', () => {
  const css = ':root{--to:10px} .a{--to:70px} div{width:1px;animation:m 2s infinite} @keyframes m{from{width:var(--to)}to{width:var(--to)}}';
  const c = buildComponents('<body><div class="a">x</div><div>y</div></body>', parseCss(css), 't', { css }, parseKeyframes(css)).components;
  assert.deepEqual([c.t__0.properties.width, c.t__1.properties.width], ['70px', '10px']);
});
