// wave 60: the answer below a question of a FAQ page (one of the ordinary pages) shows, as in <details open>.
import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { ComponentRenderer } from '../../src/sdui/ComponentRenderer';
import type { ComposedNode } from '../../src/sdui/Composer';
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

const node = (sourceTag: string, text: string | undefined, children: ComposedNode[] = []): ComposedNode => (
  { component: { id: `${sourceTag}-1`, name: sourceTag, properties: [], text, meta: { sourceTag } } as unknown as IRComponent, children });
const html = (n: ComposedNode) => renderToStaticMarkup(<ComponentRenderer node={n} />);

describe('<details>', () => {
  const summary = node('summary', 'Who can join the library?');
  it('is open when more than its summary is on the wire', () => {
    expect(html(node('details', undefined, [summary, node('div', 'Anyone over 18')]))).toMatch(/<details[^>]* open=""/);
  });
  it('is closed with its summary alone', () => {
    expect(html(node('details', undefined, [summary]))).not.toMatch(/ open=/);
  });
});
