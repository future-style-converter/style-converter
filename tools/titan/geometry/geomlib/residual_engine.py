# Provenance: tools/titan/results/wave55-plan/residual-read.py lines 54-56 and 155-330
# (blob 5f37efd912b3ac8cc854c83ca22d4306b61509bd), the engine only. The per-cell declarations
# moved to a per-wave specs data module (tools/titan/fixtures/geometry/wave55_residual_specs.py).
"""geomlib.residual_engine — the RESIDUAL read on one pair of pictures (numpy).

The per-cell declarations (SPECS / WINDOWS / WINDOWS_ALSO) were wave data
mixed into the frozen engine file; they now live in a per-wave specs data
module. One change of
shape: the decided device pictures of a cell (WINDOWS_ALSO) are passed in as
arrays by the caller instead of being looked up under a fixed runs root.

What the read is (the frozen file's header, condensed): with d = capture !=
base pixel for pixel, at tolerance 0,
    outside    d outside the cell's declared change zone (zone() on both
               pictures, plus the recorded windows);
    vacated    d where the base's class ink was, that is not background / a
               declared vacate class, or touches class ink that did not move;
    non-class  d inside the zone that is neither background, a declared ink
               class, nor the declared anti-aliasing; plus any second
               connected change inside one recorded window.
Every fixed wave-55 picture reads 0 / 0 / 0; the read only ever turns a
probe's PASS into FAIL.
"""
import numpy as np

from .classes import PRED, PALETTE, RAMP_TOL, SEG_TOL, BOX_TOL, near


def rgb(path):
    """int16 [y, x, 3] of a capture (the caller checked it exists)."""
    from PIL import Image                     # PIL only where a picture is decoded
    return np.asarray(Image.open(path).convert('RGB')).astype(np.int16)


def grow(m, g):
    """8-neighbour dilation by g px."""
    o = m.copy()
    for _ in range(g):
        p = o.copy(); p[1:] |= o[:-1]; p[:-1] |= o[1:]; p[:, 1:] |= o[:, :-1]; p[:, :-1] |= o[:, 1:]
        p[1:, 1:] |= o[:-1, :-1]; p[1:, :-1] |= o[:-1, 1:]; p[:-1, 1:] |= o[1:, :-1]; p[:-1, :-1] |= o[1:, 1:]; o = p
    return o


def row_bands(m, gap):
    """[(top, bottom)] of the rows of m holding a True pixel, blank runs > gap
    rows splitting (the numpy twin of pixels.bands)."""
    rows, out, cur, blank = m.any(axis=1), [], None, 0
    for y in range(m.shape[0]):
        if rows[y]:
            cur = [y, y] if cur is None else [cur[0], y]; blank = 0
        elif cur is not None:
            blank += 1
            if blank > gap:
                out.append(cur); cur = None; blank = 0
    return out + ([cur] if cur is not None else [])


def zone(a, comps, with_rects):
    """The declared zone of one picture. Rects count only on the capture side:
    they are change zones, not ink the base had."""
    H, W, _ = a.shape
    z = np.zeros((H, W), bool)
    for c in comps:
        if c[0] == 'mask':                    # ('mask', [classes], grow)
            m = np.zeros((H, W), bool)
            for n in c[1]:
                m |= PRED[n](a)
            z |= grow(m, c[2])
        elif c[0] == 'bands':                 # ('bands', pred, box, pad, gap): the probe's row bands
            _, pred, (x0, y0, x1, y1), pad, gap = c
            x1, y1 = W if x1 is None else min(W, x1), H if y1 is None else min(H, y1)
            m = np.zeros((H, W), bool); m[y0:y1, x0:x1] = PRED[pred](a)[y0:y1, x0:x1]
            for t, b in row_bands(m, gap):
                z[max(0, t - pad):min(H, b + pad + 1), x0:x1] = True
        elif c[0] == 'rect' and with_rects:   # ('rect', box): a recorded rectangle
            x0, y0, x1, y1 = c[1]; z[y0:y1, x0:x1] = True
    return z


def _classed(a, names):
    m = np.zeros(a.shape[:2], bool)
    for n in names:
        m |= PRED[n](a)
    return m


def _flat(a, names):
    m = np.zeros(a.shape[:2], bool)
    for n in names:
        m |= near(PALETTE[n])(a)
    return m


