# Provenance: tools/titan/results/wave55-plan/residual-read.py read() and also_pics()
# (blob 5f37efd912b3ac8cc854c83ca22d4306b61509bd).
"""geomlib.residual — the per-cell residual read, with per-wave specs as data.

The result dicts
and their `line` texts are that file's, byte for byte (the gate's JSON record
and stdout embed them).

Why a separate stdlib module: the gate must refuse undeclared cells and print
MISSING without decoding a picture, so this module decides NO SPEC / MISSING
on paths alone and imports the numpy engine only when both captures exist.
That keeps every gate path that never decodes a picture runnable on CI.

The specs data module (one per wave; the lane's fixtures/geometry/ holds the
first one) is plain Python executed in its own namespace. It
must define SPECS = {cell: spec}; it may define WINDOWS_ALSO = ['<run>:<cell>']
(decided device pictures used as window sources) and PRED / PALETTE (extra
colour classes, added to geomlib.classes for the length of each read).
"""
import os

from .captures import cell_path, split_cell, CAPTURE_DIRS


class SpecsError(ValueError):
    """A specs data module that cannot be used: missing, not Python, or a
    declaration the engine would crash on. The CLIs turn it into exit 2
    (missing / unusable input), never a traceback with the gate's exit 1."""


def load_specs(path):
    """Execute a specs data module and check it; return its namespace (dict).
    Compiled from source each time (no import, so no __pycache__ beside the
    data file). Every failure is a SpecsError naming the file."""
    try:
        with open(path, encoding='utf-8') as fh:
            src = fh.read()
    except (OSError, UnicodeDecodeError) as e:   # absent, a directory, unreadable, not text
        raise SpecsError('residual specs %s cannot be read (%s)' % (path, e.__class__.__name__))
    ns = {'__file__': os.path.abspath(path), '__name__': 'residual_specs'}
    try:
        exec(compile(src, path, 'exec'), ns)      # the file is a tracked per-wave data module the caller named
    except (Exception, SystemExit) as e:          # a syntax error, a raise or a sys.exit() inside the module: unusable
        raise SpecsError('residual specs %s failed to load (%s: %s)' % (path, e.__class__.__name__, e))
    if not isinstance(ns.get('SPECS'), dict):
        raise SpecsError('%s defines no SPECS dict' % path)
    try:
        problems = check_specs(ns)
    except Exception as e:                        # a declaration of a type check_specs did not foresee (a list where a
        raise SpecsError('residual specs %s cannot be checked (%s: %s)' % (   # name goes, an int where a list goes)
            path, e.__class__.__name__, e))
    if problems:
        raise SpecsError('residual specs %s are unusable: %s' % (path, '; '.join(problems[:5])
                                                                 + ('; …%d more' % (len(problems) - 5) if len(problems) > 5 else '')))
    return ns


# The declaration schema residual_engine.read_arrays reads (spec keys and zone component shapes).
_SPEC_KEYS = {'zone', 'ink', 'vacate', 'aa', 'palette', 'windows'}
_AA = (None, 'neutral', 'ramp', 'box', 'segment')


def _box(v, nullable_end=False):
    """(x0, y0, x1, y1) of ints (bands may leave x1 / y1 open with None)."""
    ok = isinstance(v, (tuple, list)) and len(v) == 4
    return ok and all(isinstance(x, int) or (nullable_end and i >= 2 and x is None) for i, x in enumerate(v))


def _cell_ok(cell):
    """A residual cell must name '<section>/<test> <platform>' with a capture platform (cell_path would crash)."""
    try:
        sec, test, plat = split_cell(cell)
    except (ValueError, AttributeError):
        return False
    return bool(sec and test) and plat in CAPTURE_DIRS


