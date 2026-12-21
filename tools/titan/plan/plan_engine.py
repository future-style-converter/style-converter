# tools/titan/plan/plan_engine.py — the closing-gate plan engine: a wave's lane plan -> expectations.json + watchlist.txt.
#
# What it is for: the closing gate reads two files a wave's plan generator writes — expectations.json (adjudicate,
# control-check, the geometry gate, probe-readout, land-units read it) and watchlist.txt (score-gate --watch). The
# generator CHECKS the plan against the run of record before writing anything: every prediction's "from" equals the
# frozen cells snapshot, carriers are disjoint per platform, revert units cover the carriers exactly, every carrier has
# a capture, every must-not-move line is a scored cell, the complement partitions the scored cells, probe decisions
# (reverted / restate / contingency / looks / holds) are applied and are append-only.
#
# Why it exists: each wave copied the whole generator (wave53-plan, wave54-plan, wave55-plan/plan-build.py) and
# re-typed its paths, run ids and lanes into it. This file is the GENERIC part of the newest copy; a wave's lanes,
# census glue, arms and prose live in a per-wave data dir (plan.json + three data modules) that this engine executes
# in its own namespace, so the next wave writes data, not a fork.
#
# Provenance: a mechanical split of tools/titan/results/wave55-plan/plan-build.py (git blob
# 50772ae00b0fe24b892457156e8d3182f046323e). Engine lines = frozen 61-236, 1111-1386 and 1812-1930 plus the generic
# checks of 1419 and 1648-1733; the wave-55 data moved verbatim to tools/titan/fixtures/plan/wave55/ (see the split
# recipe beside the lane note). Changes from the frozen lines, each needed to lift a wave literal: run of record, base,
# shared root, interpreter and plan / gate dirs come from plan.json; the six spots where the frozen engine named L4 /
# L6 / the ring-fenced test call hooks the data module defines; reader commands are rendered from a `tools` table;
# beforeEveryDeviceRun's pathspec comes from --code-paths; nothing is written here (the CLI writes after every check).
#
# How it runs: NOT importable. tools/titan/plan/plan-build.py executes it with runpy.run_path(init_globals=
# {'__plan_cfg__': cfg}); the module namespace IS the plan namespace (as in the frozen script, one flat namespace), the
# data modules are exec'd into it, and the result is left in RESULT / REPORT. An AssertionError is a plan check that
# failed (the CLI exits 1); gate_common.UsageError is a refusal (exit 2).
if '__plan_cfg__' not in globals():
    raise ImportError('plan_engine.py is executed by tools/titan/plan/plan-build.py (runpy), not imported')
import hashlib, json, os, re, subprocess
from gate_common import UsageError

CFG = __plan_cfg__  # noqa: F821 — injected by the CLI through runpy init_globals

# The report goes to REPORT, never to stdout: the CLI prints it only after both files were written. Shadowing print
# in this namespace also catches the data module's report hook.
REPORT = []
def print(*args):  # noqa: A001
    REPORT.append(' '.join(str(a) for a in args))

HERE = CFG['planDirAbs']                    # the plan dir: decision files, the cells snapshot and the censuses sit here
ROOT = CFG['repoRoot']                      # input paths are recorded relative to it (frozen line 75: the repo root)
SHARED_ROOT = CFG['sharedRoot']             # frozen line 78: the tree every device run starts from (plan.json)
RUN, BASE, PY = CFG['runOfRecord'], CFG['base'], CFG['interpreter']   # frozen lines 93-94, 117 (plan.json)
PLAN_DIR, GATE_DIR = CFG['planDir'], CFG['gateDir']                   # frozen line 118 (plan.json, as printed)
TOOLS = CFG['tools']                        # template per reader command (plan.json `tools` over the default table)
_ARGV_RECORD = CFG['argvRecord']            # the decision-override flags as typed (location flags never change content)
_REVERTED_FILE, _RESTATE_FILE = CFG['decisionFiles']['reverted'], CFG['decisionFiles']['restate']
_CONTINGENCY_FILE, _LOOKS_FILE, _HOLDS_FILE = (CFG['decisionFiles'][k] for k in ('contingency', 'looks', 'holds'))
INPUTS = {}                                 # every file this generator reads -> sha256 (generatedWith; frozen 85-90)
def _track(path):
    rel = os.path.relpath(os.path.abspath(path), ROOT)
    with open(path, 'rb') as fh:
        INPUTS[rel] = hashlib.sha256(fh.read()).hexdigest()
    return path
def _read_json(path):
    with open(_track(path), encoding='utf-8') as fh:
        return json.load(fh)
_track(CFG['dataFile'])                     # plan.json and the code-paths file are inputs too (they change content)
_track(CFG['codePathsFile'])
CODE_PATHS = CFG['codePaths']
HOLDS = _read_json(_HOLDS_FILE)             # frozen line 91 read it for L4 only; the data module derives its own flags
# ── looks (frozen lines 106-111; the picture rule is the data module's check_look) ──
LOOKS = _read_json(_LOOKS_FILE)
# (row keys and their types: plan-build.py check_decision refused a wrong shape, exit 2, before the engine ran)
LOOKED = {k['cell'] for k in LOOKS}
assert len(LOOKED) == len(LOOKS), 'looks.json: one row per cell'
PLATS = ('web', 'ios', 'android')
CAPDIR = {'web': 'screenshots', 'ios': 'ios-screenshots', 'android': 'android-screenshots'}
script_of = lambda cmd: os.path.basename(next(t for t in cmd.split() if t.endswith('.py')))
load = lambda name: _read_json(os.path.join(HERE, name))

_snap_file = os.path.join(HERE, f'cells-{RUN}.json')
if not os.path.exists(_snap_file):
    raise UsageError(f'no cells snapshot of the run of record beside the plan: {_snap_file} '
                     f'(write it with: node tools/titan/cells.mjs dump {RUN} --json <plan dir>/cells-{RUN}.json)')
SNAP = load(f'cells-{RUN}.json')
CELLS = SNAP['cells']                      # "<sec>/<path>.html <platform>" -> "P 0.9818"
TESTS = sorted({k.rsplit(' ', 1)[0] for k in CELLS})
RUNDIR = os.path.join(CFG['runDir'], 'sections')
# The sections of the run are its sub-DIRECTORIES: a stray file (.DS_Store) is not a section and no drift.
RUN_SECTIONS = sorted(d for d in os.listdir(RUNDIR) if os.path.isdir(os.path.join(RUNDIR, d)))
# Every capture stem of the run of record, per platform (scored or not: -zoom / unscored natives are carriers too).
CAPS = {p: {} for p in PLATS}
for _sec in RUN_SECTIONS:
    for _p in PLATS:
        _d = os.path.join(RUNDIR, _sec, CAPDIR[_p])
        if os.path.isdir(_d):
            for _f in os.listdir(_d):
                if _f.endswith('.png') and not re.search(r'__\d+\.png$', _f):
                    CAPS[_p][_f[:-4]] = _sec
