#!/usr/bin/env node
//
// Wave 57 lane L5 (U1) — the style attribute of <html> and <body>, on
// css-writing-modes/img-intrinsic-size-contribution-001.

import { test } from 'node:test';
import assert from 'node:assert/strict';

import { buildComponents, parseCss, propsForBodyRoot } from './extract-fixture.mjs';
import { withRootInlineStyles } from './root-inline-style.mjs';

/** The components of one document, its <style> handed over as rules. */
const build = (html, css) => buildComponents(html, parseCss(css), 'css-writing-modes__t').components;

/** img-intrinsic-size-contribution-001, verbatim below the head. */
const DOC = (htmlTag) => `<!DOCTYPE html>
${htmlTag}
<div style="border: 1px solid blue; display: grid; height: 150px;">
	<div style="border: 1px solid orange;">
		<img src="support/blue-200x100.png">
	</div>
</div>

</html>`;
const CSS = '* { margin: 0; padding: 0; }';

/** The mode each top-level component carries, the body-root first. */
const modes = (components) => Object.values(components).map((c) => c.properties['writing-mode'] ?? null);

test('a writing mode on <html> reaches the root and its children', () => {
  const out = build(DOC('<html style="writing-mode: vertical-lr;">'), CSS);
  assert.deepEqual(modes(out), ['vertical-lr', 'vertical-lr']);
  // Without the attribute the document is what it was.
  assert.deepEqual(modes(build(DOC('<html>'), CSS)), [null, null]);
});

test('a child with its own writing mode keeps it', () => {
  const out = build(`<html style="writing-mode: vertical-lr"><div style="writing-mode: horizontal-tb">x</div></html>`, CSS);
  assert.deepEqual(modes(out), ['vertical-lr', 'horizontal-tb']);
});

test('the attribute beats the rules of its own element', () => {
  const rules = parseCss('html { writing-mode: vertical-rl; color: red }');
  const props = propsForBodyRoot(withRootInlineStyles(
    rules, [['html', { style: 'writing-mode: vertical-lr' }], ['body', null]], parseCss)).props;
  assert.equal(props['writing-mode'], 'vertical-lr');
  assert.equal(props.color, 'red');
});

test('no style attribute hands the rules back unchanged', () => {
  const rules = parseCss('body { color: red }');
  assert.equal(withRootInlineStyles(rules, [['html', { lang: 'en' }], ['body', null]], parseCss), rules);
});
