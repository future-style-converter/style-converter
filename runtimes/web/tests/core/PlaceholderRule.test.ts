/**
 * Wave 57 lane L2 (U5) — the `::placeholder` rule of a text field. The attrs
 * are the real wire of css-cascade/revert-layer-015 and css-pseudo/
 * first-line-and-placeholder.
 */
import { beforeEach, describe, expect, it } from 'vitest';
import { buildRules } from '../../src/core/renderer/RuleBuilder';
import { widgetDomProps } from '../../src/renderer/WidgetAttrs';
import { getReport, reset } from '../../src/engine/PropertyTracker';
import type { IRComponent } from '../../src/core/ir/IRModels';

/** An input component with these wire attrs. */
const field = (attrs: Record<string, string>): IRComponent =>
  ({ id: 'f', name: 'f', properties: [], meta: { sourceTag: 'input', attrs } }) as unknown as IRComponent;

describe('::placeholder', () => {
  beforeEach(() => reset());

  it('paints the colours the page changed as one rule on the field', () => {
    expect(buildRules(field({ placeholder: 'placeholder', placeholderBackground: 'rgb(0, 128, 0)' })))
      .toEqual(['.sc-f::placeholder { background-color: rgb(0, 128, 0) }']);
    expect(buildRules(field({ placeholder: 'this text should be red', placeholderColor: 'rgb(255, 0, 0)' })))
      .toEqual(['.sc-f::placeholder { color: rgb(255, 0, 0) }']);
  });

  it('puts the text, and only the text, on the element', () => {
    const attrs = { placeholder: 'hint', placeholderColor: 'red', placeholderBackground: 'green' };
    expect(widgetDomProps('input', attrs)).toEqual({ placeholder: 'hint' });
    expect(getReport().unhandled).not.toContain('WidgetAttr');       // the colours are read elsewhere
  });

  it('writes no rule without colours, and refuses a token that could leave the declaration', () => {
    expect(buildRules(field({ placeholder: 'hint' }))).toEqual([]);
    expect(buildRules(field({ placeholder: 'hint', placeholderColor: 'red} body {color:red' }))).toEqual([]);
    expect(getReport().unhandled).toContain('WidgetAttr');
  });
});
