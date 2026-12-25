// tools/titan/bidi-weak-rtl-run.mjs — wave 56 lane L5 unit U2, second half: a
// right-to-left run that no text stack can order from its own characters.
//
// THE DEFECT, measured (css-text/bidi/empty-span-001, drawn by the SwiftUI
// runtime in a Catalyst raster): the last piece of `1;234;56א;` in an RTL
// paragraph is the logical string `1;`, painted `;1`. It holds a digit and a
// semicolon and no letter, so only the PARAGRAPH direction puts the semicolon
// on the left (UAX#9 N2). The bake states that direction (`direction: rtl`),
// and web and Compose honour it; SwiftUI's Text takes its base direction from
// the first strong letter, finds none, and painted `1;`.
//
// THE RULE: such a run leaves as one run per glyph, each at the place Chromium
// painted it. One glyph has no order to get wrong. A run with a letter of
// either direction is untouched, whatever neutrals ride along: an RTL letter
// orders them, and an LTR letter in a right-to-left run is the planner's
// override guard's business (runDirectionConflict declines the test).
//
// Pure and dependency-free: groupCharRuns passes its own kept items.

/**
 * One run per inked glyph. `items` are the run's characters in logical order,
 * `{ c, r: {x,y,w,h} | null }`; the caller has established that the run is
 * right-to-left and holds no letter. Output is groupCharRuns' shape.
 */
export function splitWeakRtlRun(items) {
  const pieces = [];
  for (const { c, r } of items) {
    // A boxless character (a combining mark) stays with the glyph before it.
    if (!r) { if (pieces.length) pieces.at(-1).text += c; continue; }
    // An interior space is not ink; the gap is already in the coordinates.
    if (/^\s$/.test(c)) continue;
    pieces.push({
      text: c,
      // No order inside one glyph — but a mirrored character (a bracket) is
      // drawn FLIPPED at an RTL level, so it must keep stating the level.
      dir: /\p{Bidi_Mirrored}/u.test(c) ? 'rtl' : null,
      x: r.x, y: r.y, width: r.w, height: r.h,
    });
  }
  return pieces;
}