ALLSTEMS = {s for p in PLATS for s in CAPS[p]}

def stem(test):
    """'css-text/bidi/bidi-lines-001.html' -> 'wpt__css-text__bidi__bidi-lines-001' (the capture / per-test IR stem)."""
    assert test.endswith('.html'), test
    return 'wpt__' + test[:-len('.html')].replace('/', '__')

def test_of(st):
    """The inverse of stem(): 'wpt__<sec>__<a>__<b>' -> '<sec>/<a>/<b>.html'."""
    return '/'.join(st.split('__')[1:]) + '.html'

def section_of(st):
    return st.split('__')[1]

def resolve(name):
    """A test path from a probe's short name: the ONE capture stem that equals it or ends in '__<name>'."""
    tail = name.replace('/', '__')
    hits = sorted(s for s in ALLSTEMS if s.endswith('__' + tail))
    assert len(hits) == 1, f'resolve({name!r}): {hits[:4]}'
    return test_of(hits[0])

def scored(test, plat):
    return f'{test} {plat}' in CELLS

def cell(test, plat):
    """A must-not-move / watch line for a scored cell; refuses an unscored one (it would attribute nothing)."""
    line = f'{test} {plat}'
    assert line in CELLS, f'not a scored cell of {RUN}: {line}'
    return line

def cells_of(tests, plats=PLATS):
    """Every SCORED cell of these tests on these platforms (unscored platforms are skipped, never invented)."""
    return [f'{t} {p}' for t in tests for p in plats if scored(t, p)]

def caps(**per_plat):
    """{'web': [...stems], 'ios': [...], 'android': [...]} with every platform present."""
    return {p: sorted(set(per_plat.get(p, []))) for p in PLATS}

T = lambda *parts: '/'.join(parts) + '.html'     # readable test-path builder

# ── predictions (frozen lines 176-235; the rules are in the frozen comments, unchanged) ──
PASS = CFG['passThreshold']
GEO_OK = 'GEOMETRY OK'
FLOOR_NA = 'n/a — stays f; direction-only (revert rule 2), so the adjudicator never reads a missing floor as 0 (briefs-audit C11)'
def pred(line, frm, to, kind, confidence, floor=None, gating=False, units=(), geometry=None, **extra):
    test, plat = line.rsplit(' ', 1)
    snap = CELLS.get(line)
    assert snap is not None, f'prediction on an unscored cell: {line}'
    # The brief's "from" must equal the run of record (first two tokens: verdict + score), or the plan is wrong.
    assert ' '.join(frm.split()[:2]) == snap, f'{line}: brief says "{frm}", {RUN} says "{snap}"'
    row = {'cell': line, 'from': frm, 'to': to, 'kind': kind, 'confidence': confidence, 'floor': floor,
           'gating': gating, 'geometry': geometry, 'units': list(units),
           'direction': extra.pop('direction', 'up-or-stay'),
           'requires': list(extra.pop('requires', units))}
    row.update(extra)
    row.setdefault('directionWhy', {'up-or-stay': 'the brief pre-registers a rise or no change (its replay / device evidence is in `to`); a fall of 0.002 contradicts it (rule 2)',
                                    'undirected': 'MISSING', 'down-preregistered': 'MISSING'}[row['direction']])
    assert row['directionWhy'] != 'MISSING', f'{line}: an undirected / down-preregistered row needs its own directionWhy'
    assert set(row['requires']) <= set(row['units']), f'{line}: requires names a unit the row does not carry'
    assert row['direction'] in ('up-or-stay', 'undirected', 'down-preregistered'), row
    assert row['direction'] != 'undirected' or not gating, f'{line}: a gating row must have a direction'
    assert row['direction'] != 'down-preregistered' or isinstance(row.get('predictedDelta'), float), f'{line}: predictedDelta'
    assert not gating or floor == PASS, f'{line}: a gating floor is the pass threshold {PASS} (the magnitude is `to`)'
    if to.startswith('f'):
        assert floor is None and not gating and row.get('floorNA'), f'{line}: an f→f row carries floorNA, never a floor'
    return row

def note(text, units=()):
    """A non-corpus prediction (a tripwire, a suite, a wire differential) — adjudicate prints it as 'read elsewhere'."""
    return {'cell': text, 'from': '-', 'to': '-', 'kind': 'non-corpus', 'confidence': 'see PLAN', 'floor': None,
            'gating': False, 'geometry': None, 'units': list(units), 'direction': None}

def probe(cmd, expect, keyCells, gating=None, report=(), requires=None, contains=None, **extra):
    """A geometryProbes entry. `keyCells` maps EVERY expect key to the cell it reads; the cmd must start with PY (C14)."""
    assert cmd.startswith(PY + ' '), f'probe cmd not on the pinned interpreter (C14): {cmd}'
    assert set(keyCells) == set(expect), f'{script_of(cmd)}: keyCells {sorted(set(expect) ^ set(keyCells))[:4]}'
    for k, c in keyCells.items():
        t, p = c.rsplit(' ', 1)
        assert p in PLATS and stem(t) in CAPS[p], f'{script_of(cmd)} {k}: no {p} capture of {t} in {RUN}'
    d = {'cmd': cmd, 'expect': dict(expect), 'keyCells': dict(keyCells), 'gating': dict(gating or {}),
         'report': list(report)}
    if requires:
        d['requires'] = dict(requires)
    if contains:
        d['contains'] = dict(contains)
    d.update(extra)
    return d

def TOOL(name, **values):
    """Render one reader command from the tools table with the CLI's own scanner (cfg['render']: the one that
    validated the table), each {placeholder} replaced once — a value is never re-scanned, so a run id or a shell
    fragment in it stays literal."""
    values = dict(values, planDir=PLAN_DIR, gateDir=GATE_DIR, py=PY, base=values.get('base', BASE),
                  plan=f'--exp {PLAN_DIR}/expectations.json')
    return CFG['render'](TOOLS[name], values)

