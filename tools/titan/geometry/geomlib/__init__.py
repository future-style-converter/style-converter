# Provenance: tools/titan/results/wave53-plan/geometry_common.py and the engine half of
# tools/titan/results/wave55-plan/residual-read.py (blob shas in each module's header).
"""tools/titan/geometry/geomlib — the shared pixel library of the geometry gate.

Why it exists: every wave copied its geometry helpers into its own folder
(the per-wave geometry_common.py, then the residual engine inside the per-wave
residual-read.py), and each copy found runs and refs from its own file
location, so it could not move. This package holds ONE copy, with every
path passed in (run dirs from gate_common.resolve_run, refs from a tree root).

Modules (stdlib unless marked):
    captures         capture / ref path layout (section-runner naming)
    pixels           PIL primitives seeded from geometry_common.py (PIL lazily)
    classes          colour classes + palette of the residual read (numpy)
    residual_engine  the residual read on two arrays (numpy, PIL)
    residual         spec loading + the per-cell read; imports the engine only
                     when both captures exist, so a plan whose residual cells
                     are MISSING runs without numpy (CI)
    cli              the CLIs' one catch-all (an unplanned error: exit 2, one line)

Frozen per-wave probes keep importing their own geometry_common.py: porting a
probe onto this package is out of scope for v1 (CONTRACT.md section 3).
"""
