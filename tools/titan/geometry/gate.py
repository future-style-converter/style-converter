#!/usr/bin/env python3
# tools/titan/geometry/gate.py — the geometry gate (a wave's R6 / revert rule 4 as one executable read-out), shared.
#
# Why it exists: each wave copied its runner into its own plan folder (wave54-plan/geometry-gate.py, then
# wave55-plan/geometry-gate.py) because the copy found its plan, its runs and its residual engine from its own location.
# This is ONE copy with all of those passed in: the plan by --exp / --wave (no default), the base by --base or the plan's
# `base`, runs through gate_common.resolve_run (--runs-root, this tree, $TITAN_RUNS_ROOT), the tree the probes run in by
# --tree-root / $TITAN_TREE_ROOT, and the residual declarations by --residual-specs (or the plan's
# geometryGate.residualSpecs) — a per-wave data module, not engine code.
#
# Provenance: tools/titan/results/wave55-plan/geometry-gate.py (blob 4fe13399c1dba144fd08bf4bf8abcfbecc6ab195), whose
# semantics are kept: verdicts PASS / FAIL / UNMEASURED / NOT PROBED, classes gating / withdrawn / control / report, the
# STALE / interpreter / keyCells / undeclared-residual refusals, the residual read that only turns PASS into FAIL or
# UNMEASURED, --self-test, the stdout read-out and the JSON record (an interface: adjudicate.mjs reads run / base /
# rows[].script / key / verdict; final-analysis scripts recompute R6 from gatingFail / selfCheckFail / gatingUnmeasured).
# `run` / `base` (and the summary line) carry the CANONICAL run id however the run was typed — score-gate records ids and
# adjudicate's GEOMETRY PAIR guard compares the strings; refusals print the run as typed.
# The read-out of a wave-55 run is byte-identical to the frozen copy's on the same inputs (geometry.test.mjs).
#
# Frozen probes are spawned AS THEY ARE: each plan cmd runs under nice -n 19 with cwd = the tree root (a tree, or a
# scratch mirror, holding the probes, tools/titan/runs and tools/wpt/refs), handed the run dir's own name; the gate refuses
# (exit 2) when <tree root>/tools/titan/runs/<name> is not the dir it resolved — both halves must read one run.
#
# Exit: 0 every in-scope gating key PASSes; 1 a gating FAIL or a probe self-check failure; 2 usage error / refusal /
# STALE plan / an absent run or base / an unreadable plan, specs module, tree root or --json path (checked before
# any probe runs) / no key in scope measured / any error nobody planned for (geomlib.cli: one line on stderr, never a
# traceback); 3 no gating FAIL but a gating key is UNMEASURED. --self-test: 0 iff every gating key FAILs, every control
# PASSes and every report key FAILs.
import json, os, subprocess, sys

HERE = os.path.dirname(os.path.realpath(__file__))     # realpath: a symlinked launch must still find its siblings
sys.path.insert(0, os.path.dirname(HERE))              # tools/titan -> gate_common
sys.path.insert(0, HERE)                               # tools/titan/geometry -> geomlib
import gate_common                                     # noqa: E402
from geomlib.residual import Residual, load_specs, SpecsError      # noqa: E402
from geomlib.plancheck import load_plan, problems as plan_problems   # noqa: E402
from geomlib.protocol import norm, script_of, find_line, verdict as read_verdict   # noqa: E402
from geomlib.captures import run_id      # noqa: E402  the canonical run id (records never carry a spelling)
from geomlib import cli                                 # noqa: E402  the one catch-all: an unplanned error is exit 2, one line

USAGE = ('usage: gate.py <run> (--exp <expectations.json> | --wave <NN>) [--base <run>] [--lanes L1,L4] [--sections a,b] '
         '[--json out.json] [--tree-root <dir>] [--runs-root <dir>] [--residual-specs <file.py>] [--self-test]')


