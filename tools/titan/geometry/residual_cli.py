#!/usr/bin/env python3
# tools/titan/geometry/residual_cli.py — the residual read of declared cells on one run pair, standalone.
#
# Why: the gate applies the residual read to every gating / tally key, but a lane re-deriving a zone, or a reader
# checking one cell, wants the read alone. Wave 55 had that as residual-read.py's __main__, inside a file that also held
# the wave's declarations; here the declarations come from --residual-specs (a per-wave data module) and the runs from
# gate_common.resolve_run (--runs-root, this tree, $TITAN_RUNS_ROOT).
#
# Provenance: tools/titan/results/wave55-plan/residual-read.py lines 349-361 (blob
# 5f37efd912b3ac8cc854c83ca22d4306b61509bd). The output line per cell and the exit codes are that file's, so a wave-55
# read-out is byte-identical (geometry.test.mjs runs both on the same inputs).
#
# Usage: residual_cli.py <run> --base <base> --residual-specs <file.py> [--runs-root <dir>] [cell ...]
#   every declared cell (sorted) when no cell is named. Exit 0 all OK; 1 any cell not OK; 2 usage error, an absent
#   run / base, an unusable specs file, or any error nobody planned for (geomlib.cli: one line on stderr).
#   Read-only: writes nothing.
import os, sys

HERE = os.path.dirname(os.path.realpath(__file__))     # realpath: a symlinked launch must still find its siblings
sys.path.insert(0, os.path.dirname(HERE))              # tools/titan -> gate_common
sys.path.insert(0, HERE)                               # tools/titan/geometry -> geomlib
import gate_common                                     # noqa: E402
from geomlib.residual import Residual, load_specs, SpecsError      # noqa: E402
from geomlib.captures import run_id                     # noqa: E402  the canonical run id
from geomlib import cli                                 # noqa: E402  the one catch-all: an unplanned error is exit 2, one line

USAGE = 'usage: residual_cli.py <run> --base <base> --residual-specs <file.py> [--runs-root <dir>] [cell …]  (every declared cell by default)'


def main(argv):
    a, vals = list(argv), {}
    for name in ('--base', '--residual-specs', '--runs-root'):
        if name in a:
            i = a.index(name)
            if i + 1 >= len(a) or a[i + 1].startswith('--'):
                raise gate_common.UsageError(f'{name} given without a value')
            if not a[i + 1].strip():                   # an unset shell variable: never silently dropped
                raise gate_common.UsageError(f'{name} given an empty value')
            vals[name] = a[i + 1]; del a[i:i + 2]
    if not a or '--base' not in vals or '--residual-specs' not in vals:
        raise gate_common.UsageError('give a run, --base <base> and --residual-specs <file.py>')
    if any(x.startswith('--') for x in a):
        raise gate_common.UsageError(f'unknown flag {next(x for x in a if x.startswith("--"))}')
    run, cells, base = a[0], a[1:], vals['--base']
    try:
        ns = load_specs(vals['--residual-specs'])
    except SpecsError as e:                            # absent / not Python / unusable declarations: exit 2, no traceback
        raise gate_common.UsageError(str(e))
    resolve = lambda r: gate_common.resolve_run(r, vals.get('--runs-root'))
    res = Residual(ns['SPECS'], ns.get('WINDOWS_ALSO', ()), resolve, {k: ns.get(k) for k in ('PRED', 'PALETTE')})
    # An unresolved run or base is refused naming the roots searched (the frozen read printed one MISSING line per
    # cell and exit 1, without saying where it looked; no record pins that).
    run_dir = gate_common.require_run(run, vals.get('--runs-root'))
    base_dir = gate_common.require_run(base, vals.get('--runs-root'))
    # The base is labelled by its canonical id (`vs <id>`), as in the gate's record: a path, `x/` or an alias of the
    # base reads and prints what its id does (outside every runs root: its own dir name).
    base_label = run_id(base_dir, gate_common.runs_roots(vals.get('--runs-root'))) or os.path.basename(os.path.abspath(base_dir))
    bad = 0
    for c in cells or sorted(res.specs):
        r = res.read(run_dir, base_dir, base_label, c)
        bad += r['state'] != 'OK'
        print(f'{c:78} {r["state"]:8} {r["line"]}')
    return 1 if bad else 0


def guarded(argv):
    """main(), with a usage error or refusal printed under the usage line (exit 2)."""
    try:
        return main(argv)
    except gate_common.UsageError as e:
        print(f'{USAGE}\n  REFUSED — {e}', file=sys.stderr)
        return 2


if __name__ == '__main__':
    sys.exit(cli.run(guarded, sys.argv[1:]))
