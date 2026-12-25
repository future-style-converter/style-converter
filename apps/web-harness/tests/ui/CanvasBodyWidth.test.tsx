// wave-56 lane L6 (U1) — the body's declared px width sizes the flow wrapper.
//
// THE DEFECT: `html, body { width: 300px }` (css-break/block-max-height-001)
// lands on the body-root component, a SIBLING of the content, so the multicol
// containers filled the 358-px viewport and every column was 103 px wide
// against the reference's 84.
//
// Bags are VERBATIM from tools/titan/runs/wave56-open/sections/<section>/
// per-test-ir/ (elided parts are named), so a wire change fails here first.

import { describe, it, expect } from 'vitest';
import { renderToStaticMarkup } from 'react-dom/server';
import { ComposedCaptureGallery } from '../../src/ui/ComposedCaptureGallery';
import { resolveCanvasBodyWidth } from '../../src/ui/CanvasBodyWidth';
import type { IRDocument } from '@style-converter/web/core/ir/IRModels';

/** css-break/block-max-height-001 root 0, verbatim. */
const BODY_300 = {"id":"wpt__css-break__block-max-height-001__0-203","name":"wpt__css-break__block-max-height-001__0","properties":[{"type":"Color","data":{"srgb":{"r":0,"g":0,"b":0},"original":"black"}},{"type":"BackgroundColor","data":{"srgb":{"r":1,"g":1,"b":1},"original":"white"}},{"type":"FontSize","data":{"px":24,"original":{"type":"length","px":24}}},{"type":"LineHeight","data":{"multiplier":1,"original":{"type":"number","value":1}}},{"type":"FontFamily","data":["monospace"]},{"type":"PaddingTop","data":{"px":0}},{"type":"PaddingRight","data":{"px":0}},{"type":"PaddingBottom","data":{"px":0}},{"type":"PaddingLeft","data":{"px":0}},{"type":"MarginTop","data":{"px":0}},{"type":"MarginRight","data":{"px":0}},{"type":"MarginBottom","data":{"px":0}},{"type":"MarginLeft","data":{"px":0}},{"type":"Width","data":{"type":"length","px":300}}],"meta":{"role":"body-root"}};
/** Its first multicol container, verbatim (children elided). */
const COLUMNS = {"id":"c-1","name":"wpt__css-break__block-max-height-001__1","properties":[{"type":"ColumnCount","data":3},{"type":"BackgroundColor","data":{"srgb":{"r":0.5019607843137255,"g":0.5019607843137255,"b":0.5019607843137255},"original":"grey"}}]};

/** The body bag (optionally rewritten) plus the content, optionally slotted in it. */
const doc = (body: { id: string }, slotted = false): IRDocument =>
  ({ irVersion: 2, minReaderVersion: 2, components: [body,
     slotted ? { ...COLUMNS, slot: { parent: body.id, index: 0 } } : COLUMNS] }) as unknown as IRDocument;
/** BODY_300 with extra leaves appended (the last declaration wins). */
const plus = (...extra: unknown[]) => ({ ...BODY_300, properties: [...BODY_300.properties, ...extra] });
/** The flow wrapper's inline style, or null when no wrapper was emitted. */
const flowStyleOf = (d: IRDocument) => /data-capture-flow[^>]*?style="([^"]*)"/
  .exec(renderToStaticMarkup(<ComposedCaptureGallery document={d} />))?.[1] ?? null;

describe('resolveCanvasBodyWidth (wave-56 L6 U1)', () => {
  it('blockMaxHeight001_theContentIsLaidOutIn300px', () => {
    expect(resolveCanvasBodyWidth(doc(BODY_300))).toBe(300);
    // Wired: the forest's wrapper carries it, still a flow-root BFC.
    const flow = flowStyleOf(doc(BODY_300));
    expect(flow).toContain('width:300px');
    expect(flow).toContain('display:flow-root');
  });

  it('slottedBody_keepsItsOwnBox: contain-body-* already holds its children', () => {
    expect(resolveCanvasBodyWidth(doc(BODY_300, true))).toBeNull();
    expect(flowStyleOf(doc(BODY_300, true))).toBeNull();
  });

  it('onlyAConcretePxWidthCounts: max-width, auto and em leave the viewport width', () => {
    const noWidth = { ...BODY_300, properties: BODY_300.properties.filter((p) => p.type !== 'Width') };
    // css-ui/box-sizing-007's `max-width: 700px` body passes without a wrapper.
    const maxOnly = { ...noWidth, properties: [...noWidth.properties, { type: 'MaxWidth', data: { type: 'length', px: 700 } }] };
    expect(resolveCanvasBodyWidth(doc(noWidth))).toBeNull();
    expect(resolveCanvasBodyWidth(doc(maxOnly))).toBeNull();
    expect(resolveCanvasBodyWidth(doc(plus({ type: 'Width', data: { original: { v: 10, u: 'EM' } } })))).toBeNull();
    expect(flowStyleOf(doc(maxOnly))).toBeNull();
  });

  it('tableBody_isSizedByTheTableAlgorithm', () => {
    // s-11-1-1b-005's shape: a 20-px `display: table-cell` body.
    expect(resolveCanvasBodyWidth(doc(plus({ type: 'Display', data: 'TABLE_CELL' })))).toBeNull();
  });

  it('bodyPadding_comesOutOfTheBorderBox_unlessContentBox', () => {
    // The reference's `:where(body) { box-sizing: border-box }`; the padding
    // itself is spent on the ICB div, outside this wrapper.
    const pad = [{ type: 'PaddingLeft', data: { px: 40 } }, { type: 'PaddingRight', data: { px: 10 } }];
    expect(resolveCanvasBodyWidth(doc(plus(...pad)))).toBe(250);
    expect(resolveCanvasBodyWidth(doc(plus(...pad, { type: 'BoxSizing', data: 'CONTENT_BOX' })))).toBe(300);
  });
});