def check_specs(ns):
    """Problems (strings) that would make the engine crash or silently misread
    AFTER the probes ran: an unparseable cell, an unknown spec key (a typo
    would change a read without a word), a missing `zone` / `ink`, a class or
    palette name that is not defined, a malformed zone / window, a PRED /
    PALETTE that redefines a class, a WINDOWS_ALSO entry that is not
    '<run>:<cell>'. Stdlib: class names come from geomlib.classes, which
    imports without numpy."""
    from . import classes
    out = []
    extra_pred, extra_pal = ns.get('PRED') or {}, ns.get('PALETTE') or {}
    if not isinstance(extra_pred, dict) or not isinstance(extra_pal, dict):
        return ['PRED / PALETTE must be dicts']
    clash = sorted((set(extra_pred) & set(classes.PRED)) | (set(extra_pal) & set(classes.PALETTE)))
    if clash:
        out.append('PRED / PALETTE redefine existing colour classes %s' % clash)
    out += ['PRED %r is not callable' % n for n, f in sorted(extra_pred.items()) if not callable(f)]
    out += ['PALETTE %r is not an (r, g, b) of ints' % n for n, c in sorted(extra_pal.items())
            if not (isinstance(c, (tuple, list)) and len(c) == 3 and all(isinstance(x, int) for x in c))]
    preds, pals = set(classes.PRED) | set(extra_pred), set(classes.PALETTE) | set(extra_pal)
    for cell, spec in sorted(ns['SPECS'].items(), key=lambda kv: str(kv[0])):
        where = 'SPECS[%r]' % (cell,)
        if not isinstance(cell, str) or not _cell_ok(cell):
            out.append('%s: a cell is "<section>/<test> <%s>"' % (where, '|'.join(CAPTURE_DIRS))); continue
        if not isinstance(spec, dict):
            out.append('%s is not a dict' % where); continue
        out += ['%s: unknown key %r' % (where, k) for k in sorted(set(spec) - _SPEC_KEYS)]
        out += ['%s: no %r' % (where, k) for k in ('zone', 'ink') if not isinstance(spec.get(k), list)]
        names = list(spec.get('ink') or []) + list(spec.get('vacate') or [])
        for c in spec.get('zone') or []:
            kind = c[0] if isinstance(c, (tuple, list)) and c else None
            if kind == 'mask' and len(c) == 3 and isinstance(c[1], (list, tuple)) and isinstance(c[2], int):
                names += list(c[1])
            elif kind == 'bands' and len(c) == 5 and isinstance(c[1], str) and _box(c[2], True) and all(isinstance(x, int) for x in c[3:]):
                names.append(c[1])
            elif not (kind == 'rect' and len(c) == 2 and _box(c[1])):
                out.append('%s: zone component %r is not mask / bands / rect' % (where, c))
        out += ['%s: class %r is not defined (geomlib.classes PRED or the module\'s PRED)' % (where, n)
                for n in names if n not in preds]
        aa = spec.get('aa')
        if aa not in _AA:
            out.append('%s: aa %r is not one of %s' % (where, aa, _AA[1:]))
        if aa in ('ramp', 'box', 'segment') and not isinstance(spec.get('palette'), list):
            out.append('%s: aa %r needs a palette list' % (where, aa))
        out += ['%s: palette colour %r is not defined' % (where, n) for n in (spec.get('palette') or []) if n not in pals]
        if not isinstance(spec.get('windows', []), list) or not all(_box(w) for w in spec.get('windows', [])):
            out.append('%s: windows must be a list of (x0, y0, x1, y1)' % where)
    for src in ns.get('WINDOWS_ALSO', ()) or ():
        if not (isinstance(src, str) and ':' in src and src.split(':', 1)[0] and _cell_ok(src.split(':', 1)[1])):
            out.append('WINDOWS_ALSO entry %r is not "<run>:<cell>"' % (src,))
    return out


class Residual:
    """The residual read of a run pair, cached per cell (every key of a cell
    shares one read, as in the frozen gate).

    specs        {cell: spec} (empty when no specs file was given)
    also         ['<run>:<cell>'] window sources (WINDOWS_ALSO)
    resolve      run id -> run dir or None (gate_common.resolve_run bound to
                 the caller's roots); a source run that does not resolve is
                 skipped, exactly as the frozen also_pics() skipped a missing
                 capture (a FOLLOW-UP would make that MISSING)
    extra        optional {'PRED': ..., 'PALETTE': ...} classes to add
    """

    def __init__(self, specs, also=(), resolve=None, extra=None):
        self.specs, self.also, self.resolve = specs, list(also), resolve or (lambda r: None)
        self.extra = extra or {}
        self._cache, self._engine = {}, None

    def engine(self):
        """The numpy engine, imported on first real read."""
        if self._engine is None:
            from . import residual_engine
            self._engine = residual_engine
        return self._engine

    def also_paths(self, cell):
        """Existing capture paths of the decided pictures recorded for `cell`."""
        out = []
        for src in self.also:
            r, c = src.split(':', 1)
            d = self.resolve(r) if c == cell else None
            if d and os.path.exists(cell_path(d, c)):
                out.append(cell_path(d, c))
        return out

    def read(self, run_dir, base_dir, base_label, cell):
        """dict(state OK / FAIL / MISSING / NO SPEC, the three counts, a
        printable line). run_dir / base_dir may be None (unresolved run)."""
        key = (run_dir, base_dir, cell)
        if key not in self._cache:
            self._cache[key] = self._read(run_dir, base_dir, base_label, cell)
        return self._cache[key]

    def _read(self, run_dir, base_dir, base_label, cell):
        spec = self.specs.get(cell)
        if spec is None:
            return {'state': 'NO SPEC', 'line': f'residual: no declared zone for {cell}'}
        cp = cell_path(run_dir, cell) if run_dir else None
        bp = cell_path(base_dir, cell) if base_dir else None
        c_ok, b_ok = bool(cp and os.path.exists(cp)), bool(bp and os.path.exists(bp))
        if not c_ok or not b_ok:
            return {'state': 'MISSING', 'line': f'residual: capture MISSING ({"run" if not c_ok else "base"} {cell})'}
        eng = self.engine()
        also = [eng.rgb(p) for p in self.also_paths(cell)] if spec.get('windows') else []
        from . import classes
        # The wave's extra classes exist only for the length of this read: registered for good, a second Residual or a
        # second load_specs() of the same module in one process (a library caller) would be refused as a redefinition.
        with classes.extended(self.extra.get('PRED'), self.extra.get('PALETTE')):
            o, v, n, _ = eng.read_arrays(eng.rgb(cp), eng.rgb(bp), spec, also=also)
        ok = o == 0 and v == 0 and n == 0
        why = (f'residual: {o} px differ from {base_label} OUTSIDE the declared change zone, {v} vacated px not background, {n} non-class px '
               f'inside it (each must be 0: paint the key\'s reads never see)')
        return {'state': 'OK' if ok else 'FAIL', 'outside': o, 'vacated': v, 'nonClass': n,
                'line': f'residual 0 / 0 / 0 vs {base_label}' if ok else why}
