// MarkerPseudo.test.tsx — wave 56, lane L4 U3. The components are VERBATIM
// from the per-test IR of the wave56-open run (css-lists/
// counter-reset-reversed-list-item, css-anchor-position/
// anchor-position-multicol-011), whose web pictures showed two extra 20px
// lines and an 8px shift from the empty `::marker` box this file rules out.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { markerSuppression } from '../../src/renderer/MarkerPseudo';
import type { IRComponent } from '../../src/core/ir/IRModels';

const none = { properties: { content: 'none' } };
/** counter-reset-reversed-list-item, the line that paints the "7". */
const item = {
  id: 'counter-reset-reversed-list-item__1__0-371', name: 'counter-reset-reversed-list-item__1__0',
  properties: [{ type: 'Display', data: 'LIST_ITEM' }, { type: 'CounterReset', data: [{ name: 'reversed(list-item)' }] }],
  pseudos: { before: { properties: { content: '"7"' }, _text: '7' }, marker: none },
  meta: { sourceTag: 'span', role: 'ws-after' },
};
/** The same page's `<p>`: the universal `::marker` rule reaches it too. */
const paragraph = {
  id: 'wpt__css-lists__counter-reset-reversed-list-item__0-369', name: 'p', properties: [],
  text: 'You should see the number 7 below.', pseudos: { marker: none }, meta: { sourceTag: 'p', role: 'ws-after' },
};
/** anchor-position-multicol-011: a marker rule that says nothing on content. */
const multicol = {
  id: 'mc', name: 'mc', properties: [{ type: 'Display', data: 'LIST_ITEM' }],
  pseudos: { marker: { properties: { 'anchor-name': '--invalid' } } }, meta: { role: 'ws-after' },
};
const html = (c: unknown) =>
  renderToStaticMarkup(<NodeRenderer node={{ component: c as IRComponent, children: [] }} />);

describe('::marker { content: none }', () => {
  it('a list item loses its marker and gains no box', () => {
    const out = html(item);
    expect(out).not.toContain('data-pseudo="marker"');
    expect(out).toContain('list-style-type:none');
    expect(out).toContain('list-style-image:none');
    // The generated number is still there.
    expect(out).toContain('data-pseudo="before"');
  });
  it('a plain paragraph under the same universal rule gets neither box nor override', () => {
    const out = html(paragraph);
    expect(out).not.toContain('data-pseudo');
    expect(out).not.toContain('list-style');
  });
});

describe('a ::marker bucket without a content value', () => {
  it('leaves the browser marker alone and draws no empty box', () => {
    const out = html(multicol);
    expect(out).not.toContain('data-pseudo="marker"');
    expect(out).not.toContain('list-style-type:none');
  });
});

describe('markerSuppression', () => {
  it('an <li> is a list item by default, but not once its display says otherwise', () => {
    expect(markerSuppression(none, undefined, 'li')).not.toBeNull();
    expect(markerSuppression(none, 'inline list-item', 'span')).not.toBeNull();
    expect(markerSuppression(none, 'flex', 'li')).toBeNull();
    expect(markerSuppression(none, undefined, 'ul')).toBeNull();
    // A string marker is not a removed one.
    expect(markerSuppression({ properties: { content: '"M"' } }, undefined, 'li')).toBeNull();
    expect(markerSuppression(null, undefined, 'li')).toBeNull();
  });
});