# ── hooks: a data module that needs a wave-specific step at one of these points defines the function ──
def check_look(row): pass                   # one looks.json row (after the lanes are known)
def after_disjoint(): pass                  # right after the per-platform carrier owners are known
def apply_looks():                          # turn looks.json rows into prediction rows (needs the wave's may-move owner)
    assert not LOOKS, 'looks.json has rows, but the wave data defines no apply_looks() hook to place them'
def after_order(): pass                     # right after the section order is checked against the run
def check_reverted_row(row): pass           # one reverted.json row, after the generic checks
def on_revert(r, lane): return {}           # a reverted unit: returns {platform: may-move stems it withdraws} (frozen 1319-1326)
def report_union_tail(): return ()          # extra arguments of the "union capture carriers" report line
def report_before_exclusions(): pass        # report lines printed before the must-not-move exclusions
RING = None                                 # the ring-fenced test, if the wave has one

def _exec_data(phase):
    path = CFG['modules'][phase]
    with open(_track(path), encoding='utf-8') as fh:
        code = compile(fh.read(), path, 'exec')
    exec(code, globals())  # noqa: S102 — the per-wave plan data, executed in the plan namespace by design

_exec_data('lanes')
if 'lanes' not in globals() or not isinstance(lanes, dict):  # noqa: F821
    raise UsageError(f"the lanes data module {CFG['modules']['lanes']} defines no `lanes` dict")
# The watchlist titles and the report split a lane id at its first dash ('L1-alpha' -> 'L1', 'alpha'): require it.
_bad_ids = [n for n in lanes if not (isinstance(n, str) and '-' in n and all(n.split('-', 1)))]
if _bad_ids:
    raise UsageError(f"lane ids are '<short>-<name>' (e.g. 'L1-alpha'): {_bad_ids}")
for _k in LOOKS:
    check_look(_k)

# ── contingency units (frozen lines 1112-1125) ──
CONTINGENCY = _read_json(_CONTINGENCY_FILE)
for _c in CONTINGENCY:
    # (row keys and their types: plan-build.py check_decision, exit 2)
    assert _c['lane'] in lanes and _c['unit'] in lanes[_c['lane']].get('contingencyUnits', {}), \
        f"contingency row {_c['lane']} {_c['unit']}: not a pre-registered contingencyUnits entry"
    _lane = lanes[_c['lane']]
    _base_u = _lane['contingencyUnits'][_c['unit']]['base']
    _lane['revertUnits'][_c['unit']] = dict(_lane['contingencyUnits'].pop(_c['unit']), landedAt=_c['run'], why=_c['why'])
    for _n, _u in _lane['revertUnits'].items():
        if _n != _c['unit'] and _base_u in _u['revertOrder'] and _c['unit'] not in _u['revertOrder']:
            _u['revertOrder'] = [_c['unit']] + _u['revertOrder']

# ── disjointness: a stem is a capture carrier of ONE lane per platform (frozen lines 1127-1144) ──
owner = {p: {} for p in PLATS}
for plat in PLATS:
    for name, lane in lanes.items():
        for s in lane['captureCarriers'][plat]:
            assert s not in owner[plat], f'{s} [{plat}] is a carrier of both {owner[plat][s]} and {name}'
            owner[plat][s] = name
wire_owner = {}
for name, lane in lanes.items():
    for s in lane['wireCarriers']:
        assert s not in wire_owner, f'wire {s} is a carrier of both {wire_owner[s]} and {name}'
        wire_owner[s] = name
union = {p: sorted(owner[p]) for p in PLATS}

def carrier_of(line):
    """The lane that may change this cell's capture, or None."""
    test, plat = line.rsplit(' ', 1)
    return owner[plat].get(stem(test))

after_disjoint()

# ── ring-fence: never a carrier, never a must-not-move, report only (frozen lines 1152-1155) ──
if RING is not None:
    assert all(stem(RING) not in union[p] for p in PLATS), 'the ring-fenced test is a carrier'
ring_cells = cells_of([RING]) if RING is not None else []

excluded = []   # printed, so every exclusion of another lane's carrier from a must-not-move list is visible
def mnm(lane_name, lines):
    out = []
    for l in sorted(set(lines)):
        if RING is not None and l.rsplit(' ', 1)[0] == RING:
            excluded.append((lane_name, l, 'RING-FENCED')); continue
        o = carrier_of(l)
        if o is None:
            out.append(cell(*l.rsplit(' ', 1)))
        elif o != lane_name:
            excluded.append((lane_name, l, o))
    return out

for name, lane in lanes.items():
    lane['mustNotMove'] = mnm(name, lane['mustNotMove'])

# ── the complement (C1) and the looks (frozen lines 1173-1186) ──
named = {c for l in lanes.values() for c in l['mustNotMove']}
apply_looks()
complement = sorted(k for k in CELLS if carrier_of(k) is None and k.rsplit(' ', 1)[0] != RING and k not in named and k not in LOOKED)
carrier_cells = sorted(k for k in CELLS if carrier_of(k) is not None)
assert len(named) + len(complement) + len(carrier_cells) + len(ring_cells) + len(LOOKED) == len(CELLS), 'the complement does not partition the scored cells'

# ── every carrier stem has a capture in the run of record, every wire carrier an IR document (frozen 1188-1194) ──
for plat in PLATS:
    for s in union[plat]:
        png = os.path.join(RUNDIR, section_of(s), CAPDIR[plat], s + '.png')
        assert os.path.exists(png), f'carrier capture missing in {RUN}: {plat} {s}'
for s in wire_owner:
    assert os.path.exists(os.path.join(RUNDIR, section_of(s), 'per-test-ir', s + '.json')), f'wire carrier IR missing: {s}'

# ── revert units cover each lane's carriers exactly (frozen lines 1196-1216) ──
for name, lane in lanes.items():
    for plat in PLATS:
        covered = {s for u in lane['revertUnits'].values() for s in u['captures'][plat]}
        assert covered == set(lane['captureCarriers'][plat]), f'{name} [{plat}] revert units {sorted(covered)} != carriers'
    assert {s for u in lane['revertUnits'].values() for s in u['wire']} == set(lane['wireCarriers']), f'{name} wire units'
    for u in lane['revertUnits'].values():
        assert all(x in lane['revertUnits'] for x in u['revertOrder']), f'{name}: revertOrder names an unknown unit {u["revertOrder"]}'
    for p in lane['predictions']:
        assert all(u in lane['revertUnits'] for u in p['units']), f'{name} {p["cell"]} names an unknown unit {p["units"]}'
        # a may-move look row is the one prediction on a NON-carrier (it only labels the recorded look)
        if p['kind'] != 'non-corpus' and 'lookedAt' not in p:
            test, plat = p['cell'].rsplit(' ', 1)
            assert carrier_of(p['cell']) == name, f'{name} predicts {p["cell"]} but it is not its carrier ({carrier_of(p["cell"])})'
            for u in p['units']:
                assert stem(test) in lane['revertUnits'][u]['captures'][plat], f'{name} {p["cell"]}: unit {u} does not carry it'
