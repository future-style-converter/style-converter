// tools/titan/settled-animation.mjs — two small additions to the static keyframe
// sampler (extract-fixture.mjs sampleKeyframesAnimation), wave 56 L3 U3.
//
// THE MEASURED DEFECT. css-view-transitions/animation-name-ua-prefix declares
//     animation: -ua-view-transition-fade-out .001s forwards;
// on a red box and expects a blank page. Chromium knows the name; the phones got
// the raw declaration and painted the red box (0.957 on both). The sampler had
// two reasons to pass: it knew only the author's own `@keyframes`, and it asks
// for the same value at t = 0 and at the end of the capture window, which a one
// millisecond fade cannot give although it is long over before any capture.
//
// This file imports nothing from the extractor; the sampler passes in what is
// needed.

/** Latest end, in ms after the document's timeline starts, for which an
 *  animation counts as over before the picture. The reference capture waits for
 *  load, fonts, then 50 + 50 ms and two frames (capture-browser-ref.mjs), so 50
 *  leaves at least a factor of two. */
export const SETTLED_BEFORE_CAPTURE_MS = 50;

/** The keyframes the UA style sheet defines for every document
 *  (css-view-transitions-1, "User agent style sheet"), in parseKeyframes' frame
 *  shape. Only the fade-out: its twin `-ua-view-transition-fade-in` is
 *  `from { opacity: 0 }` alone, so at its end the element shows its own value and
 *  there is nothing to write. A null prototype keeps names like `constructor`
 *  from resolving. */
const UA_KEYFRAMES = Object.freeze(Object.assign(Object.create(null), {
  '-ua-view-transition-fade-out': [{ offset: 1, props: { opacity: '0' } }],
}));

/** Frames for an animation name: the author's block wins over the UA's, as the
 *  later origin does for `@keyframes` (css-animations-1 §3). */
export function framesFor(name, authorKeyframes) {
  return authorKeyframes[name] ?? UA_KEYFRAMES[name];
}

/** Does every animation run on the document's clock? Only `auto` does; `none`
 *  never plays, and scroll(), view(), a name or var() are not known to be time. */
export function runsOnTime(props) {
  return Object.entries(props)
    .filter(([key]) => key.toLowerCase() === 'animation-timeline')
    .every(([, value]) => String(value).split(',').every((t) => t.trim().toLowerCase() === 'auto'));
}

/**
 * The value an animation holds at capture time because it already ENDED and
 * fills forwards, as `{ property: value }`, or null when that is not proved.
 *
 * `anim` is parseAnimationDecl's record with a delay >= 0 and direction normal
 * (the sampler has checked both). At the end of a whole number of iterations the
 * progress is 1 (Web Animations §4.8.4), so the value is the 100 % keyframe's,
 * whatever the easing. A property without a 100 % value ends on the element's
 * own value, which the sampler cannot know, so it refuses the whole animation.
 *
 * `props` are the element's declarations, read for `animation-timeline` only: the
 * argument above is about TIME, and a scroll or view timeline stands at 0 % in an
 * unscrolled page however short the duration is (scroll-animations-1 §4).
 */
export function settledAnimationBake(anim, frames, nonAnimatable, props = {}) {
  if (!runsOnTime(props)) return null;                            // progress is not time
  if (anim.paused) return null;                                   // never advances, so never ends
  if (anim.fill !== 'forwards' && anim.fill !== 'both') return null;   // no value after the end
  // A half iteration would end on an interpolated value; `infinite` never ends.
  if (!Number.isInteger(anim.iterations) || anim.iterations < 1) return null;
  const end = anim.delayMs + anim.durationMs * anim.iterations;
  if (!(end <= SETTLED_BEFORE_CAPTURE_MS)) return null;           // may still run at capture time
  const baked = {};
  for (const frame of frames) {
    for (const prop of Object.keys(frame.props)) {
      if (nonAnimatable.has(prop)) continue;                      // ignored in keyframes (§4)
      const last = frames.find((f) => f.offset === 1 && prop in f.props);
      if (!last) return null;                                     // ends on the unknown own value
      baked[prop] = last.props[prop];
    }
  }
  return Object.keys(baked).length ? baked : null;                // nothing animatable at all
}
