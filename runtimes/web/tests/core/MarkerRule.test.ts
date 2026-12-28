/** Wave 60 — the colour and font a page gives its list markers (`li::marker`). */
import { beforeEach, describe, expect, it } from 'vitest';
import { buildRules } from '../../src/core/renderer/RuleBuilder';
import { getReport, reset } from '../../src/engine/PropertyTracker';
import type { IRComponent } from '../../src/core/ir/IRModels';

const item = (properties: Record<string, string>): IRComponent =>
  ({ id: 'li', name: 'li', properties: [], meta: { sourceTag: 'li' }, pseudos: { marker: { properties } } }) as unknown as IRComponent;

describe('::marker', () => {
  beforeEach(() => reset());

  it('gets its colour and font as a rule on the item', () => {
    expect(buildRules(item({ color: '#1a56db', 'font-weight': '700' }))).toEqual(['.sc-li::marker { color: #1a56db; font-weight: 700 }']);
  });

  it('leaves what the browser does by itself and what is drawn elsewhere alone', () => {
    expect(buildRules(item({ 'font-family': 'inherit' }))).toEqual([]);
    expect(buildRules(item({ content: 'none' }))).toEqual([]);
  });

  it('pastes nothing that could leave the declaration', () => {
    expect(buildRules(item({ color: 'red } body { display: none' }))).toEqual([]);
    expect(buildRules(item({ color: 'url(x)' }))).toEqual([]);
    expect(getReport().unhandled).toContain('MarkerPseudo');
  });
});