_pcells_all = {p['cell'] for l in lanes.values() for p in l['predictions']}
_unpredicted = [c for c in carrier_cells if c not in _pcells_all]
assert not _unpredicted, f'scored carrier cells without a prediction row: {_unpredicted[:6]}'

# ── the probe runs (frozen lines 1218-1245; ORDER is plan.json sectionOrder, else gate-driver.sh DEFAULT_SECTIONS) ──
ORDER = list(CFG['sectionOrder'])
if CFG.get('sectionOrderFile'):
    _track(CFG['sectionOrderFile'])
assert sorted(ORDER) == RUN_SECTIONS, 'gate section list drifted'
in_order = lambda secs: [s for s in ORDER if s in set(secs)]
after_order()
PROBE = in_order({s for l in lanes.values() for s in l['probeSections']})
STAGE1 = in_order({s for l in lanes.values() for s in l.get('stage1Sections', [])})
NOT_PROBED = [s for s in ORDER if s not in PROBE]
for plat in PLATS:
    for s in union[plat]:
        assert section_of(s) in PROBE, f'carrier {plat} {s} sits in an unprobed section'
_unprobed_keys = sorted({(script_of(pr['cmd']), k) for l in lanes.values() for pr in l['geometryProbes'] for k, c in pr['keyCells'].items() if c.split('/')[0] not in PROBE})
stage1_cover = {}
for name, lane in lanes.items():
    for u, spec in lane['revertUnits'].items():
        native = [s for p in ('ios', 'android') for s in spec['captures'][p]]
        if native:
            hit = sorted(s for s in native if section_of(s) in STAGE1)
            assert hit, f'{name} {u}: no native carrier in a stage-1 section — the unit would first be read at the stage-2 probe'
            stage1_cover[f'{name} {u}'] = {'stage1': len(hit), 'stage2Only': sorted({s for s in native if section_of(s) not in STAGE1})}

# ── consistency: no lane names as must-not-move a capture another lane may change (frozen 1247-1252) ──
for name, lane in lanes.items():
    for line in lane['mustNotMove']:
        assert carrier_of(line) is None, f'{name} must-not-move {line} is a carrier of {carrier_of(line)}'
for line in complement:
    assert carrier_of(line) is None

# ── probe decisions (frozen lines 1254-1343; the may-move withdrawal is the data module's on_revert) ──
REVERTED = _read_json(_REVERTED_FILE)
RESTATE = _read_json(_RESTATE_FILE)
assert len({(_r['lane'], _r['unit']) for _r in REVERTED}) == len(REVERTED), 'probe-decisions/reverted.json: one row per UNIT (a unit named twice)'
for _r in REVERTED:
    # (row keys and their types: plan-build.py check_decision refused a wrong shape, exit 2, before the engine ran)
    assert _r['lane'] in lanes, f"reverted row names no lane: {_r['lane']}"
    check_reverted_row(_r)
    assert _r['unit'] in lanes[_r['lane']]['revertUnits'], \
        f"reverted row {_r['lane']} {_r['unit']}: not a revert unit (one row per UNIT; its -S1 fix commits go in that row's `commit`)"
# Append-only: every decision the INSTALLED expectations.json records must still be an input (frozen 1270-1284).
_installed = CFG['installedPlan']
if os.path.exists(_installed):
    with open(_installed, encoding='utf-8') as _fh:
        _prev = json.load(_fh)
    _have = {(r['lane'], r['unit'], r['run']) for r in REVERTED}
    for r in ((_prev.get('probeDecisions') or {}).get('reverted') or []):
        assert (r['lane'], r['unit'], r['run']) in _have, f"decision row dropped: {r['lane']} {r['unit']} at {r['run']} is in the installed expectations.json but not in {os.path.relpath(_REVERTED_FILE, ROOT)} (append-only)"
    for c in (_prev.get('contingencyLanded') or []):
        assert any(x['lane'] == c['lane'] and x['unit'] == c['unit'] for x in CONTINGENCY), f"contingency row dropped: {c['lane']} {c['unit']} (append-only)"
    for _l in _prev.get('lanes', {}).values():
        for _p in _l.get('predictions', []):
            assert 'restated' not in _p or _p['cell'] in RESTATE, f"RESTATE row dropped: {_p['cell']} (append-only)"
    for r in ((_prev.get('probeDecisions') or {}).get('looks') or []):
        assert any(k['cell'] == r['cell'] and k['run'] == r['run'] for k in LOOKS), f"looks row dropped: {r['cell']} at {r['run']} (append-only)"

def key_units(probe_, key):
    """The units a gating key needs on the tree (its `requires` entry, else the units its `gating` value names)."""
    return set(probe_.get('requires', {}).get(key) or probe_['gating'][key].split('|'))

