// _monospaceLayout.ts — wave 58 L20. jsdom has no layout; this gives Range and
// Element the rects of a greedy monospace one: 10 px a character, 20 px a line.
// The box carries `data-cols`; an absolutely positioned copy is laid out at
// zero width, so it breaks at every opportunity, as in a browser.
import { vi } from 'vitest';

const CH = 10, LINE = 20;
interface Spot { x: number; line: number; wide: boolean }

/** Character positions of every text node under the layout root of `node`. */
function layout(node: Node): Map<Node, Spot[]> {
  let root = (node.nodeType === 1 ? node : node.parentElement) as HTMLElement;
  while (!(root.style.position === 'absolute' && root.style.width === '0px') && !root.dataset.cols && root.parentElement) root = root.parentElement;
  const cols = root.style.position === 'absolute' ? 0 : Number(root.dataset.cols);
  // CSS white space processing, as far as these texts need it.
  const chars: { node: Node; at: number; c: string; pre: boolean; nowrap: boolean }[] = [];
  const walk = (el: HTMLElement, pre: boolean, nowrap: boolean) => {
    const ws = el.style.whiteSpace || (el === root ? root.dataset.ws ?? '' : '');
    const [p, n] = ws ? [ws === 'pre' || ws === 'pre-wrap', ws === 'pre' || ws === 'nowrap'] : [pre, nowrap];
    if (el.style.display === 'none' || (el !== root && el.style.position === 'absolute')) return;
    for (const k of Array.from(el.childNodes)) {
      if (k.nodeName === 'BR') chars.push({ node: k, at: 0, c: '\n', pre: true, nowrap: n });
      else if (k.nodeType === 1) walk(k as HTMLElement, p, n);
      else (k as Text).data.split('').forEach((c, at) => chars.push({ node: k, at, c, pre: p, nowrap: n }));
    }
  };
  walk(root, false, false);
  const spots = new Map<Node, Spot[]>();
  let [x, line] = [0, 0];
  chars.forEach((ch, i) => {
    const before = chars[i - 1];
    if (before && !before.nowrap && /\s/.test(before.c) && !/\s/.test(ch.c)) {
      // The space decides whether a break may follow; the word runs to the next such space.
      let end = i;
      while (end < chars.length && (chars[end].nowrap || !/\s/.test(chars[end].c))) end++;
      if (x + (end - i) * CH > cols * CH && x > 0) { x = 0; line++; }
    }
    if (!spots.has(ch.node)) spots.set(ch.node, []);
    spots.get(ch.node)![ch.at] = { x, line, wide: ch.c !== '\n' };
    if (ch.c === '\n' && ch.pre) { x = 0; line++; } else x += CH;
  });
  return spots;
}

const rect = (left: number, line: number, width: number) =>
  ({ left, right: left + width, top: line * LINE, bottom: (line + 1) * LINE, width, height: LINE }) as DOMRect;

/** Install the stubs; `vi.restoreAllMocks()` takes the Element ones off again. */
export function installMonospaceLayout(): void {
  Range.prototype.getClientRects = function (this: Range) {
    const spot = layout(this.startContainer).get(this.startContainer)?.[this.startOffset];
    return (spot ? [rect(spot.x, spot.line, spot.wide ? CH : 0)] : []) as unknown as DOMRectList;
  };
  vi.spyOn(Element.prototype, 'getClientRects').mockImplementation(function (this: Element) {
    const spot = layout(this).get(this)?.[0];                         // only a <br> has a place of its own
    return (spot ? [rect(spot.x, spot.line, 0)] : []) as unknown as DOMRectList;
  });
  vi.spyOn(Element.prototype, 'getBoundingClientRect').mockImplementation(function (this: Element) {
    const el = this as HTMLElement;
    if (el.dataset.cols) return rect(0, 0, Number(el.dataset.cols) * CH);
    const first = el.firstChild && el.style.position !== 'absolute' ? layout(el).get(el.firstChild)?.[0] : undefined;
    return rect(first?.x ?? 0, first?.line ?? 0, (el.textContent ?? '').length * CH);
  });
}
