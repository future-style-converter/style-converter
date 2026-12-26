// tools/titan/clearing-break.mjs — a clearing `<br>` that only ends a box says
// `clear` on the box that shows it. Wave 58 L17.
//
// THE HOLE. A break inside a block pushes the END of that block below the
// floats (CSS 2.1 §9.5.2, §10.6.3). The native runtimes read `clear` from the
// block beside the floats, not from a line inside it, so the four
// CSS2/floats-clear/floats-clear-multicol pages with `<br clear="all">` drew
// their orange line in the first column instead of the third.
//
// THE RULE. Where nothing of the pushed part can be seen, "the end moves down"
// and "the next edge that shows starts lower" are the same picture:
//   A. a block that holds only the break and has no edge above it: the block
//      itself clears, so its bottom border lands below the floats (…-000);
//   B. a block that holds only floats and then the break, and paints nothing:
//      the block after it clears (…-001).
// Both need a float beside the box that is taller than the line the break
// ends, else that line decides. Anything unproven is left as it is.

const LINE_PX = 20;                                       // the pinned line box of plain 16px text
const TEXT_SIZE = /^(font|line-height$|zoom$|writing-mode$)/;
const NO_CLEAR_BESIDE = /^(clear|float|position|display|margin|column-span|grid|order)/;

const kidsOf = (c) => Object.values(c.children ?? {});
const isPlain = (c) => !c._text && !c._runs && !c._pseudo;
const isClearingBreak = (c) => c._tag === 'br' && ['left', 'right', 'both'].includes(c.properties?.clear);
/** Only declarations that move and paint nothing, plus those `also` allows. */
const onlyHas = (c, also) => Object.keys(c.properties ?? {}).every((k) => k === 'width' || k === 'color' || also?.test(k));

/** The px height of a plain floated box, else 0. */
function floatPx(c, clear) {
  const p = c.properties ?? {};
  if (!['left', 'right'].includes(p.float) || p.clear !== undefined || p.position !== undefined) return 0;
  if (clear !== 'both' && clear !== p.float) return 0;
  const m = /^(\d+(?:\.\d+)?)px$/.exec(p.height ?? '');
  return m ? Number(m[1]) : 0;
}

/** Does `box` hold floats only, from its top edge on, one of them taller than a line? */
function onlyTallFloats(floats, clear) {
  return floats.length > 0 && floats.every((f) => ['left', 'right'].includes(f.properties?.float))
    && floats.some((f) => floatPx(f, clear) >= LINE_PX);
}

function move(br, target) {
  target.properties = { ...target.properties, clear: br.properties.clear };
  delete br.properties.clear;
}

/** One level of siblings; returns how many breaks were moved. */
function hoistAmong(siblings) {
  let moved = 0;
  siblings.forEach((box, i) => {
    const kids = kidsOf(box), br = kids.at(-1);
    if (!br || !isClearingBreak(br) || !isPlain(box)) return;
    const clear = br.properties.clear, floats = kids.slice(0, -1), before = siblings[i - 1], after = siblings[i + 1];
    if (floats.length === 0) {                            // A
      const beside = before && isPlain(before) && onlyHas(before, /^background/) && onlyTallFloats(kidsOf(before), clear);
      if (beside && onlyHas(box, /^border-bottom/)) { move(br, box); moved++; }
    } else if (onlyHas(box) && onlyTallFloats(floats, clear)) { // B
      const open = after && after._tag !== 'br' && !Object.keys(after.properties ?? {}).some((k) => NO_CLEAR_BESIDE.test(k));
      if (open) { move(br, after); moved++; }
    }
  });
  return moved;
}

/** Moves the `clear` of such breaks, in place; returns how many. */
export function hoistClearingBreaks(components) {
  const walk = (c, plain) => {
    const p = c.properties ?? {};
    if (!plain || Object.keys(p).some((k) => TEXT_SIZE.test(k))) return 0;  // another line height: not provable here
    const kids = kidsOf(c);
    // `clear` counts between blocks only, not between the items of a flex or grid container.
    const blocks = p.display === undefined || ['block', 'flow-root', 'inline-block', 'list-item'].includes(p.display);
    return (blocks && isPlain(c) ? hoistAmong(kids) : 0) + kids.reduce((n, k) => n + walk(k, true), 0);
  };
  return Object.values(components ?? {}).reduce((n, c) => n + walk(c, true), 0);
}
