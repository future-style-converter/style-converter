# Provenance: tools/titan/results/wave55-plan/counter-suffix-rows.census.py (blob 45d5f3ff2ff6b3b973df9e360ff84ef37b50a464)
# for runs / cells / wire; counter-suffix-rows.geometry.py emit() for probe (see each module's header).
"""tools/titan/lanekit — the Python half of the lane kit (the JS half is tools/titan/lanekit.mjs).

Why it exists: a wave lane's Python census or probe re-derived, per lane and per
wave, where run <id> lives (ROOT = four folders above the script), how to walk a
run's per-test IR, how to read a declaration off the wire, and — in one census —
the scorer's cell idiom, hand-ported from score-gate.mjs. This package holds one
copy of each, with every path an argument, so a lane script keeps its lane logic.

Modules (all stdlib, so the whole package and its tests run on CI):
    runs    run dir lookup (gate_common.resolve_run), the per-test IR walk, the
            stem <-> scorer-key mapping, and cells() — the scorer idiom, pinned
            to score-gate.mjs loadRun by a parity test in lanekit.test.mjs
    wire    declaration readers (first / last data, keyword, inherited lookup)
    probe   the geometry-probe line protocol (emit a verdict line, the self-check
            exit code)
    main    the one top-level catch-all for a lane script (geomlib.cli.run)

Pixels are NOT here: a probe imports them from tools/titan/geometry/geomlib.
Import it by putting tools/titan on sys.path, then `import lanekit`.
"""
