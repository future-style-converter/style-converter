// tools/titan/pointer-actions-shim.mjs — wave 58: the mouse for tests that move it.
//
// The corpus mirror has no /resources/testdriver*.js, so `new test_driver.Actions()` threw, `reftest-wait` never cleared
// and css-view-transitions/hit-test-*-element shipped the boxes from BEFORE their transition (a yellow and a red square
// where the reference is green). WPT's runner turns the queued actions into real input; here they go to puppeteer's own
// mouse, so `:hover` and hit testing are the browser's.
//
// COVERED: pointerMove (page coordinates or `origin: element`, from its centre), pointerDown/Up, pause, and the
// addPointer/addTick bookkeeping, for one mouse. Any other action makes `send()` reject, so the test never settles and
// the caller bails as it did before: a half-driven page is never taken for the real one.

const BINDING = '__titanPointer';

/** PAGE SCRIPT, installed at document start. */
export const POINTER_ACTIONS_SHIM = `(function(){
  function Actions(){ this.queue = []; }
  function push(kind){ return function(){
    this.queue.push({ kind: kind, args: Array.prototype.slice.call(arguments) }); return this; }; }
  ['pointerMove','pointerDown','pointerUp','pause'].forEach(function(k){ Actions.prototype[k] = push(k); });
  ['addPointer','addTick','setPointer'].forEach(function(k){ Actions.prototype[k] = function(){ return this; }; });
  ['keyDown','keyUp','scroll','addKeyboard','addWheel'].forEach(function(k){ Actions.prototype[k] = push('unsupported ' + k); });
  Actions.prototype.send = async function(){
    for (const step of this.queue) {
      let [x, y, options] = step.args;
      const origin = step.kind === 'pointerMove' ? (options || {}).origin : null;
      if (origin instanceof Element) {
        const r = origin.getBoundingClientRect();
        x += r.left + r.width / 2; y += r.top + r.height / 2;
      } else if (origin === 'pointer') { step.kind = 'unsupported origin pointer'; }
      await window.${BINDING}(step.kind, Number(x) || 0, Number(y) || 0);
    }
  };
  window.test_driver = window.test_driver || {};
  window.test_driver.Actions = Actions;
})();`;

/** Does this page ask for it? Only then is anything installed, so every other page loads as before. */
export function usesPointerActions(html) {
  return /\btest_driver\s*\.\s*Actions\b/.test(String(html ?? ''));
}

/** Perform one queued step with the page's mouse. Exported for the pins. */
export async function performPointerStep(mouse, kind, x, y) {
  if (kind === 'pointerMove') return mouse.move(x, y);
  if (kind === 'pointerDown') return mouse.down();
  if (kind === 'pointerUp') return mouse.up();
  if (kind === 'pause') return new Promise((r) => setTimeout(r, x));   // its one argument is the duration in ms
  throw new Error(`test_driver.Actions: ${kind}`);
}

/** Install before navigation. */
export async function installPointerActions(page, html) {
  if (!usesPointerActions(html)) return;
  await page.exposeFunction(BINDING, (kind, x, y) => performPointerStep(page.mouse, kind, x, y));
  await page.evaluateOnNewDocument(POINTER_ACTIONS_SHIM);
}
