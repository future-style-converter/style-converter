// tools/titan/unshown-content.test.mjs — what a browser never shows does not reach the page.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { emptyUnshown, hiddenByBrowser } from './unshown-content.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { staticPathsForHtml } from './post-load-extract.mjs';

test('the content of noscript and template goes, that of a shadow root stays', () => {
  assert.equal(emptyUnshown('a <noscript><img src=x>PLEASE</noscript> b'), 'a <noscript></noscript> b');
  assert.equal(emptyUnshown('<template><p>T</p><template>i</template></template><svg></svg>'), '<template></template><svg></svg>');
  const shadow = '<div><template shadowrootmode="open"><p>S</p></template></div>';
  assert.equal(emptyUnshown(shadow), shadow);
});

test('the hidden attribute, a closed dialog and a datalist say display: none, and an author rule still wins', () => {
  const c = buildComponents('<body><p hidden>H</p><dialog>D</dialog><dialog open>O</dialog><p hidden class="s">S</p></body>',
    parseCss('.s { display: block }'), 't').components;
  assert.deepEqual([0, 1, 2, 3].map((n) => c[`t__${n}`].properties.display), ['none', 'none', undefined, 'block']);
  assert.equal(hiddenByBrowser('datalist', {}), true);
  assert.equal(hiddenByBrowser('p', { hidden: 'until-found' }), false);
  assert.equal(hiddenByBrowser('svg', { hidden: '' }), false);   // the attribute is HTML's
});

test('the passes that read the live page see the same elements as the reader', async () => {
  // The tag manager's lines of nearly every shop: the browser counts no <iframe>, and one too many here cost the page
  // its drop caps ("element count: static 5 vs browser 4").
  const page = '<body><noscript><iframe src="about:blank" height="0" style="display:none"></iframe></noscript><template><p>T</p></template><p class="d">Drop cap</p></body>';
  const { paths } = await staticPathsForHtml(page, '/nowhere/page.html');
  assert.deepEqual(paths.map((p) => p.tag), ['noscript', 'template', 'p']);
});

test('a tag named in a script, a style, a text field or an attribute is no tag', () => {
  for (const page of [
    'a <script>var t = "<template>";</script> VISIBLE <script>var u = "</template>";</script> b',
    '<textarea><noscript></textarea>V<i title="</noscript>">x</i>',
    '<p title="<template>">V</p><style>/* </template> */</style>',
  ]) assert.equal(emptyUnshown(page), page);
  // With scripts on a <noscript> is one text (HTML §13.2.6.4.7): what is written in it opens nothing.
  assert.equal(emptyUnshown('<noscript><template></noscript>V<template>T</template>'), '<noscript></noscript>V<template></template>');
  assert.equal(emptyUnshown('<template><script>"</template>"</script>T</template>V'), '<template></template>V');
  assert.equal(emptyUnshown('<noscript>never closed'), '<noscript>never closed');
});

test('hidden=until-found leaves an empty box', () => {
  const c = buildComponents('<body><p hidden="until-found">H</p></body>', [], 't').components;
  assert.deepEqual(c.t__0.properties, { 'content-visibility': 'hidden', height: '0px', overflow: 'hidden' });
});

test('an open dialog is as wide as its content, and an author rule still wins', () => {
  const p = (css) => buildComponents('<body><dialog open>O</dialog></body>', parseCss(css), 't').components.t__0.properties;
  assert.deepEqual([p('').position, p('').width, p('').margin], ['absolute', 'fit-content', 'auto']);
  assert.deepEqual([p('dialog { position: static; width: 200px }').position, p('dialog { width: 200px }').width], ['static', '200px']);
});
