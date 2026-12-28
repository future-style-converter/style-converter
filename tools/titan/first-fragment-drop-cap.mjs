// tools/titan/first-fragment-drop-cap.mjs — `initial-letter` as the float it looks like (wave 60).
//
// WHY. `p::first-letter { initial-letter: 3 }` makes a letter three lines high (css-inline-3 §3). Only the pseudo-element
// takes the property, so the <span> that first-fragment-bake.mjs writes for the letter stayed as small as the text, the
// picture check refused the page, and every runtime drew a plain first letter. The size and the place follow from the
// lines: the top of a capital stands level with the capitals of the first line, its foot on the last line it covers (§3.4). A
// floated box with that font size and line height is the same picture, and floats are what all three runtimes lay out.
//
// Both functions run INSIDE the page, on window.__ff; neither may use a name from outside itself.

/** While the rules still apply: which hosts have such a letter, and over how many lines. */
export function readInitialLetters() {
  window.__ff.initial = new Map();
  for (const rule of window.__ff.rules.filter((r) => r.kind === 'first-letter')) {
    for (const el of document.querySelectorAll(rule.host)) {
      const [size, sink] = getComputedStyle(el, '::first-letter').initialLetter?.split(/\s+/).map(Number) ?? [];
      if (size > 1) window.__ff.initial.set(el, { size, sink: sink || Math.floor(size) });
    }
  }
}

/** Once the letters' values are read: add the float to them. */
export function sizeInitialLetters(letters) {
  const ff = window.__ff;
  const pen = document.createElement('canvas').getContext('2d');
  const measure = (cs, family, weight, style) => {
    pen.font = `${style ?? cs.fontStyle} ${weight ?? cs.fontWeight} 100px ${family ?? cs.fontFamily}`;
    const m = pen.measureText('H');
    return { up: m.fontBoundingBoxAscent / 100, down: m.fontBoundingBoxDescent / 100, cap: m.actualBoundingBoxAscent / 100 };
  };
  for (const [el, { size, sink }] of ff.initial) {
    const values = ff.hostValues.get(el);
    const cs = getComputedStyle(el);
    const px = parseFloat(cs.fontSize);
    const text = measure(cs), letter = measure(cs, values['font-family'], values['font-weight'], values['font-style']);
    const line = parseFloat(cs.lineHeight) || (text.up + text.down) * px;
    const font = ((size - 1) * line + text.cap * px) / letter.cap;
    // The foot of the letter in its box: on the baseline of the line it sinks to.
    const foot = (sink - 1) * line + (line - (text.up + text.down) * px) / 2 + text.up * px;
    const leading = 2 * (foot - letter.up * font) + (letter.up + letter.down) * font;
    // Its box is as wide as its ink (§3.5): the white beside the glyph hangs out on the left and is cut on the right.
    const glyph = pen.measureText(letters.find((l) => ff.els[l.host] === el)?.text ?? 'H');
    const bearing = (-glyph.actualBoundingBoxLeft / 100) * font;
    const margin = parseFloat(values['margin-left']) || 0;
    delete values['initial-letter'];
    Object.assign(values, { 'margin-left': `${(margin - bearing).toFixed(2)}px`, width: `${((glyph.actualBoundingBoxRight / 100) * font).toFixed(2)}px`,
      float: 'left', display: 'block', 'font-size': `${font.toFixed(2)}px`,
      'line-height': `${Math.max(0, leading).toFixed(2)}px`, height: `${(sink * line).toFixed(2)}px` });
  }
  return ff.initial.size;
}
