// tools/titan/chrome-facts.test.mjs — what the reader's own tables cannot decide is decided by Chrome's answer.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import * as chrome from './chrome-facts.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const props = (css, html = '<p class="a">x</p>') => buildComponents(`<body>${html}</body>`, parseCss(css), 't').components.t__0.properties;

test('a later value that Chrome refuses leaves the valid one before it', () => {
  const css = '.a { width: 100px; width: -5px; color: green; color: notacolor }';
  chrome.forgetQuestions();
  assert.equal(props(css).width, '-5px');                      // nobody to ask yet: as before, and the question is noted
  assert.ok(chrome.hasOpenQuestions());
  chrome.learn('valid', JSON.stringify(['width', '-5px']), false);
  chrome.learn('valid', JSON.stringify(['color', 'notacolor']), false);
  assert.deepEqual(props(css), { width: '100px', color: 'green' });
  chrome.forgetQuestions();
});

test('media range syntax and @supports with `and` take Chrome\'s word', () => {
  const css = '.a { color: red } @media (width >= 300px) { .a { color: green } } '
    + '@supports (display: grid) and (not (display: nonsense)) { .a { width: 1px } } @supports (display: nonsense) { .a { height: 9px } }';
  chrome.learn('media', '(width >= 300px)', true);
  chrome.learn('supports', '(display: grid) and (not (display: nonsense))', true);
  chrome.learn('supports', '(display: nonsense)', false);
  assert.deepEqual(props(css), { color: 'green', width: '1px' });
  chrome.forgetQuestions();
});

test('what holds a var() or a colour in a profile of the page is not judged', () => {
  chrome.learn('valid', JSON.stringify(['color', 'color(--foo 0.6 0 0)']), false);
  assert.equal(chrome.isRefused('color', 'color(--foo 0.6 0 0)'), false);
  assert.equal(chrome.isRefused('width', 'var(--nothing)'), false);
});
