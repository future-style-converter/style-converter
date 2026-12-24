# Provenance: tools/titan/results/wave55-plan/residual-read.py lines 43 and 59-80
# (blob 5f37efd912b3ac8cc854c83ca22d4306b61509bd), copied verbatim.
"""geomlib.classes — the colour classes and palette the residual read names.

Each
predicate is the one a probe reads pixel for pixel (the comment names the lane
of the plan that introduced it); the thresholds must stay byte-equal, or a
recorded OK cell can turn FAIL. A later wave adds classes from its specs data
module (PRED / PALETTE dicts there), never by editing these.

numpy is needed only to CALL a predicate (the residual engine imports numpy
itself, and only once both captures of a cell exist). The class NAMES are
read without it: the specs check (geomlib.residual.check_specs) refuses an
undeclared class or a redefined one before any probe runs, on CI too.
"""
import contextlib

try:
    import numpy as np
except ImportError:          # names only: every predicate below looks np up when called, never at import
    np = None

# Tolerances: measured minima 0 / 0 / 0 / 14 (fix-r6.zones.out.txt section 4)
# plus one rounding step; FLAT is the cbb probe's +-10.
NEUTRAL_TOL, RAMP_TOL, SEG_TOL, BOX_TOL, FLAT_TOL = 2, 3, 3, 14, 10


def near(c, t=FLAT_TOL):
    """A predicate: every channel within t of colour c (a flat palette colour)."""
    return lambda a: (np.abs(a - np.array(c, np.int16)) <= t).all(axis=2)


PRED = {
    'white': lambda a: (a == 255).all(axis=2),                                                        # the canvas
    'green': lambda a: (a[..., 0] < 8) & (np.abs(a[..., 1] - 128) < 8) & (a[..., 2] < 8),           # L2 strict green
    'red': lambda a: (a[..., 0] > 200) & (a[..., 1] < 80) & (a[..., 2] < 80),                       # L2 fail ink (red)
    'pink': lambda a: (a[..., 0] > 240) & (np.abs(a[..., 1] - 127) < 12) & (a[..., 2] > 240),       # L2 fail ink (backdrop pink)
    'blue66': near((102, 204, 255)), 'grey204': near((204, 204, 204)), 'yellowFF': near((255, 255, 0)),   # cbb run colours
    'green3': lambda a: (a[..., 0] < 60) & (a[..., 1] > 100) & (a[..., 2] < 60),                    # L3 stack squares
    'magenta': lambda a: (a[..., 0] > 200) & (a[..., 1] < 80) & (a[..., 2] > 200),                  # L3 dyn child
    'yellow3': lambda a: (a[..., 0] > 200) & (a[..., 1] > 200) & (a[..., 2] < 80),                  # L3 yellow parents / boxes
    'blue3': lambda a: (a[..., 2] > 150) & (a[..., 0] < 120) & (a[..., 1] < 120),                   # L3 bidi runs
    'teal': lambda a: (a[..., 0] <= 40) & (a[..., 1] >= 100) & (a[..., 1] <= 160) & (a[..., 2] >= 100) & (a[..., 2] <= 160),
    'yellow6': lambda a: (a[..., 0] >= 200) & (a[..., 1] >= 200) & (a[..., 2] <= 80),               # L6 [X] fills
    'red6': lambda a: (a[..., 0] >= 200) & (a[..., 1] <= 60) & (a[..., 2] <= 60),                   # L6 [PO] menus
    'core': lambda a: a.max(axis=2) < 110,                                                            # L1 line segmentation
    'dark': lambda a: a.sum(axis=2) < 300,                                                            # L4 band segmentation
    'neutral': lambda a: (a.max(axis=2) - a.min(axis=2)) <= NEUTRAL_TOL,                              # a grey (black text AA)
}
PALETTE = {'white': (255, 255, 255), 'green': (0, 128, 0), 'pink': (255, 127, 255), 'red': (255, 0, 0), 'blue66': (102, 204, 255),
           'grey204': (204, 204, 204), 'yellowFF': (255, 255, 0), 'black': (0, 0, 0), 'blueFF': (0, 0, 255), 'lime': (0, 255, 0),
           'magentaFF': (255, 0, 255)}     # the dotted outline of L6's two [X] safe cells (named for the record; their corners read by identity)


def extend(pred=None, palette=None):
    """Add a wave's own classes (from its specs data module). A name that is
    already defined is refused: redefining a class would silently change
    every recorded cell that reads it. Both tables are checked before either
    is touched, so a refused call leaves the classes as they were."""
    pairs = ((PRED, pred or {}), (PALETTE, palette or {}))
    clash = sorted(n for table, extra in pairs for n in set(extra) & set(table))
    if clash:
        raise ValueError('residual specs redefine existing colour classes %s' % clash)
    for table, extra in pairs:
        table.update(extra)


@contextlib.contextmanager
def extended(pred=None, palette=None):
    """extend() for the length of a with-block, then the names it added are
    taken out again, so the tables are as they were before (a specs module's
    classes never outlive the read that uses them)."""
    extend(pred, palette)
    try:
        yield
    finally:
        for table, extra in ((PRED, pred or {}), (PALETTE, palette or {})):
            for n in extra:
                table.pop(n)
