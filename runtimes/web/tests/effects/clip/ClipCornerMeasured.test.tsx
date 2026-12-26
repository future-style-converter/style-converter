// @vitest-environment jsdom
// Wave 58 lane L20 — corner radii on a box whose size only layout knows. The
// shape is css-masking/clip-path/clip-path-circle-closest-corner's, 350 x 450,
// centre 150 200; here the 350 x 450 come from the content, padding and borders.
import { act, createElement } from 'react';
import { createRoot } from 'react-dom/client';
import { afterEach, describe, expect, it, vi } from 'vitest';
import type { IRProperty } from '../../../src/core/ir/IRModels';
import type { ComposedNode } from '../../../src/renderer/Composer';
import { extractClipPath } from '../../../src/engine/effects/clip/ClipPathExtractor';
import { clipCornerRef, needsMeasuredCorner } from '../../../src/engine/effects/clip/ClipCornerMeasured';
import { NodeRenderer } from '../../../src/renderer/NodeRenderer';

(globalThis as { IS_REACT_ACT_ENVIRONMENT?: boolean }).IS_REACT_ACT_ENVIRONMENT = true;

const circle = { type: 'circle', r: 'closest-corner', pos: { x: { px: 150 }, y: { px: 200 } } };
const clip = (data: unknown): IRProperty[] => [{ type: 'ClipPath', data }] as IRProperty[];
/** The clip-path left on a box with this CSS. */
function resolved(css: string, data: unknown): string {
  const box = document.createElement('div');
  box.style.cssText = css;
  document.body.appendChild(box);
  clipCornerRef(clip(data))(box);
  return box.style.clipPath;
}
afterEach(() => { vi.restoreAllMocks(); document.body.innerHTML = ''; });

describe('corner radii from the laid-out box', () => {
  const css = 'width: 300px; height: 400px; padding: 20px; border: 5px solid';
  it('measures the border box under either box-sizing', () => {
    expect(resolved(css, circle)).toBe('circle(250px at 150px 200px)');
    expect(resolved('width: 350px; height: 450px; padding: 20px; box-sizing: border-box', circle)).toBe('circle(250px at 150px 200px)');
  });
  it('measures the box the value names', () => {
    const at = (box: string) => resolved(css, { 'geometry-box': box, shape: { ...circle, r: 'farthest-corner', pos: { x: { px: 0 }, y: { px: 0 } } } });
    expect(at('padding-box')).toContain(`circle(${Math.round(Math.hypot(340, 440) * 1000) / 1000}px `);
    expect(at('content-box')).toContain('circle(500px ');
  });
  it('leaves an inline box alone and says so', () => {
    const warn = vi.spyOn(console, 'warn').mockImplementation(() => {});
    resolved('display: inline', circle);
    expect(warn).toHaveBeenCalledWith(expect.stringContaining('left unclipped'));
  });
  it('runs only where the declarations did not settle the box', () => {
    const settled = [...clip(circle), { type: 'Width', data: { px: 350 } }, { type: 'Height', data: { px: 450 } }] as IRProperty[];
    expect(needsMeasuredCorner({ clipPath: extractClipPath(settled).value })).toBe(false);
    expect(needsMeasuredCorner({ clipPath: extractClipPath(clip(circle)).value })).toBe(true);
    expect(needsMeasuredCorner({ clipPath: 'circle(closest-side)' })).toBe(false);
  });
  it('is wired into the renderer', () => {
    const properties = [...clip(circle), { type: 'Width', data: { px: 300 } }, { type: 'Height', data: { px: 400 } },
      { type: 'PaddingLeft', data: { px: 50 } }, { type: 'PaddingTop', data: { px: 50 } }] as IRProperty[];
    const host = document.createElement('div');
    document.body.appendChild(host);
    const node = { component: { id: 'c', name: 'c', text: 'x', properties }, children: [] } as unknown as ComposedNode;
    act(() => createRoot(host).render(createElement(NodeRenderer, { node })));
    expect((host.firstChild as HTMLElement).style.clipPath).toBe('circle(250px at 150px 200px)');
  });
});
