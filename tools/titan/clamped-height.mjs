// tools/titan/clamped-height.mjs — wave 58 lane L11: heights measured without the clamp.
//
// The browser that measures a page does not know the unprefixed `line-clamp`, so it lays out every line and the used
// height it reports includes the lines the clamp removes (css-overflow-4 §5: content after the clamp takes no space). A
// page baked by first-fragment-bake.mjs carries these used heights as declarations, and the runtimes then drew the
// lines the clamp should hide inside a box that was high enough for them (css-overflow block-ellipsis-007/-008/-009).
//
// The page as written tells the two apart: the fixture made from the source has a `height` only where the author wrote
// one. So on the clamped element, on the boxes around it and on the boxes inside it, a height the source does not have
// is taken away; the runtimes measure these boxes themselves.

const CLAMPED = (props) => /^\s*\d+\b/.test(String(props?.['line-clamp'] ?? ''));

/** Is there a clamped element in this component or below it? */
const holdsClamp = (c) => CLAMPED(c.properties) || Object.values(c.children ?? {}).some(holdsClamp);

/**
 * Delete the measured heights that count clamped lines. `baked` and `authored` are the `components` maps of the baked
 * fixture and of the one made from the source; `baked` is changed. Returns the names of the changed components.
 */
export function dropClampedHeights(baked, authored) {
  const dropped = [];
  const walk = (components, twins, inClamp) => {
    for (const [name, c] of Object.entries(components ?? {})) {
      const twin = twins?.[name];
      const concerned = inClamp || holdsClamp(c);
      // Without a twin (a box the rewrite made) or on a box that is not a block of lines, the height stays.
      const block = c.properties?.display === undefined || c.properties.display === 'block';
      if (concerned && block && twin && twin._tag === c._tag && c.properties?.height !== undefined
        && twin.properties?.height === undefined && c._role !== 'line-break') {
        delete c.properties.height;
        dropped.push(name);
      }
      if (concerned) walk(c.children, twin?.children, inClamp || CLAMPED(c.properties));
    }
  };
  walk(baked, authored, false);
  return dropped;
}
