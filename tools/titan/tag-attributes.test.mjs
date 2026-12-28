// Tests for tag-attributes.mjs and the quoted angle brackets. Run: node --test tools/titan/tag-attributes.test.mjs
import test from 'node:test';
import assert from 'node:assert/strict';
import { attributesOf } from './tag-attributes.mjs';
import { escapeQuotedAngles } from './meta-quoted-gt.mjs';
import { buildComponents, parseCss, stripComments } from './extract-fixture.mjs';

test('a value without quotes ends at white space or ">", not at a slash', () => {
  assert.deepEqual(attributesOf('<img src=support/a.png width=40 alt=A/B>'), { src: 'support/a.png', width: '40', alt: 'A/B' });
  assert.deepEqual(attributesOf('<a href=https://example.org/a?b=1&amp;c=2>'), { href: 'https://example.org/a?b=1&c=2' });
  assert.deepEqual(attributesOf('<TD WIDTH=100% BGCOLOR=#FFFFCC NOWRAP>'), { width: '100%', bgcolor: '#FFFFCC', nowrap: '' });
  assert.deepEqual(attributesOf('<input disabled/>'), { disabled: '' });
});

test('names a framework writes do not break their tag, and the first of two attributes counts', () => {
  assert.deepEqual(attributesOf('<button @click="go(1)" :class="{a:b}" [x]=y (z)="w" class="btn" class="late">'),
    { '@click': 'go(1)', ':class': '{a:b}', '[x]': 'y', '(z)': 'w', class: 'btn' });
});

test('the picture of an <img> without quotes reaches its component', () => {
  const { components } = buildComponents('<body><p><img src=support/a.png width=40 height=30></p></body>', [], 't');
  assert.ok(JSON.stringify(components).includes('support/a.png'));
});

test('a ">" inside a quoted value is no end of the tag: the class of a utility framework', () => {
  const html = escapeQuotedAngles('<body><div class="note [&>p]:mt-2" title="a > b"><p>Text</p></div></body>');
  const { components } = buildComponents(stripComments(html), parseCss('.note { color: green }'), 't');
  assert.equal(components.t__0.properties.color, 'green');
  assert.ok(!JSON.stringify(components).includes(':mt-2\\"'));
});

test('what stands in a textarea is text, tags and all (wave 60)', () => {
  const kept = escapeQuotedAngles('<p>a</p><textarea rows="3"><b>bold</b> 1 > 0</textarea><p>b</p>');
  assert.equal(kept, '<p>a</p><textarea rows="3">&lt;b&gt;bold&lt;/b&gt; 1 &gt; 0</textarea><p>b</p>');
  assert.equal(escapeQuotedAngles('<textarea>plain</textarea><b>x</b>'), '<textarea>plain</textarea><b>x</b>');
});
