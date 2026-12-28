// Tests for page-comments.mjs. Run: node --test tools/titan/page-comments.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { stripCssComments, stripPageComments } from './page-comments.mjs';

test('rules between the marks of an HTML comment count in a style sheet', () => {
  assert.match(stripPageComments('<STYLE TYPE="text/css"><!--\nTD { font-size: 11px }\n--></STYLE>'), /TD \{ font-size: 11px \}/);
});

test('a comment of a style sheet in the text of a page is text', () => {
  const html = '<pre>.card { /* the outer box */ color: red }</pre>';
  assert.equal(stripPageComments(html), html);
  assert.equal(stripPageComments('<p style="color: /* no */ red">a<!-- c -->b</p>'), '<p style="color:   red">ab</p>');
  assert.equal(stripPageComments('<textarea><!-- kept --></textarea>'), '<textarea><!-- kept --></textarea>');
  assert.equal(stripPageComments('<script>/* c */x()</script\n type=a><!-- c -->b'), '<script> x()</script\n type=a>b');
});

test('a comment separates two tokens, and a string is none', () => {
  assert.equal(stripCssComments('a { color: hsl(120/**/75% 25%) }'), 'a { color: hsl(120 75% 25%) }');
  assert.equal(stripCssComments('a { content: "/* no */" }'), 'a { content: "/* no */" }');
});