def probe_decisions():
    rev = {(r['lane'], r['unit']) for r in REVERTED}
    out = []
    for r in REVERTED:
        lane = lanes[r['lane']]
        kept = [u for u in lane['revertUnits'] if (r['lane'], u) not in rev]
        still = {p: {s for u in kept for s in lane['revertUnits'][u]['captures'][p]} for p in PLATS}
        still_wire = {s for u in kept for s in lane['revertUnits'][u]['wire']}
        unit = lane['revertUnits'][r['unit']]
        gone = [p['cell'] for p in lane['predictions'] if p['units'] and all((r['lane'], u) in rev for u in p['units'])
                and r['unit'] in p['units'] and p['kind'] != 'non-corpus']
        for p in lane['predictions']:
            if p['cell'] in gone and 'demotedFrom' not in p:
                p['demotedFrom'] = {'gating': p['gating'], 'floor': p['floor'], 'direction': p['direction'], 'unit': r['unit'], 'run': r['run'], 'rule': r['rule'], 'withdrawn': True}
                p.update(gating=False, floor=None)
        geo = []
        for pr in lane['geometryProbes']:
            for key in sorted(k for k in pr.get('gating', {}) if r['unit'] in key_units(pr, k)):
                pr.setdefault('withdrawn', {})[key] = f"was gating -> {pr['gating'][key]}; unit {r['unit']} reverted at {r['run']} (rule {r['rule']})"
                del pr['gating'][key]
                geo.append(f'{script_of(pr["cmd"])} {key}')
        demoted = []
        for p in lane['predictions']:
            if p['cell'] in gone or p['kind'] == 'non-corpus' or r['unit'] not in p.get('requires', p['units']) or 'demotedFrom' in p:
                continue
            p['demotedFrom'] = {'gating': p['gating'], 'floor': p['floor'], 'direction': p['direction'], 'unit': r['unit'], 'run': r['run'], 'rule': r['rule']}
            p.update(gating=False, floor=None, direction='undirected',
                     directionWhy=f"demoted: required unit {r['unit']} reverted at {r['run']} (rule {r['rule']}); the remaining units' sign is not pre-registered")
            demoted.append(p['cell'])
        may_wd = on_revert(r, lane)
        out.append(dict(r, withdrawnPredictions=gone, mustNotMoveAfter=gone, demotedPredictions=demoted, withdrawnGeometryKeys=geo,
                        carriersWithdrawn={'captures': {p: [s for s in unit['captures'][p] if s not in still[p]] for p in PLATS},
                                           'wire': [s for s in unit['wire'] if s not in still_wire]},
                        **({'mayMoveWithdrawn': may_wd} if may_wd else {})))
    _placed = {p['cell'] for l in lanes.values() for p in l['predictions']}
    assert set(RESTATE) <= _placed, f'RESTATE names a cell with no prediction row: {sorted(set(RESTATE) - _placed)[:4]}'
    for name, lane in lanes.items():
        for p in lane['predictions']:
            if p['cell'] in RESTATE:
                p.update({k: v for k, v in RESTATE[p['cell']].items() if k in ('to', 'floor', 'floorNA', 'confidence', 'gating', 'kind', 'direction', 'directionWhy')})
                p['restated'] = RESTATE[p['cell']].get('why', 'PLAN §10')
    for name, lane in lanes.items():
        for p in lane['predictions']:
            need = [u for u in p.get('requires', p['units']) if (name, u) in rev]
            if p['gating'] and need:
                assert p['cell'] in RESTATE and 'gating' in RESTATE[p['cell']] and 'why' in RESTATE[p['cell']], \
                    f'{name} {p["cell"]}: gating, but its required unit(s) {need} are reverted — demote it or RESTATE it with a why'
                assert p.get('floor') == PASS, f'{p["cell"]}: RESTATE re-gates it without the {PASS} floor'
    return {'reverted': out} if out else None

# ── the read-out of a device probe (frozen lines 1345-1382): the commands come from the tools table ──
def HASH_READ(run, what):
    # gate-driver.sh APPENDS to driver.log and provisions at EVERY launch: count the launches BEFORE starting this
    # one, wait for a NEW one (bounded: 1800 s), and label the block `<run> corpus launch (…, launch k)`.
    log = f'tools/titan/runs/{run}/gate-driver/driver.log'
    return (f"BEFORE the launch: n=$(grep -c 'attempt [0-9]* starting' {log} 2>/dev/null); n=${{n:-0}}; AFTER starting it: t=0; "
            f"until m=$(grep -c 'attempt [0-9]* starting' {log} 2>/dev/null); (( ${{m:-0}} > n || t >= 1800 )); do sleep 15; t=$((t+15)); done; "
            f"if (( ${{m:-0}} > n )); then {TOOL('hashRead', label=f'{run} corpus launch ({what}, launch $((n+1)))')}; "
            "else echo 'no new launch within 1800 s: no hash read — record why'; fi   "
            + TOOL('hashReadNote'))

def PROBE_READOUT(run, sections, stage1=False):
    secs = sections if isinstance(sections, str) else ','.join(sections)
    d = f'{GATE_DIR}/{"stage1" if stage1 else "stage2"}/{run}'
    v = dict(run=run, d=d, sections=secs, stage1=' --stage1' if stage1 else '')
    return {
      'order': f'base first everywhere: {BASE} is the PREVIOUS / EXCLUDE run, {run} the CURRENT / INCLUDE run, so every Δ printed is {run} − {BASE} (a gain is +)',
      'records': f'mkdir -p {d}; every read below writes there (a re-probe has its own run id, so its own directory: nothing is overwritten)',
      'abDiff': TOOL('abDiff', **v), 'score': TOOL('score', **v), 'floors': TOOL('floors', **v),
      'controls': TOOL('controls', **v), 'geometry': TOOL('geometry', **v),
    }

# Counts the calibrations quote are computed from the rows, never typed (frozen line 1385).
N_GATING_FLIPS = sum(1 for l in lanes.values() for p in l['predictions'] if p['gating'] and p['from'].startswith('f') and p['to'].startswith('P'))

def drops(lane_id, *units_):
    """What an A/B arm tree reverts, child first: a landed contingency on the unit, every `<unit>-S1…` fix, the unit."""
    lane = lanes[lane_id]
    child = [c['unit'] for c in CONTINGENCY if c['lane'] == lane_id and any(c['unit'] in lane['revertUnits'][u]['revertOrder'] for u in units_)]
    return [x for c in child for x in (f'{c}-S1*', c)] + [f'{u}-S1*' for u in units_] + list(units_)

def _shell_word(p):
    # A pathspec of plain characters stays bare; anything else is single-quoted (the CLI refused a quote in it).
    return p if all(ch.isalnum() or ch in '._/-' for ch in p) else f"'{p}'"

def BEFORE_EVERY_DEVICE_RUN():
    """The executable device-run guard (frozen lines 1554-1561): code differing from HEAD refuses, < 20 GiB refuses,
    the lane trees' Gradle daemons stop. The pathspec is --code-paths; the lane-tree prefix is plan.json's."""
    pre = CFG['laneTreePrefix']
    return (f'export PROJECT_ROOT={SHARED_ROOT}; '
            '[[ -z "$(git --no-optional-locks -C "$PROJECT_ROOT" status --porcelain --untracked-files=all -- '
            + ' '.join(_shell_word(p) for p in CODE_PATHS) + ')" ]] || { echo "the tree differs from HEAD in code (tracked, staged or untracked): '
            'a device run would build it (round-1 S9, round-2 S1)"; exit 2; }; '
            '(( $(df -g "$PROJECT_ROOT" | awk \'NR==2{print $4}\') >= 20 )) || { echo "disk < 20 GiB free (round-2 S5)"; exit 2; }; '
            'source "$PROJECT_ROOT/tools/titan/own-processes.sh" && kill_own_gradle_daemons "$PROJECT_ROOT" '
            '$(sed -n \'s/^TREES: *\\([^ ]*\\).*/\\1/p\' "$PROJECT_ROOT"/tools/titan/results/' + pre + '*/_note.md 2>/dev/null) '
            '$(git --no-optional-locks -C "$PROJECT_ROOT" worktree list --porcelain | sed -n \'s/^worktree //p\' | grep -E \'/' + pre + '\')')