def refuse_usage(msg):
    """A usage error no record pins: usage + REFUSED on stderr, exit 2 (gate-common runMain wording)."""
    print(f'{USAGE}\n  REFUSED — {msg}', file=sys.stderr)
    sys.exit(2)


def main():
    """The whole gate; every exit is a planned sys.exit, and anything else reaches geomlib.cli.run (exit 2, one line)."""
    args = sys.argv[1:]

    def opt(name, default=None):
        """Pop `--name value` from args; a flag without a value — or with an empty one, the mark of an unset shell
        variable (`--base "$BASE"`) — is a usage error (exit 2), never silently eaten or replaced by a default."""
        if name in args:
            i = args.index(name)
            if i + 1 >= len(args) or args[i + 1].startswith('--'):
                refuse_usage(f'{name} given without a value')
            if not args[i + 1].strip():
                refuse_usage(f'{name} given an empty value')
            val = args[i + 1]; del args[i:i + 2]; return val
        return default

    def flag(name):
        """Pop a bare `--name` switch."""
        if name in args:
            args.remove(name); return True
        return False

    base_opt = opt('--base')
    only = opt('--lanes')
    sections_opt = opt('--sections')
    json_out = opt('--json')
    exp_opt = opt('--exp')
    wave_opt = opt('--wave')
    tree_opt = opt('--tree-root')
    runs_root = opt('--runs-root')
    specs_opt = opt('--residual-specs')
    self_test = flag('--self-test')
    if len(args) != 1 or args[0].startswith('--'):
        print(USAGE, file=sys.stderr)
        sys.exit(2)
    run = args[0]
    # The plan as the caller typed it (CONTRACT §2: a path in output is never printed resolved; --wave prints the
    # repo-relative plan path it stands for).
    plan_shown = exp_opt or f'tools/titan/results/wave{wave_opt}-plan/expectations.json'
    try:
        exp_path = gate_common.plan_path(exp=exp_opt, wave=wave_opt)
    except gate_common.UsageError as e:
        refuse_usage(f'plan not found: {plan_shown}' if str(e).startswith('plan not found') else str(e))
    # A plan the gate cannot read (not JSON, a directory, keys missing or of the wrong type) is a missing input: exit 2
    # before any probe runs, never a traceback with exit 1 (the gating-FAIL code).
    EXP, _why = load_plan(exp_path)
    if EXP is None:
        refuse_usage(f'the plan {plan_shown} {_why}')
    _shape = plan_problems(EXP)
    if _shape:
        refuse_usage(f'the plan {plan_shown} is not a geometry plan this gate can read: ' + '; '.join(_shape[:5]))
    # --base: the flag, else the plan's `base`; never a literal default (that default is what forced a copy per wave).
    base = base_opt or EXP.get('base')
    if not base or not isinstance(base, str):
        refuse_usage(f'no --base given and the plan {plan_shown} has no "base" key')
    if tree_opt and not os.path.isdir(tree_opt):
        refuse_usage(f'--tree-root {tree_opt} is not a directory')
    TREE = gate_common.resolve_tree_root(tree_opt)
    resolve = lambda r: gate_common.resolve_run(r, runs_root)
    # --json is tried before any probe runs (a record that cannot be written must not cost a read-out): opening it for
    # append covers every reason at once — no dir, read-only dir or file, a dir — writes no byte, and is undone if new.
    if json_out:
        existed = os.path.exists(json_out)
        try:
            open(json_out, 'a', encoding='utf-8').close()
        except OSError as e:
            refuse_usage(f'--json {json_out} cannot be written ({e.__class__.__name__})')
        if not existed:
            os.remove(json_out)
    # A base equal to the run (every base-relative read compares a picture with itself) or without captures is refused
    # (stdout, exit 2), except the identity pair under --self-test.
    if base == run and not self_test:
        print(f'REFUSED — --base {base} is the run itself: every base-relative read (L1 glyphs, L6 [X], L3 / L5 [C] / [K], L4 crop) would compare '
              'the picture with itself and pass; read against the opening run (the plan\'s base) — only --self-test reads the pre-fix identity pair')
        sys.exit(2)
    BASE_DIR = resolve(base)
    if not BASE_DIR:
        print(f'REFUSED — --base {base} has no sections/ directory (looked under: {", ".join(gate_common.runs_roots(runs_root))}): '
              'no base capture can be read')
        sys.exit(2)
    # An absent run is refused like an absent base (the frozen runner read it as MISSING everywhere and could pass
    # vacuously or blame controls for pictures that do not exist; no record pins that output).
    RUN_DIR = resolve(run)
    if not RUN_DIR:
        print(f'REFUSED — run {run} has no sections/ directory (looked under: {", ".join(gate_common.runs_roots(runs_root))}): '
              'no capture can be read')
        sys.exit(2)
    # The identity refusal compares the run dirs themselves (device + inode), not the spellings: `wave-x/`, a path, a
    # symlink, or a letter-case spelling on a case-insensitive volume is the same picture set as `wave-x`.
    if not self_test and os.path.samefile(RUN_DIR, BASE_DIR):
        print(f'REFUSED — --base {base} is the run itself ({run} resolves to the same run dir): every base-relative read would '
              'compare the picture with itself and pass; read against the opening run (the plan\'s base) — only --self-test '
              'reads the pre-fix identity pair')
        sys.exit(2)

    def probe_id(label, given, run_dir):
        """The id a frozen probe is handed AND the run's canonical id in every record line (JSON run / base, the summary,
        the residual label): probes find runs under <tree root>/tools/titan/runs/, the gate resolved `given` through
        gate_common, and both halves must read the SAME dir — so the name under which the tree's runs/ holds it
        (geomlib.captures.run_id: an id, a path, `x/`, an alias all give the id score-gate records)."""
        name = run_id(run_dir, [os.path.join(TREE, 'tools', 'titan', 'runs')])
        if name:
            return name
        seen = os.path.join(tree_opt or TREE, 'tools', 'titan', 'runs')          # the tree root as the caller typed it
        print(f'REFUSED — {label} {given} is not a run the probes can read: they read runs from {seen} (the tree root), where '
              f'{os.path.basename(run_dir)} is absent or another dir: pass a --tree-root whose tools/titan/runs holds this run')
        sys.exit(2)

    RUN_ID, BASE_ID = probe_id('run', run, RUN_DIR), probe_id('--base', base, BASE_DIR)
    SECTIONS = set(sections_opt.split(',')) if sections_opt else None
    # An empty or unknown scope is a refusal, never "0 keys — PASS 0".
    _key_secs = {c.split('/')[0] for l in EXP['lanes'].values() for pr in l.get('geometryProbes', []) for c in pr.get('keyCells', {}).values()}
    _run_secs = set(os.listdir(os.path.join(RUN_DIR, 'sections'))) if RUN_DIR else set()
    _bad_secs = sorted(x for x in (SECTIONS or ()) if x not in _key_secs and x not in _run_secs)
    _bad_lanes = [x for x in (only.split(',') if only else []) if not x.strip() or not any(l.startswith(x) for l in EXP['lanes'])]
    _bad_secs += ['(empty entry)'] if sections_opt is not None and any(not x.strip() for x in sections_opt.split(',')) else []
    if _bad_secs or _bad_lanes or (only is not None and not only.strip()) or (sections_opt is not None and not sections_opt.strip()):
        print(f'REFUSED — unknown scope: --sections {_bad_secs or "-"} (neither a key\'s section nor a section of {run}); --lanes {_bad_lanes or "-"} '
              f'(a prefix of no lane in {sorted(EXP["lanes"])}): an empty scope would read as a vacuous pass')
        sys.exit(2)
    # The residual declarations: --residual-specs, else the plan's geometryGate.residualSpecs (relative to the tree root).
    specs_file = specs_opt or (os.path.join(TREE, EXP['geometryGate']['residualSpecs'])
                               if (EXP.get('geometryGate') or {}).get('residualSpecs') else None)
    try:
        _ns = load_specs(specs_file) if specs_file else {'SPECS': {}}
    except SpecsError as e:                      # absent, not Python, or a declaration the engine would crash on: exit 2
        print(f'REFUSED — {e}')
        sys.exit(2)
    RESIDUAL = Residual(_ns['SPECS'], _ns.get('WINDOWS_ALSO', ()), resolve, {k: _ns.get(k) for k in ('PRED', 'PALETTE')})
    TALLY_KEYS = {tuple(k.split(' ', 1)) for part in ('full', 'part', 'paintOrderOnly') for e in (EXP.get('pictureCorrectTally') or {}).get(part, [])
                  for k in e['keys']}
    residual = lambda cell: RESIDUAL.read(RUN_DIR, BASE_DIR, BASE_ID, cell)   # labelled by the canonical base id
    section_of_key = lambda probe, key: probe['keyCells'][key].split('/')[0]

    # STALE guard: a gating key that still needs a unit probeDecisions lists as reverted means the plan was not regenerated.
    reverted = {(d['lane'], d['unit']) for d in ((EXP.get('probeDecisions') or {}).get('reverted') or [])}
    stale, off_interp = [], []
    for lane_id, lane in EXP['lanes'].items():
        for probe in lane.get('geometryProbes', []):
            if not probe['cmd'].startswith(EXP['interpreter'] + ' '):
                off_interp.append(f'{lane_id} {probe["cmd"]}')
            missing = set(probe['expect']) - set(probe.get('keyCells', {}))
            if missing:
                off_interp.append(f'{lane_id} {script_of(probe["cmd"])}: keys without keyCells {sorted(missing)[:3]}')
            for key, spec in probe.get('gating', {}).items():
                needs = set(probe.get('requires', {}).get(key) or spec.split('|'))
                stale += [f'{lane_id} {key} needs {u}' for u in needs if (lane_id, u) in reverted]
    if stale:
        print('STALE expectations.json — gating keys of reverted units (re-run plan-build.py):\n  ' + '\n  '.join(stale))
        sys.exit(2)
    if off_interp:
        print(f'REFUSED — probe cmds off the pinned interpreter `{EXP["interpreter"]}` or keys without a section (C14 / C15):\n  ' + '\n  '.join(off_interp))
        sys.exit(2)
    # Every gating and tally key carries the residual read — a key whose cell has no declared change zone is a refusal.
    undeclared = sorted({f'{lane_id} {script_of(pr["cmd"])} {k} ({pr["keyCells"][k]})' for lane_id, lane in EXP['lanes'].items()
                         for pr in lane.get('geometryProbes', []) for k in pr['expect']
                         if (k in pr.get('gating', {}) or (script_of(pr['cmd']), k) in TALLY_KEYS) and pr['keyCells'][k] not in RESIDUAL.specs})
    if undeclared:
        print(f'REFUSED — gating / tally keys without a residual declaration ({os.path.basename(specs_file) if specs_file else "no --residual-specs"} SPECS):\n  '
              + '\n  '.join(undeclared))
        sys.exit(2)

    report, gating_fail, selfcheck_fail, not_probed = [], 0, 0, 0
    for lane_id, lane in EXP['lanes'].items():
        if only and not any(lane_id.startswith(x) for x in only.split(',')):
            continue
        for probe in lane.get('geometryProbes', []):
            cmd = probe['cmd'].replace('<run>', RUN_ID).replace('<base>', BASE_ID)   # the ids the probes can find (= as typed for an id)
            script = script_of(cmd)
            keys = list(probe['expect'])
            in_scope = [k for k in keys if SECTIONS is None or section_of_key(probe, k) in SECTIONS]
            for k in keys:
                if k not in in_scope:
                    not_probed += 1
                    print(f'   {lane_id:24} {script:42} {k:58} NOT PROBED [section {section_of_key(probe, k)} not in --sections]')
            if not in_scope:
                continue                                   # nothing of this probe is in the probed sections: not run
            proc = subprocess.run(['nice', '-n', '19'] + cmd.split(), cwd=TREE, capture_output=True, text=True)
            lines = [norm(l) for l in proc.stdout.splitlines() if l.strip()]
            if proc.returncode != 0:
                selfcheck_fail += 1
                print(f'!! {lane_id} {script}: exit {proc.returncode} — SELF-CHECK FAILED (the rule, not the lane): {norm(proc.stderr)[-200:]}')
            report_keys = set(probe.get('report', []))
            for key in in_scope:
                want = probe['expect'][key]
                hits = find_line(lines, key)
                gate_unit = probe.get('gating', {}).get(key)
                withdrawn = probe.get('withdrawn', {}).get(key)
                contains = probe.get('contains', {}).get(key, '').replace('<base>', BASE_ID)   # the base as the probe echoes it
                verdict, line = read_verdict(hits, want, contains)   # the line protocol (geomlib.protocol)
                res = residual(probe['keyCells'][key]) if (gate_unit or (script, key) in TALLY_KEYS) else None
                if res and verdict == 'PASS' and res['state'] != 'OK':
                    verdict = 'UNMEASURED' if res['state'] == 'MISSING' else 'FAIL'
                cls = 'gating' if gate_unit else 'withdrawn' if withdrawn else 'report' if key in report_keys else 'control'
                if verdict == 'FAIL' and cls == 'gating':
                    gating_fail += 1
                tag = {'gating': f'GATING -> revert {gate_unit}', 'withdrawn': f'WITHDRAWN ({withdrawn})',
                       'report': 'report: expected WRONG until the target is fixed', 'control': 'control: expected to stay PASS'}[cls]
                mark = {'PASS': '  ', 'FAIL': {'gating': '!!', 'control': '!c'}.get(cls, ' -'), 'UNMEASURED': ' ?'}[verdict]
                print(f'{mark} {lane_id:24} {script:42} {key:58} {verdict:10} [{tag}]')
                if verdict != 'PASS':
                    print(f'     line: {line[-220:]}')
                if res and res['state'] != 'OK':
                    print(f'     {res["line"]}')
                report.append({'lane': lane_id, 'script': script, 'key': key, 'cell': probe['keyCells'][key], 'section': section_of_key(probe, key),
                               'verdict': verdict, 'class': cls, 'gatingUnit': gate_unit, 'withdrawn': withdrawn, 'expected': want,
                               'contains': contains or None, 'line': line, 'residual': res})

    if not report:
        # A plan written by plan-build with no geometry key carries geometryGate.notApplicable: the refusal stays (a gate
        # asked to judge nothing must not pass) and says where that wave's R6 went (closing step, forward-use-chain-2 N1).
        _na = (EXP.get('geometryGate') or {}).get('notApplicable') if isinstance(EXP.get('geometryGate'), dict) else None
        _hint = ('; this plan declares no geometry key: the read-outs skip the gate (R6 not applicable)'
                 if isinstance(_na, str) and _na.strip() else '')
        print(f'REFUSED — 0 keys in scope (lanes {only or "all"}, sections {sections_opt or "all"}): nothing was gated, and that is not a pass{_hint}')
        sys.exit(2)
    # A read that would exit 0 having measured nothing (all UNMEASURED, no gating key, no self-check failure, not --self-test
    # — e.g. a run that captured nothing) is not a pass: the frozen runner exited 0 here (a documented difference).
    if not (self_test or selfcheck_fail or any(r['class'] == 'gating' or r['verdict'] != 'UNMEASURED' for r in report)):
        print(f'REFUSED — none of the {len(report)} keys in scope was measured (all UNMEASURED): nothing was gated, and that is not a pass')
        sys.exit(2)
    n = {v: sum(1 for r in report if r['verdict'] == v) for v in ('PASS', 'FAIL', 'UNMEASURED')}
    by = lambda c, v: sum(1 for r in report if r['class'] == c and r['verdict'] == v)
    scope = f' · sections {sections_opt} (NOT PROBED {not_probed})' if SECTIONS else ''
    # The summary label stays "geometry-gate" so a wave's read-out is byte-identical to the frozen runner's.
    print(f'\ngeometry-gate {RUN_ID} (base {BASE_ID}{scope}): {len(report)} keys — PASS {n["PASS"]} · FAIL {n["FAIL"]} '
          f'(gating {gating_fail}) · UNMEASURED {n["UNMEASURED"]} (gating {by("gating", "UNMEASURED")}) · probe self-check failures {selfcheck_fail}')
    print('  by class: ' + ' · '.join(f'{c} {sum(1 for r in report if r["class"] == c)} (PASS {by(c, "PASS")} FAIL {by(c, "FAIL")})'
                                      for c in ('gating', 'control', 'report', 'withdrawn')))
    rres = [r for r in report if r.get('residual')]
    print(f'  residual (round 6): {len(rres)} gating / tally key reads on {len({r["cell"] for r in rres})} cells — OK {sum(r["residual"]["state"] == "OK" for r in rres)} · '
          f'FAIL {sum(r["residual"]["state"] == "FAIL" for r in rres)} · MISSING {sum(r["residual"]["state"] == "MISSING" for r in rres)}')
    units = sorted({f'{r["lane"]} {r["gatingUnit"]}' for r in report if r['verdict'] == 'FAIL' and r['class'] == 'gating'})
    gating_unmeasured = [r for r in report if r['class'] == 'gating' and r['verdict'] == 'UNMEASURED']
    if units:
        print('revert rule 4 names:', ', '.join(units))
    bad_ctl = [r for r in report if r['class'] == 'control' and r['verdict'] == 'FAIL']
    if bad_ctl:
        print(f'CONTROL FAILS ({len(bad_ctl)}) — a must-not-move picture moved; diagnose through rule 5 / R4 (a control on a carrier: the cell review):')
        for r in bad_ctl:
            print(f'   {r["lane"]} {r["script"]} {r["key"]}')
    if gating_unmeasured:
        print(f'UNMEASURED GATING KEYS ({len(gating_unmeasured)}) — not a pass: re-run the section (R3); exit 3 unless a gating key FAILed (exit 1):')
        for r in gating_unmeasured:
            print(f'   {r["lane"]} {r["script"]} {r["key"]} [unit {r["gatingUnit"]}]')
    if json_out:
        with open(json_out, 'w', encoding='utf-8') as fh:   # written only where --json points
            json.dump({'run': RUN_ID, 'base': BASE_ID, 'sections': sorted(SECTIONS) if SECTIONS else None, 'rows': report, 'gatingFail': gating_fail,
                       'selfCheckFail': selfcheck_fail, 'gatingUnmeasured': len(gating_unmeasured), 'notProbed': not_probed},
                      fh, indent=1, ensure_ascii=False)
    if self_test:
        # The rules can fail (every gating key FAILs on the pre-fix pictures), the controls hold, the report keys are honest.
        viol = [r for r in report if (r['class'] == 'gating' and r['verdict'] != 'FAIL') or (r['class'] == 'control' and r['verdict'] != 'PASS')
                or (r['class'] == 'report' and r['verdict'] != 'FAIL')]
        for r in viol:
            print(f'SELF-TEST VIOLATION {r["class"]} {r["verdict"]}: {r["lane"]} {r["script"]} {r["key"]}')
        print(f'self-test: {"HOLDS" if not viol and not selfcheck_fail else "FAILS"} — {len(viol)} violation(s), {selfcheck_fail} self-check failure(s)')
        sys.exit(0 if not viol and not selfcheck_fail else 1)
    sys.exit(1 if gating_fail or selfcheck_fail else 3 if gating_unmeasured else 0)


if __name__ == '__main__':
    sys.exit(cli.run(main))
