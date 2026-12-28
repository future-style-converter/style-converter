/** Wave 60 — the words that overrule the browser's own sheet are handed on, other untyped values stay behind. */
import { describe, expect, it } from 'vitest';
import { passesStaticGeneric } from '../../src/core/renderer/GenericStaticPassThrough';

describe('passesStaticGeneric', () => {
  it('hands on inherit, unset and initial where a <th>, a <button> or a <b> has a value of its own', () => {
    for (const name of ['text-align', 'text-transform', 'font-style', 'font-weight'])
      for (const word of ['inherit', 'unset', 'initial']) expect(passesStaticGeneric(name, word)).toBe(true);
  });

  it('nothing else of these', () => {
    expect(passesStaticGeneric('text-align', 'match-parent')).toBe(false);
    expect(passesStaticGeneric('display', 'inherit')).toBe(false);
    expect(passesStaticGeneric('constructor', 'inherit')).toBe(false);
  });
});