WATCH_RING_TITLE = 'RING-FENCED, report only (never a target, never carved out)'
WATCH_EXTRA = []
_exec_data('expectations')
if 'expectations' not in globals() or not isinstance(expectations, dict):  # noqa: F821
    raise UsageError(f"the expectations data module {CFG['modules']['expectations']} defines no `expectations` dict")
ARMS = expectations.get('abArms', [])
assert len({a['arm'] for a in ARMS}) == len(ARMS), 'two A/B arms share a name: their run id <wave>-ab-<arm> would collide (ab-arms.sh refuses)'
TALLY = globals().get('TALLY') or {'full': [], 'part': [], 'paintOrderOnly': []}

# ── the picture-correct tally names keys that exist and P→P rows (frozen lines 1648-1654) ──
_keys = {f"{script_of(pr['cmd'])} {k}": ln for ln, l in lanes.items() for pr in l['geometryProbes'] for k in pr['expect']}
_pcells = {p['cell']: p for l in lanes.values() for p in l['predictions']}
for e in TALLY['full'] + TALLY['part'] + TALLY['paintOrderOnly']:
    for k in e['keys']:
        assert k in _keys, f'tally key missing from every geometryProbes: {k}'
        assert e['cell'].rsplit(' ', 1)[1] in k.split(), f'tally key platform differs: {e}'
    assert e['cell'] in _pcells and _pcells[e['cell']]['from'].startswith('P'), f'tally cell is not a P→P prediction row: {e["cell"]}'

# ── every non-gating key is a CONTROL or a REPORT key; gating keys read their own lane's carrier (frozen 1662-1679) ──
for ln, l in lanes.items():
    for pr in l['geometryProbes']:
        rep_ = set(pr.get('report', []))
        assert rep_ <= set(pr['expect']), f'{ln}: report key not in expect: {rep_ - set(pr["expect"])}'
        assert not rep_ & set(pr.get('gating', {})), f'{ln}: a key is both gating and report'
        assert set(pr.get('gating', {})) <= set(pr['expect']), f'{ln}: gating key not in expect'
        assert set(pr.get('contains', {})) <= set(pr['expect']), f'{ln}: contains key not in expect'
        assert not set(pr.get('dropped', {})) & set(pr['expect']), f'{ln}: a dropped key is still expected'
        for k in pr.get('requires', {}):
            assert k in pr['gating'], f'{ln}: requires names a non-gating key {k}'
            assert all(u in l['revertUnits'] for u in pr['requires'][k]), f'{ln}: requires names an unknown unit'
        for k, v in pr.get('gating', {}).items():
            assert all(u in l['revertUnits'] for u in v.split('|')), f'{ln}: gating key {k} names an unknown unit {v}'
            t, p = pr['keyCells'][k].rsplit(' ', 1)
            assert owner[p].get(stem(t)) == ln, f'{ln}: gating key {k} reads {pr["keyCells"][k]}, a carrier of {owner[p].get(stem(t))}'

# ── the shared geometry gate refuses gating / tally keys without a residual declaration (--residual-specs or the
# plan's geometryGate.residualSpecs): a plan whose rendered geometry command cannot be read is refused here instead ──
if 'tools/titan/geometry/gate.py' in TOOLS['geometry'] and '--residual-specs' not in TOOLS['geometry']:
    _needs = sorted(_keys_ for _keys_ in [f"{script_of(pr['cmd'])} {k}" for l in lanes.values() for pr in l['geometryProbes'] for k in pr.get('gating', {})]
                    + [k for e in TALLY['full'] + TALLY['part'] + TALLY['paintOrderOnly'] for k in e['keys']])
    _spec = (expectations.get('geometryGate') or {}).get('residualSpecs')
    assert not _needs or (isinstance(_spec, str) and _spec), \
        f"gating / tally keys {_needs[:3]} but no expectations['geometryGate']['residualSpecs']: tools/titan/geometry/gate.py would refuse to read them"

# ── apply the probe decisions; arms and tally entries lose what was reverted (frozen lines 1691, 1699-1733) ──
_pd = probe_decisions()                     # None at planning: no unit has been reverted yet
_rev = {(r['lane'], r['unit']): r for r in REVERTED}
_arms, _wd_arms = [], []
for _a in ARMS:
    _gone = [x for x in _a['units'] if (_a['lane'], x) in _rev]
    _why = '; '.join(f"{x} reverted at {_rev[(_a['lane'], x)]['run']} (rule {_rev[(_a['lane'], x)]['rule']})" for x in _gone)
    _left = [x for x in _a['units'] if x not in _gone]
    if not _gone:
        _arms.append(_a)
    elif _left:
        _arms.append(dict(_a, units=_left, drops=drops(_a['lane'], *_left), narrowedBy=_why))
    else:
        _wd_arms.append(dict(_a, withdrawnBy=_why))
if 'abArms' in expectations:
    expectations['abArms'] = _arms
if _wd_arms:
    expectations['abArmsWithdrawn'] = _wd_arms
_wd_keys = {f"{script_of(pr['cmd'])} {k}" for l in lanes.values() for pr in l['geometryProbes'] for k in pr.get('withdrawn', {})}
_tally_wd = [e for part in ('full', 'part', 'paintOrderOnly') for e in TALLY[part] if set(e['keys']) & _wd_keys]
if 'pictureCorrectTally' in expectations:
    expectations['pictureCorrectTally'] = dict({p: [e for e in TALLY[p] if not set(e['keys']) & _wd_keys] for p in ('full', 'part', 'paintOrderOnly')},
                                               withdrawn=_tally_wd, rule=expectations['pictureCorrectTally']['rule'],
                                               paintOrderOnlyRule=expectations['pictureCorrectTally']['paintOrderOnlyRule'])
if _pd:
    expectations['probeDecisions'] = _pd
if LOOKS:
    expectations['probeDecisions'] = dict(expectations.get('probeDecisions') or {}, looks=LOOKS)
