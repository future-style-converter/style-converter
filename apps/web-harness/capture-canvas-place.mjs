// capture-canvas-place.mjs — where a composed page's canvas stands on the capture page (wave 60).
//
// A reference picture is its page alone, rendered from y = 0 in a 358 x 568 window (capture-browser-ref.mjs). The
// capture page stacks one canvas per test, and two things leaked from that stack into the picture:
//
//   1. A canvas of 1831.75 px puts the next one a quarter of a pixel off the grid. Chrome snaps every line of text and
//      every box edge to whole device pixels, so rows of the page landed one pixel up or down of the reference: a page
//      with nothing wrong in it scored 0.87, and the score hung on which pages stood ABOVE it.
//   2. The window was 390 x 844, so `100vh` was 844 px of a page whose reference has 568.

/** The 16 px band round the picture, on both sides: capture-browser-ref.mjs CANVAS_PAD_PX. */
const FRAME_PX = 16;
/** capture-browser-ref.mjs REF_RENDER_MIN_HEIGHT; the test holds the two together. */
const COMPOSED_WINDOW_HEIGHT = 568;
/** The window of the per-component capture, the one both phones pin (390 x 844). */
const COMPONENT_WINDOW_HEIGHT = 844;

/** The browser window for a capture run: the reference's own for composed pages, the phones' for single components. */
export function captureWindow(captureWidth, wptComposed) {
  return wptComposed
    ? { width: captureWidth - 2 * FRAME_PX, height: COMPOSED_WINDOW_HEIGHT, deviceScaleFactor: 1 }
    : { width: captureWidth, height: COMPONENT_WINDOW_HEIGHT, deviceScaleFactor: 1 };
}

/** Runs in the page: push each canvas down to the next whole pixel, top to bottom. Returns how many moved. */
export function inPageCanvasesOnWholePixels() {
  let moved = 0;
  for (const canvas of document.querySelectorAll('[data-capture-canvas]')) {
    // Read after the canvases above have moved: each one shifts all that follow.
    const top = canvas.getBoundingClientRect().top + window.scrollY;
    const off = Math.ceil(top - 0.001) - top;
    if (off <= 0.001) continue;
    canvas.style.marginTop = `${(parseFloat(getComputedStyle(canvas).marginTop) || 0) + off}px`;
    moved += 1;
  }
  return moved;
}
