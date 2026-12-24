// Between numbers: what the page, its light and the TV work their places out with.
export const clamp = (v, from = 0, to = 1) => Math.min(to, Math.max(from, v));
export const mix = (a, b, t) => a + (b - a) * t;

/** A group's buttons from their widths at `rest`, `gap` apart: one `lit` (0…1) grows by `grow`, and the others give it the
    room (core/designsystem/ButtonGroup.kt). */
export function group(rest, lit, { gap, grow }) {
  const all = lit.reduce((sum, v) => sum + v, 0);
  let x = 0;
  return rest.map((width, i) => {
    const place = { x, width: width + grow * (rest.length > 1 ? lit[i] - (all - lit[i]) / (rest.length - 1) : lit[i]) };
    x += place.width + gap;
    return place;
  });
}