if CONTINGENCY:
    expectations['contingencyLanded'] = CONTINGENCY
# The honesty list and the rows agree: each entry names a prediction row; each "DEGENERATE even if P" row is listed.
_pcells = {p['cell']: p for l in lanes.values() for p in l['predictions']}
_sd = {x.split(' (', 1)[0] for x in expectations.get('stayDegenerateEvenIfPass', [])}
assert _sd <= set(_pcells), f'stayDegenerateEvenIfPass names a cell with no prediction row: {sorted(_sd - set(_pcells))}'
_kd = {c for c, p_ in _pcells.items() if 'DEGENERATE even if P' in p_['kind']}
assert _kd <= _sd, f'a prediction kind says DEGENERATE even if P but stayDegenerateEvenIfPass omits it: {sorted(_kd - _sd)}'

_exec_data('decisions')

# ── a plan with NO geometry key at all (closing step, cross/forward-use-chain-2.md N1) ──
# No lane has a geometry probe and the plan names no residual specs: the geometry gate has nothing to judge and refuses
# "0 keys in scope" (exit 2, rightly), so a closingCmd / an adjudicate --geometry / a stage readOut geometry command
# written into such a plan could never succeed, and the wave could never close. The plan says so instead, once, in
# geometryGate.notApplicable; the read-outs check that flag against their own count of the plan's keys and record
# "R6 not applicable" rather than run the gate. A plan WITH keys is untouched (the wave-55 goldens are byte-identical).
_geo_probes = [pr for l in lanes.values() for pr in l['geometryProbes']]
_geo_gate = expectations.get('geometryGate')
_geo_keys = sum(len(set(pr['expect']) | set(pr.get('gating', {})) | set(pr.get('report', [])) | set(pr.get('withdrawn', {})))
                for pr in _geo_probes)
GEOMETRY_NA = not _geo_probes and not _geo_keys and not (isinstance(_geo_gate, dict) and _geo_gate.get('residualSpecs'))
GEOMETRY_NA_SENTENCE = 'the plan declares no geometry key: no lane has a geometry probe and the plan names no residual specs'
if isinstance(_geo_gate, dict) and 'notApplicable' in _geo_gate and not GEOMETRY_NA:
    raise UsageError(f'the data module sets geometryGate.notApplicable, but the plan declares {len(_geo_probes)} geometry probe(s) / '
                     f'{_geo_keys} key(s) or residual specs: an inconsistent plan is not written')
if GEOMETRY_NA:
    # closingCmd dropped, the sentence added; every other geometryGate key the data module wrote stays where it was.
    expectations['geometryGate'] = dict({k: v for k, v in (_geo_gate if isinstance(_geo_gate, dict) else {}).items() if k != 'closingCmd'},
                                        notApplicable=GEOMETRY_NA_SENTENCE)
    # adjudicate without --geometry: the default rendering is swapped for its no-geometry twin; a hand-written command
    # that still passes --geometry is refused (it would fail on a record nobody writes).
    _adj = expectations.get('adjudicate')
    if isinstance(_adj, str) and '--geometry' in _adj:
        if _adj != TOOL('adjudicate') or '--geometry' in TOOL('adjudicateNoGeometry'):
            raise UsageError(f'the plan declares no geometry key, but its adjudicate command passes --geometry: {_adj}')
        expectations['adjudicate'] = TOOL('adjudicateNoGeometry')
    # The stage read-outs' geometry command would refuse "0 keys in scope" every time: it is not written.
    for _st in (expectations.get('stage1Probe'), expectations.get('probeRun')):
        if isinstance(_st, dict) and isinstance(_st.get('readOut'), dict):
            _st['readOut'].pop('geometry', None)

# ── what produced this file (frozen line 1815): the CLI path, the decision-override argv, the sha256 of every input ──
expectations = {'generatedWith': {'script': CFG['scriptShown'], 'argv': _ARGV_RECORD, 'inputs': dict(sorted(INPUTS.items()))}, **expectations}
# The device-run guard must PARSE as bash (frozen 1816-1821); `bash -n` reads it from stdin and never executes it.
if 'beforeEveryDeviceRun' in expectations:
    _bn = subprocess.run(['bash', '-n'], input=expectations['beforeEveryDeviceRun'], capture_output=True, text=True)
    assert _bn.returncode == 0, f'beforeEveryDeviceRun does not parse as bash (bash -n exit {_bn.returncode}): {_bn.stderr.strip()}'
    assert not re.search(r'\(never|\(the ', expectations['beforeEveryDeviceRun']), 'beforeEveryDeviceRun carries prose: it belongs in beforeEveryDeviceRunNote'
EXPECTATIONS_TEXT = json.dumps(expectations, indent=1, ensure_ascii=False)

# ── watchlist.txt (frozen lines 1824-1872; the header, ring title and extra blocks are the data module's) ──
out, written = [], set()
def block(title, lines):
    out.append(f'# {title}')
    for l in lines:
        if l not in written:
            written.add(l); out.append(l)

out += list(globals().get('WATCH_HEADER') or [f'# {PLAN_DIR}/watchlist.txt — generated by tools/titan/plan/plan-build.py; every line a scored cell of {RUN}.'])
pred_cells = lambda lane: [p['cell'] for p in lane['predictions'] if p['kind'] != 'non-corpus']
for name, lane in lanes.items():
    short = name.split('-', 1)[1]
    if pred_cells(lane):
        block(f'{name.split("-")[0]} {short} — targets + movers ({", ".join(lane["revertUnits"])})', pred_cells(lane))
    if lane['mustNotMove']:
        block(f'{name.split("-")[0]} {short} — must not move', lane['mustNotMove'])
if RING is not None:
    block(WATCH_RING_TITLE, ring_cells)
for _title, _lines in WATCH_EXTRA:
    block(_title, _lines)

def matches(pattern_test):
    return [t for t in TESTS if pattern_test in f'{t.split("/")[0]}/css/{t}']
for l in out:
    if not l or l.startswith('#'):
        continue
    parts = l.split(' ')
    test = parts[0]
    hit = matches(test)
    assert len(hit) == 1, f'watch line {l!r} matches {len(hit)} tests: {hit[:4]}'
    if len(parts) == 2:
        assert l in CELLS, f'watch line {l!r} is not a scored cell'
    else:
        assert any(scored(test, p) for p in PLATS), f'watch line {l!r} has no scored cell'
WATCHLIST_TEXT = '\n'.join(out) + '\n'

