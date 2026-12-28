// Wave 60: tracks in rem and em, inside minmax() and repeat() too; `line-height: inherit` of a control.
import { describe, expect, it } from 'vitest';
import { renderTrackList } from '../../src/engine/layout/grid/_grid_shared';
import { extractLineHeight } from '../../src/engine/typography/LineHeightExtractor';

describe('grid tracks in relative units', () => {
  it('keeps the unit of the wire', () => {
    const rem = { original: { v: 3.5, u: 'REM' } };
    expect(renderTrackList([rem, { fr: 1 }])).toBe('3.5rem 1fr');
    expect(renderTrackList([{ repeat: 'auto-fit', tracks: [{ min: rem, max: { fr: 1 } }] }])).toBe('repeat(auto-fit, minmax(3.5rem, 1fr))');
  });
  it('line-height: inherit reaches the element', () => {
    expect(extractLineHeight([{ type: 'LineHeight', data: { original: { type: 'keyword', keyword: 'inherit' } } }]).value).toBe('inherit');
  });
});
