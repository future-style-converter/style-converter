# Provenance: emit() of tools/titan/results/wave55-plan/counter-suffix-rows.geometry.py
# (blob ef37fa11ded64dbf0198f9db88662150c9d2e6cb) and verdict(selfcheck=) of positioned-parent-slot.geometry.py
# (blob 5c9d91424623fc0cdb331cfa60f3d474fdcd3428), generalised so the self-check is set per line.
"""lanekit.probe — the line protocol a geometry probe speaks to the geometry gate.

A probe prints one line per (key, capture):
    <key> <label> <facts> → GEOMETRY OK
    <key> <label> <facts> → GEOMETRY WRONG (<why>)
    <key> <label> MISSING <path>
and exits 1 iff a SELF-CHECK line (the ref row; for [W] keys the web row) is
WRONG — a probe whose own ruler fails cannot judge the platforms. Every probe
re-implemented this with a module-global flag (`ref_failed` / `selfcheck_failed`)
and a label rule of its own; Probe holds it once. The gate (geomlib.protocol)
reads the lines, so the spelling here is fixed. Stdlib only.
"""
import sys


class Probe:
    """Collects verdict lines; exit_code() is 1 iff a self-check line was WRONG."""

    def __init__(self, selfcheck_labels=('ref',), out=None):
        self.selfcheck_labels = tuple(selfcheck_labels)
        self.out = out
        self.selfcheck_failed = False

    def _print(self, line):
        print(line, file=self.out or sys.stdout)

    def emit(self, key, label, facts, why=None, selfcheck=None):
        """Print one verdict line. `why` None / '' / [] is OK; a list is joined with '; '. The line counts as a
        self-check when `selfcheck` says so, or (selfcheck None) when its label is a self-check label."""
        if isinstance(why, (list, tuple)):
            why = '; '.join(why)
        head = ' '.join(x for x in (key, '%-8s' % label if label else '', facts) if x)
        self._print(head + ' → ' + ('GEOMETRY OK' if not why else 'GEOMETRY WRONG (%s)' % why))
        is_check = (label in self.selfcheck_labels) if selfcheck is None else bool(selfcheck)
        if is_check and why:
            self.selfcheck_failed = True
        return not why

    def missing(self, key, label, path=''):
        """A capture that is not on disk: the gate reads the key as UNMEASURED, never as a pass."""
        self._print(' '.join(x for x in (key, '%-8s' % label if label else '', 'MISSING', path) if x))

    def exit_code(self):
        """1 iff a self-check line was WRONG, else 0."""
        return 1 if self.selfcheck_failed else 0
