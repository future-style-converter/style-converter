// Wave 58 lane L20 (audit A15.10) — css-writing-modes-3 §5.1, `upright` and the
// text direction. The boxes are those of css-writing-modes/direction-upright-001, -002.
import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import type { IRComponent } from '../../src/core/ir/IRModels';
import type { ComposedNode } from '../../src/renderer/Composer';
import { NodeRenderer } from '../../src/renderer/NodeRenderer';
import { uprightDirection } from '../../src/engine/typography/UprightDirection';

const node = (id: string, props: Record<string, string>, sourceTag: string, children: ComposedNode[] = []): ComposedNode => ({
  component: {
    id, name: id, text: children.length ? undefined : '\u05d2 \u05d3', meta: { sourceTag },
    properties: Object.entries(props).map(([type, data]) => ({ type, data })),
  } as unknown as IRComponent,
  children,
});
/** direction and unicode-bidi of each element, by component id. */
function bidi(root: ComposedNode): Record<string, string> {
  const html = renderToStaticMarkup(createElement(NodeRenderer, { node: root }));
  return Object.fromEntries([...html.matchAll(/data-component-id="(\w+)"[^>]*?(?:style="([^"]*)")?>/g)]
    .map(([, id, css]) => [id, (css ?? '').split(';').filter((d) => /^(direction|unicode-bidi):/.test(d)).join(' ')]));
}

describe('text-orientation: upright', () => {
  it('makes the spans of a vertical right-to-left box left to right (001)', () => {
    const span = node('span', { TextOrientation: 'UPRIGHT' }, 'span');
    expect(bidi(node('box', { WritingMode: 'VERTICAL_RL', Direction: 'RTL' }, 'div', [span])))
      .toEqual({ box: 'direction:rtl', span: 'direction:ltr unicode-bidi:bidi-override' });
  });
  it('does nothing in a horizontal or sideways box', () => {
    for (const mode of [{}, { WritingMode: 'SIDEWAYS_RL' }, { WritingMode: 'SIDEWAYS_LR' }]) {
      const span = node('span', { TextOrientation: 'UPRIGHT' }, 'span');
      expect(bidi(node('box', { ...mode, Direction: 'RTL' }, 'div', [span]))).toEqual({ box: 'direction:rtl', span: '' });
    }
  });
  it('is inherited, and a box that leaves the mode has its computed direction again (002)', () => {
    const inner = node('inner', { WritingMode: 'HORIZONTAL_TB' }, 'div');
    const child = node('child', {}, 'div', [inner]);
    expect(bidi(node('box', { WritingMode: 'VERTICAL_LR', TextOrientation: 'UPRIGHT', Direction: 'RTL' }, 'div', [child])))
      .toEqual({ box: 'direction:ltr unicode-bidi:bidi-override', child: 'unicode-bidi:bidi-override', inner: 'direction:rtl' });
  });
  it('keeps an isolation, and writes nothing without upright', () => {
    expect(uprightDirection({ writingMode: 'vertical-rl', textOrientation: 'upright', unicodeBidi: 'isolate' }).style)
      .toEqual({ unicodeBidi: 'isolate-override' });
    expect(uprightDirection({ writingMode: 'vertical-rl', direction: 'rtl' }).style).toBeNull();
  });
});
