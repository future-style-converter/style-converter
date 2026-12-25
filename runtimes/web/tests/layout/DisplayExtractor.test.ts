// wave-56 lane L13 (U4) — the one Display value whose CSS form has two keywords.
// css-display/display-flow-root-list-item-001 (web f 0.8003): the browser must
// receive `flow-root list-item`; the kebab-only form is an invalid keyword that
// it drops, taking the BFC and the ::marker with it.

import { describe, it, expect } from 'vitest';
import { applyLayoutPhase7 } from '../../src/engine/layout/_dispatch';

describe('DisplayExtractor', () => {
  it('spells FLOW_ROOT_LIST_ITEM with the space CSS needs', () => {
    expect(applyLayoutPhase7([{ type: 'Display', data: 'FLOW_ROOT_LIST_ITEM' }]))
      .toEqual({ display: 'flow-root list-item' });
  });

  it('leaves every single-keyword value a plain kebab form', () => {
    for (const [wire, css] of [['FLOW_ROOT', 'flow-root'], ['LIST_ITEM', 'list-item'], ['INLINE_BLOCK', 'inline-block']]) {
      expect(applyLayoutPhase7([{ type: 'Display', data: wire }])).toEqual({ display: css });
    }
  });
});
