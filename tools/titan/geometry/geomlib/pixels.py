# Provenance: copied from tools/titan/results/wave53-plan/geometry_common.py
# (blob 3b0f84da8d199d209df336e2d4205405f3d24c4c).
"""geomlib.pixels — the PIL pixel primitives the geometry probes share.

load, dark, orange, bands, bbox, near — with geometry_common's semantics, so a probe ported onto this module
(future work) reads the same numbers. What changed: PIL is imported inside
load() instead of at module import, so the stdlib parts of the package stay
importable on CI.
"""
import os


def load(path):
    """RGB image + pixel accessor, or (None, None) when the capture is missing
    (the caller prints MISSING, which the gate reads as UNMEASURED)."""
    if not os.path.exists(path):
        return None, None
    from PIL import Image                     # lazily: only a real read needs PIL
    im = Image.open(path).convert('RGB')
    return im, im.load()


def dark(p):
    """Text ink: black / near-black on white (sum < 300 keeps antialiased cores)."""
    return p[0] + p[1] + p[2] < 300


def orange(p):
    """CSS `orange` (255,165,0) as the wave-53 briefs measured it: r>200, 120<g<200, b<80."""
    return p[0] > 200 and 120 < p[1] < 200 and p[2] < 80


def bands(px, x0, x1, y0, y1, pred, gap=1):
    """Vertical bands of rows holding at least one pixel matching `pred` inside
    [x0,x1)x[y0,y1). Blank runs longer than `gap` rows split a band.
    Returns [(top, bottom, xmin, xmax)]."""
    out, cur = [], None
    blank = 0
    for y in range(y0, y1):
        xs = [x for x in range(x0, x1) if pred(px[x, y])]
        if xs:
            if cur is None:
                cur = [y, y, min(xs), max(xs)]
            else:
                cur[1] = y; cur[2] = min(cur[2], min(xs)); cur[3] = max(cur[3], max(xs))
            blank = 0
        elif cur is not None:
            blank += 1
            if blank > gap:                   # the gap is exceeded: close the band
                out.append(tuple(cur)); cur = None; blank = 0
    if cur is not None:
        out.append(tuple(cur))
    return out


def bbox(px, w, h, pred, region=None):
    """Bounding box (x0, y0, x1, y1) and count of pixels matching `pred`,
    optionally inside region (x0, y0, x1, y1); (None, 0) when none match."""
    rx0, ry0, rx1, ry1 = region or (0, 0, w, h)
    xs0 = ys0 = 10 ** 9; xs1 = ys1 = -1; n = 0
    for y in range(ry0, ry1):
        for x in range(rx0, rx1):
            if pred(px[x, y]):
                n += 1
                xs0 = min(xs0, x); xs1 = max(xs1, x); ys0 = min(ys0, y); ys1 = max(ys1, y)
    return (None if n == 0 else (xs0, ys0, xs1, ys1)), n


def near(a, b, tol):
    """|a-b| <= tol for scalars, element-wise for equal-length sequences."""
    if isinstance(a, (list, tuple)):
        return len(a) == len(b) and all(abs(x - y) <= tol for x, y in zip(a, b))
    return abs(a - b) <= tol