# ── report (frozen lines 1874-1930) ──
gating = [p for l in lanes.values() for p in l['predictions'] if p['gating']]
assert all(p['floor'] == PASS for p in gating), 'every gating prediction floors at the pass threshold'
assert all(p['gating'] for l in lanes.values() for p in l['predictions']
           if p['confidence'].startswith(('HIGH', 'MED-HIGH')) and p['kind'] != 'non-corpus' and 'demotedFrom' not in p and p['to'].startswith('P')), \
    'a HIGH/MED-HIGH prediction to P is not gating'
_cmds = [pr['cmd'] for l in lanes.values() for pr in l['geometryProbes']]
assert all(c.startswith(PY + ' ') for c in _cmds), 'C14: a probe cmd off the pinned interpreter'
_holds = [f"{k} {bool(v.get('held'))}" for k, v in HOLDS.items() if isinstance(v, dict)]
print(f"generatedWith: argv {_ARGV_RECORD} · {len(INPUTS)} input files (sha256 each in expectations.json generatedWith.inputs); decisions: "
      + ' · '.join([f'reverted {len(REVERTED)}', f'restate {len(RESTATE)}', f'contingency {len(CONTINGENCY)}'] + _holds))
print(f"watchlist.txt: {sum(1 for l in out if l and not l.startswith('#'))} watch lines")
print('expectations.json: union capture carriers', {p: len(v) for p, v in union.items()}, '· wire carriers', len(wire_owner), *report_union_tail())
print(f'scored cells {len(CELLS)} = carrier cells {len(carrier_cells)} + named must-not-move {len(named)} + complement {len(complement)} + ring-fenced {len(ring_cells)}')
print(f'stage-1 probe ({len(STAGE1)}):', ','.join(STAGE1))
print(f'probe sections ({len(PROBE)}):', ','.join(PROBE), '· not probed:', ','.join(NOT_PROBED))
print(f'geometry keys first read at the closing gate (section not probed): {len(_unprobed_keys)}', [f'{s} {k}' for s, k in _unprobed_keys])
print(f'gating predictions (floor {PASS}): {len(gating)}')
units = sum(len(l['revertUnits']) for l in lanes.values())
print(f'revert units (commits): {units} (+ contingency {sum(len(l.get("contingencyUnits", {})) for l in lanes.values())})')
flips = {p: {'HIGH/MED-HIGH': 0, 'MED/MED-LOW': 0, 'LOW': 0} for p in PLATS}
for l in lanes.values():
    for p in l['predictions']:
        if p['kind'] == 'non-corpus' or not p['from'].startswith('f') or not p['to'].startswith('P'):
            continue
        plat = p['cell'].rsplit(' ', 1)[1]
        c = p['confidence']
        tier = 'HIGH/MED-HIGH' if c.startswith(('HIGH', 'MED-HIGH')) else ('MED/MED-LOW' if c.startswith('MED') else 'LOW')
        flips[plat][tier] += 1
print('predicted f->P flips by tier (DEGENERATE ones included — the scorer counts them):', json.dumps(flips))
for name, lane in lanes.items():
    print(f"  {name}: carriers {[len(lane['captureCarriers'][p]) for p in PLATS]} wire {len(lane['wireCarriers'])} "
          f"predictions {len(lane['predictions'])} mustNotMove {len(lane['mustNotMove'])} units {list(lane['revertUnits'])} probeSections {len(lane['probeSections'])}")
und = [p['cell'] for l in lanes.values() for p in l['predictions'] if p.get('direction') == 'undirected']
print(f'undirected prediction rows (exempt from revert rule 2): {len(und)}: ' + '; '.join(und))
print('down-preregistered rows:', [p['cell'] for l in lanes.values() for p in l['predictions'] if p.get('direction') == 'down-preregistered'])
print('f→f rows with floorNA:', sum(1 for l in lanes.values() for p in l['predictions'] if p.get('floorNA')))
_gk = sum(len(pr.get('gating', {})) for l in lanes.values() for pr in l['geometryProbes'])
_rk = sum(len(pr.get('report', [])) for l in lanes.values() for pr in l['geometryProbes'])
_ak = sum(len(pr['expect']) for l in lanes.values() for pr in l['geometryProbes'])
_wk = sum(len(pr.get('withdrawn', {})) for l in lanes.values() for pr in l['geometryProbes'])
_dk = sum(len(pr.get('dropped', {})) for l in lanes.values() for pr in l['geometryProbes'])
print(f'geometry keys: {_ak} = gating {_gk} + report {_rk} + control {_ak - _gk - _rk - _wk} + withdrawn {_wk}; dropped (C4 / C6) {_dk}; probes {len(_cmds)}')
if GEOMETRY_NA:       # one line, only for a plan without keys (a plan with keys prints exactly what it printed before)
    print('geometry gate: NOT APPLICABLE — 0 geometry keys in this plan (the read-outs record this and do not judge R6)')
if 'pictureCorrectTally' in expectations:
    print(f"picture-correct tally: {len(expectations['pictureCorrectTally']['full'])} in full + {len(expectations['pictureCorrectTally']['part'])} in part"
          f" + {len(expectations['pictureCorrectTally']['paintOrderOnly'])} paint order only (never counted)"
          f" (+{len(_tally_wd)} withdrawn by probe decisions), each with its geometry key(s)")
print('A/B arms: ' + '; '.join(f"{a['arm']} ({a['lane'].split('-')[0]}, against {a['against']}, drops {' → '.join(a['drops'])})" for a in expectations.get('abArms', []))
      + (f" · withdrawn: {', '.join(a['arm'] for a in expectations['abArmsWithdrawn'])}" if expectations.get('abArmsWithdrawn') else ''))
if _pd:
    for d in _pd['reverted']:
        print(f"probe decision {d['lane']} {d['unit']}: withdrawn predictions {len(d['withdrawnPredictions'])}, demoted {d['demotedPredictions']}, "
              f"geometry keys {d['withdrawnGeometryKeys']}, captures {sum(len(v) for v in d['carriersWithdrawn']['captures'].values())}")
report_before_exclusions()
print(f'must-not-move exclusions (another lane\'s carrier on that platform, or the ring-fence): {len(excluded)}')
for lane_name, line, o in excluded:
    print(f'    {lane_name}: {line}  -> {"carrier of " + o if o != "RING-FENCED" else o}')

RESULT = {'expectations.json': EXPECTATIONS_TEXT, 'watchlist.txt': WATCHLIST_TEXT}
