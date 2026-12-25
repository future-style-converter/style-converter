// listStyleTypeString.test.ts — wave 56, lane L4 U4: a `<string>` list-style-type is the
// marker's text and must reach CSS as written. Values: css-cascade/scope-pseudo-element
// (`"M"`, painted "m" before) and css-pseudo/first-letter-skip-marker (`'::marker '`).
import { describe, it, expect } from 'vitest';
import { extractListStyleType } from '../../src/engine/lists/ListStyleTypeExtractor';

const value = (data: unknown) => extractListStyleType([{ type: 'ListStyleType', data }]).value;

describe('ListStyleType <string>', () => {
  it('keeps the case, the spaces and the quotes of a string token', () => {
    expect(value('"M"')).toBe('"M"');
    expect(value('"::marker "')).toBe('"::marker "');
    expect(value('"A_B \\" "')).toBe('"A_B \\" "');
  });
  it('still reads a keyword case-insensitively', () => {
    expect(value('LOWER_ROMAN')).toBe('lower-roman');
    expect(value('Disc')).toBe('disc');
  });
});