def _box_aa(a, b, names):
    """An anti-aliased ARC pixel: bordered by >= 2 distinct flat palette
    classes among its 8 neighbours on the capture, its colour inside the
    per-channel box (+-BOX_TOL) of every palette class present within 2 px on
    the capture OR the base (Android's clip AA mixes the hidden layer, so the
    box is the local palette of both pictures)."""
    H, W, _ = a.shape
    lab = np.full((H, W), -1, np.int16)
    for i, n in enumerate(names):
        lab[near(PALETTE[n])(a)] = i
    p = np.pad(lab, 1, constant_values=-1)
    pres = np.zeros((len(names), H, W), bool)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dy or dx:
                nb = p[1 + dy:1 + dy + H, 1 + dx:1 + dx + W]
                for i in range(len(names)):
                    pres[i] |= nb == i
    cols = np.array([PALETTE[n] for n in names], np.int16)
    lo = np.full((H, W, 3), 999, np.int16); hi = np.full((H, W, 3), -999, np.int16)
    for i, n in enumerate(names):
        sel = grow(near(PALETTE[n])(a) | near(PALETTE[n])(b), 2)
        lo[sel] = np.minimum(lo[sel], cols[i]); hi[sel] = np.maximum(hi[sel], cols[i])
    inbox = ((a >= lo - BOX_TOL) & (a <= hi + BOX_TOL)).all(axis=2)
    return (pres.sum(axis=0) >= 2) & inbox


def _segment(a, names, tol):
    """A colour within L1 <= tol of the segment between two palette colours
    (a colour and white included): an AA blend."""
    ok = np.zeros(a.shape[:2], bool)
    cols = [np.array(PALETTE[n], float) for n in names]
    af = a.astype(float)
    for i in range(len(cols)):
        for j in range(i + 1, len(cols)):
            p, d = cols[i], cols[j] - cols[i]
            t = np.clip(((af - p) * d).sum(axis=2) / (d * d).sum(), 0.0, 1.0)
            ok |= np.abs(af - (p + t[..., None] * d)).sum(axis=2) <= tol
    return ok


def _persistent(C, B, comps):
    """The 'mask' classes' ink present on BOTH pictures at the same pixel."""
    m = np.zeros(C.shape[:2], bool)
    for c in comps:
        if c[0] == 'mask':
            for n in c[1]:
                m |= PRED[n](C) & PRED[n](B)
    return m


def _components(m):
    """8-connected component labels of a bool mask (0 = background) and the count."""
    lab = np.zeros(m.shape, np.int32); n = 0; H, W = m.shape
    for y0, x0 in zip(*np.nonzero(m)):
        if lab[y0, x0]:
            continue
        n += 1; st = [(y0, x0)]; lab[y0, x0] = n
        while st:
            y, x = st.pop()
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    yy, xx = y + dy, x + dx
                    if 0 <= yy < H and 0 <= xx < W and m[yy, xx] and not lab[yy, xx]:
                        lab[yy, xx] = n; st.append((yy, xx))
    return lab, n


def read_arrays(C, B, spec, also=()):
    """(outside, vacated, non-class) px of capture C against base B under one
    cell's declaration, and the three masks. `also`: the cell's decided device
    pictures (arrays); inside a recorded window a pixel equal to one of them
    is accepted whatever its colour (the frozen file's WINDOWS_ALSO rule,
    applied only when the spec has windows)."""
    if C.shape != B.shape:                    # a size change: every pixel counts as outside
        n = int(C.shape[0] * C.shape[1])
        return n, 0, 0, None
    win = np.zeros(C.shape[:2], bool)
    for x0, y0, x1, y1 in spec.get('windows', []):
        win[y0:y1, x0:x1] = True
    zc, zb = zone(C, spec['zone'], True) | win, zone(B, spec['zone'], False)
    d = (C != B).any(axis=2)
    outside = d & ~(zc | zb)
    # vacated: only background (or a declared vacate class) may show where the
    # base's class ink left, and never beside class ink that stayed (a hole).
    vacated = d & zb & ~zc & (~_classed(C, ['white'] + spec.get('vacate', [])) | grow(_persistent(C, B, spec['zone']), 1))
    ok = _classed(C, ['white'] + spec['ink'])
    aa = spec.get('aa')
    if aa == 'neutral':
        ok |= PRED['neutral'](C)
    elif aa == 'ramp':
        ok |= _segment(C, ['white'] + spec['palette'], RAMP_TOL)
    elif aa in ('box', 'segment'):
        inwin = _flat(C, spec['palette']) | (_box_aa(C, B, spec['palette']) if aa == 'box' else _segment(C, spec['palette'], SEG_TOL))
        ok |= win & inwin
    if spec.get('windows'):
        for S in also:
            if S.shape == C.shape:
                ok |= win & (C == S).all(axis=2)
    nonclass = d & zc & ~ok
    # a recorded window holds ONE connected change: a second component inside
    # it is paint the unit does not draw
    for x0, y0, x1, y1 in spec.get('windows', []):
        lab, n = _components(d[y0:y1, x0:x1])
        if n > 1:
            sizes = np.bincount(lab.ravel())[1:]
            stray = (lab > 0) & (lab != 1 + int(np.argmax(sizes)))
            nonclass[y0:y1, x0:x1] |= stray
    return int(outside.sum()), int(vacated.sum()), int(nonclass.sum()), (outside, vacated, nonclass)
