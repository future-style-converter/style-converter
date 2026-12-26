// tools/titan/settled-constant.mjs — three additions to the static keyframe
// sampler (extract-fixture.mjs sampleKeyframesAnimation), wave 58 L17.
//
// THE DEFECTS. css-cascade/important-prop runs `from, to { background: #f00;
// color: green; border-color: green }` for ever on a square whose
// `background-color: green` is `!important`. One iteration ends exactly at the
// end of the capture window, so the sample was refused, and all three runtimes
// drew the red border. css-cascade/revert-layer-010 has `to { width:
// revert-layer }`, which no two values can be mixed with.

import { runsOnTime } from './settled-animation.mjs';

/** Has the animation a value at `tMs`? True in the active phase and in a filled
 *  before or after phase (Web Animations §4.8.4). `anim` is parseAnimationDecl's record. */
function hasEffectAt(anim, tMs) {
  const local = (anim.paused ? 0 : tMs) - anim.delayMs;
  if (local < 0) return anim.fill === 'backwards' || anim.fill === 'both';
  if (local < anim.durationMs * anim.iterations) return true;
  return anim.fill === 'forwards' || anim.fill === 'both';
}

/** The values of an animation that says the same in every keyframe, or null.
 *  Such an animation shows them at every moment it has an effect, whatever its
 *  direction, easing and iteration, so only the window has to be checked. Each
 *  property needs its own 0 % and 100 % frame: without one the element's own
 *  value takes part (css-animations-1 §4). */
export function constantAnimationBake(anim, frames, nonAnimatable, windowMs, props = {}) {
  if (!runsOnTime(props) || !hasEffectAt(anim, 0) || !hasEffectAt(anim, windowMs)) return null;
  const baked = {};
  for (const frame of frames) {
    for (const [prop, value] of Object.entries(frame.props)) {
      if (nonAnimatable.has(prop)) continue;                       // ignored in keyframes (§4)
      if (prop in baked && baked[prop] !== value) return null;     // it moves
      baked[prop] = value;
    }
  }
  const names = Object.keys(baked);
  const ends = names.every((p) => [0, 1].every((o) => frames.some((f) => f.offset === o && p in f.props)));
  return names.length > 0 && ends ? baked : null;
}

/** The frames with `revert-layer` replaced by what it stands for. In a keyframe
 *  it rolls back to the author origin (css-cascade-5 §7.3), that is to the
 *  element's own cascaded value. Without one it stays, and the sampler refuses. */
export function revertedFrames(frames, props) {
  const stands = (p, v) => (v.toLowerCase() === 'revert-layer' && props[p] !== undefined ? props[p] : v);
  return frames.map((f) => (Object.values(f.props).some((v) => v.toLowerCase() === 'revert-layer')
    ? { ...f, props: Object.fromEntries(Object.entries(f.props).map(([p, v]) => [p, stands(p, v)])) }
    : f));
}

/** Write sampled values over a bag, then the `!important` declarations again:
 *  they win over animations (css-cascade-5 §6.1). Re-inserted at the end, so an
 *  important longhand also wins over a sampled shorthand that holds it. */
export function assignSampled(props, baked, important = []) {
  const kept = important.filter((name) => name in props).map((name) => [name, props[name]]);
  Object.assign(props, baked);
  for (const [name, value] of kept) { delete props[name]; props[name] = value; }
}
