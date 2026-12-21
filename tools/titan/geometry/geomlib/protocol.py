# Provenance: tools/titan/results/wave55-plan/geometry-gate.py lines 98, 110 and 141-151
# (blob 4fe13399c1dba144fd08bf4bf8abcfbecc6ab195), unchanged.
"""geomlib.protocol — how the gate reads a probe's stdout (the line protocol).

A probe
prints one line per (key, platform) that starts with the key (some prefix a
run id) and ENDS in an exact verdict string; the gate takes the LAST line that
names the key. Probes that print several lines per key depend on that order.
Stdlib only.
"""
import os
import re


def norm(s):
    """Collapse whitespace runs (probes pad their columns with spaces)."""
    return re.sub(r'\s+', ' ', s.strip())


def script_of(cmd):
    """The probe's file name: the first `*.py` token of its cmd (the cmd
    starts with the pinned interpreter, `<python> -B`)."""
    return os.path.basename(next(t for t in cmd.split() if t.endswith('.py')))


def find_line(lines, key):
    """Every line naming `key`: its tokens appear contiguously starting at one
    of the first 3 token offsets of the line."""
    kt = key.split()
    hits = []
    for l in lines:
        t = l.split()
        for i in range(0, min(3, max(0, len(t) - len(kt) + 1))):
            if t[i:i + len(kt)] == kt:
                hits.append(l); break
    return hits


def verdict(hits, want, contains):
    """(verdict, line) for one key before the residual read: UNMEASURED when no
    line names the key or any naming line says MISSING; else PASS iff the last
    line ends in the expected string and holds `contains` (when given)."""
    if not hits or any('MISSING' in h for h in hits):
        return 'UNMEASURED', (hits[-1] if hits else '(no line)')
    line = hits[-1]
    ok = line.endswith(norm(want)) and (not contains or contains in line)
    return ('PASS' if ok else 'FAIL'), line
