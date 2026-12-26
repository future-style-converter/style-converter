// TableCaptionClip.ts — wave 58 L20: `overflow: hidden` on a table that has a
// caption.
//
// CSS 2.1 §17.4 (and the erratum to §11.1.1 that css21-errata/s-11-1-1b-001
// and -002 test): `overflow` belongs to the table box, the captions stand
// outside it in the wrapper box. Chrome clips the wrapper, so cell content that
// overflows shows through in the caption's strip. After layout this pass clips
// the row groups at the table box, only where something does stick out.

type Side = 'top' | 'bottom';

const clips = (value: unknown): boolean => value === 'hidden' || value === 'clip';

/** True for a table that clips; whether it has a caption only the page can tell. */
export function needsCaptionClip(style: Record<string, unknown>, elementName: string): boolean {
  const table = style.display === undefined ? elementName === 'table' : /^(inline-)?table$/.test(String(style.display));
  return table && (clips(style.overflowX) || clips(style.overflowY) || clips(style.overflow));
}

/** The y where the table's padding box ends towards its captions on that side; null without one. */
function tableEdge(table: HTMLElement, captions: HTMLElement[], side: Side): number | null {
  const css = (el: Element) => el.ownerDocument.defaultView!.getComputedStyle(el);
  const px = (value: string) => parseFloat(value) || 0;
  const edges = captions.filter((c) => (css(c).captionSide === 'bottom') === (side === 'bottom')).map((c) => {
    const [style, rect] = [css(c), c.getBoundingClientRect()];
    const shift = style.position === 'relative' ? px(style.top) : 0;     // moves the picture, not the layout
    return side === 'top' ? rect.bottom - shift + px(style.marginBottom) : rect.top - shift - px(style.marginTop);
  });
  if (edges.length === 0) return null;
  const own = css(table);
  const border = own.borderCollapse === 'collapse' ? 0 : px(side === 'top' ? own.borderTopWidth : own.borderBottomWidth);
  return side === 'top' ? Math.max(...edges) + border : Math.min(...edges) - border;
}

/** Clips every row group of the table at the table box; returns the undo, null when nothing had to be cut. */
export function clipAtTableBox(table: HTMLElement): (() => void) | null {
  const view = table.ownerDocument.defaultView!;
  const parts = [...table.children] as HTMLElement[];
  const captions = parts.filter((el) => view.getComputedStyle(el).display === 'table-caption');
  if (captions.length === 0) return null;
  // Rects are drawn, margins are declared: under a scale or a turn they do not add up.
  if (Math.abs(table.getBoundingClientRect().height - table.offsetHeight) > 1
    || !/^(horizontal-tb)?$/.test(view.getComputedStyle(table).writingMode)) {
    console.warn('[table] overflow left to the browser: a transformed or vertical table with a caption');
    return null;
  }
  const [top, bottom] = [tableEdge(table, captions, 'top'), tableEdge(table, captions, 'bottom')];
  const undo: Array<() => void> = [];
  for (const part of parts.filter((el) => !captions.includes(el))) {
    const content = [part, ...part.querySelectorAll('*')].map((el) => el.getBoundingClientRect());
    const over = top !== null && content.some((r) => r.height > 0 && r.top < top - 0.5);
    const under = bottom !== null && content.some((r) => r.height > 0 && r.bottom > bottom + 0.5);
    if (!over && !under) continue;
    if (!/^(none)?$/.test(view.getComputedStyle(part).clipPath ?? '')) {
      console.warn('[table] overflow left to the browser: the rows have a clip-path of their own');
      continue;
    }
    const box = part.getBoundingClientRect();
    // The other sides stay open: there the browser's own clip is right.
    const inset = [over ? `${top! - box.top}px` : '-100vmax', '-100vmax', under ? `${box.bottom - bottom!}px` : '-100vmax', '-100vmax'];
    const saved = part.style.clipPath;
    part.style.clipPath = `inset(${inset.join(' ')})`;
    undo.push(() => { part.style.clipPath = saved; });
  }
  return undo.length ? () => { for (const step of undo) step(); } : null;
}

/** React ref (19: returns its cleanup) of a table that clips; measures again when the table changes size. */
export function captionClipRef(table: HTMLElement | null): (() => void) | undefined {
  if (!table) return undefined;
  let undo = clipAtTableBox(table);
  const Observer = table.ownerDocument.defaultView?.ResizeObserver;
  const observer = Observer && new Observer(() => { undo?.(); undo = clipAtTableBox(table); });
  observer?.observe(table);
  return () => { observer?.disconnect(); undo?.(); };
}
