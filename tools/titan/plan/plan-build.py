#!/usr/bin/env python3
# tools/titan/plan/plan-build.py — writes a wave's expectations.json + watchlist.txt from its lane plan.
#
# What it is for: the CLI of the shared plan engine (plan_engine.py beside this file). It resolves the plan dir, the
# per-wave data (plan.json), the run of record, the decision files and the code-paths file, refuses anything it cannot
# use BEFORE the engine runs (exit 2), runs the engine, and writes the two files into --out only after every plan check
# passed — a refused plan leaves no partial output.
#
# Why it exists: until wave 56 each wave forked the whole generator (wave5x-plan/plan-build.py) to change its run ids,
# paths and lanes; the shared engine takes them as data. Provenance: the CLI half of
# tools/titan/results/wave55-plan/plan-build.py (git blob 50772ae00b0fe24b892457156e8d3182f046323e), frozen lines 61-92.
#
# Usage: plan-build.py (--exp <expectations.json> | --wave <NN>) --out <dir> [--data <plan.json>] [--runs-root <dir>]
#                      [--code-paths <file>] [--reverted F] [--restate F] [--contingency F] [--looks F] [--holds F]
#   --exp / --wave   the plan: its directory holds the decision files, the cells snapshot and the censuses; the file
#                    itself may not exist yet (a first generation); when it exists it is the append-only reference.
#   --out            where expectations.json and watchlist.txt are written (created if absent; the plan dir itself
#                    is the in-place regeneration). Required: nothing is written beside this script.
#   --data           the per-wave data (default: plan.json beside the plan). Keys: see tools/titan/fixtures/plan/README.md.
#   --code-paths     the pathspec of beforeEveryDeviceRun (default tools/titan/code-paths.txt).
#   --reverted … --holds   override one decision file (dry runs); recorded in generatedWith.argv.
# Exit: 0 written; 1 a plan check failed (one line on stderr, nothing written); 2 usage, a missing or unusable input,
# an unwritable --out, an interpreter run with -O (the plan checks are asserts), a closed stdout (the report would be
# lost), a plan that lacks a key a downstream tool reads (HANDOFF_KEYS: every offender in one line), or anything else
# that stops the tool — an error nobody planned for, an exit or interrupt raised inside a data module, a reader that
# closed stdout — (one line; TITAN_DEBUG=1 adds the stack). Never a bare traceback, whatever
# state stdout / stderr are in (closed, a closed pipe, a failing flush): see the bottom of this file.
import os
import sys

sys.dont_write_bytecode = True              # no __pycache__ beside gate_common.py, whatever the interpreter flags
HERE = os.path.dirname(os.path.realpath(__file__))   # real path: a symlink or a PATH launch still finds the engine
sys.path.insert(0, os.path.dirname(HERE))   # tools/titan, for gate_common
import json  # noqa: E402
import runpy  # noqa: E402
import gate_common  # noqa: E402
from gate_common import UsageError  # noqa: E402

USAGE = ('usage: plan-build.py (--exp <expectations.json> | --wave <NN>) --out <dir> [--data <plan.json>] [--runs-root <dir>] '
         '[--code-paths <file>] [--reverted F] [--restate F] [--contingency F] [--looks F] [--holds F]')
VALUE_FLAGS = ('--exp', '--wave', '--out', '--data', '--runs-root', '--code-paths',
               '--reverted', '--restate', '--contingency', '--looks', '--holds')
DECISION_FLAGS = ('--reverted', '--restate', '--contingency', '--looks', '--holds')
# The reader commands a plan embeds, as templates. {plan} is "--exp <planDir>/expectations.json"; the other
# placeholders are filled per command (see plan_engine.TOOL and TOOL_PLACEHOLDERS). No per-wave path: every file is a
# shared tool.
DEFAULT_TOOLS = {
    'hashRead': 'bash tools/titan/build-hash.sh "{label}" --out {gateDir}/build-hashes.txt',
    'hashReadNote': ('(one-shot per LAUNCH, right after provision rc=0 while the devices are up; then commit {gateDir}/build-hashes.txt '
                     'with NAMED paths before the next device run: its `HEAD` line is the tree this probe ran — tools/titan/ab-arms.sh '
                     'reads the run\'s FIRST corpus-launch block for --against; the iOS digest and the apk sha1 are comparable across '
                     'launches only with the same `asset sha1` line: both bundles embed the last test-all IR)'),
    'abDiff': ('node tools/titan/ab-diff.mjs {base} {run} --threshold 0.002 > {d}/abdiff.txt'
               '   (per-cell flips and |Δ| >= 0.002; sections absent from {run} print "not compared")'),
    'score': 'node tools/titan/score-gate.mjs {base} {run} --watch {planDir}/watchlist.txt --movers 0 --json {d}/score.json > {d}/score.movers0.txt',
    'floors': ('node tools/titan/probe-readout.mjs {d}/score.json {plan} --sections {sections}{stage1} > {d}/floors.txt'
               '   (revert rules 1, 2, 3 over every carrier, prediction row and non-carrier cell of THESE sections; exit 0 none fired, '
               '1 fired, 2 refused, 3 a listed section missing or a gating cell unmeasured)'),
    'controls': ('node tools/titan/control-check.mjs {base} {run} {plan} --sections {sections} --json {d}/controls.json > {d}/controls.txt'
                 '   (R4 / R4b over these sections, with the may-move and ring-fence classes: rule 5; exit 0 holds, 1 leak, 2 refused)'),
    'geometry': ('{py} tools/titan/geometry/gate.py {run} {plan} --base {base} --sections {sections} --json {d}/geometry.json > {d}/geometry.txt'
                 '   (rule 4; keys of other sections print NOT PROBED; exit 0 every gating key PASS, 1 a gating FAIL, 2 refused, 3 a gating key UNMEASURED)'),
    'adjudicate': 'node tools/titan/adjudicate.mjs {gateDir}/score-final.json {plan} --geometry {gateDir}/geometry-final.json',
    'watchlistCheck': 'node tools/titan/watchlist-check.mjs --run {run} --watch {planDir}/watchlist.txt',
    'cellsDump': 'node tools/titan/cells.mjs dump {run} --json {planDir}/cells-{run}.json',
    # The closing gate's three commands (round 4, forward-use F1): the plan names them in scoreOfRecord, scoreReadout
    # and geometryGate.closingCmd, which readout.mjs, adjudicate.mjs and plan-prose read. The data module renders them
    # with run=<the closing run>; their outputs are the files the default adjudicate entry above reads.
    'scoreOfRecord': ('node tools/titan/score-gate.mjs {base} {run} --watch {planDir}/watchlist.txt --movers 0'
                      ' --json {gateDir}/score-final.json > {gateDir}/score-final.movers0.txt'),
    'scoreReadout': ('node tools/titan/score-gate.mjs {base} {run} --watch {planDir}/watchlist.txt --movers 0.005'
                     ' --json {gateDir}/score-final.movers0005.json > {gateDir}/score-final.txt'),
    'geometryClosing': ('{py} tools/titan/geometry/gate.py {run} {plan} --base {base} --json {gateDir}/geometry-final.json'
                        ' > {gateDir}/geometry-final.out.txt'),
    # The adjudicate command of a plan with NO geometry key (plan_engine GEOMETRY_NA): no --geometry, because no
    # geometry record is ever written for such a plan (the gate refuses "0 keys in scope").
    'adjudicateNoGeometry': 'node tools/titan/adjudicate.mjs {gateDir}/score-final.json {plan}',
}
# Each tool's placeholders: the five plan_engine.TOOL fills for every call, plus what that tool's call site passes
# (HASH_READ passes label; PROBE_READOUT passes run / d / sections / stage1; the data modules render watchlistCheck and
# cellsDump with run=). A placeholder outside its tool's set is refused here (exit 2), and render() refuses one a call
# does not fill: an unfilled placeholder never reaches the plan as literal text.
_COMMON = {'planDir', 'gateDir', 'py', 'base', 'plan'}
_READOUT = _COMMON | {'run', 'd', 'sections', 'stage1'}
TOOL_PLACEHOLDERS = {'hashRead': _COMMON | {'label'}, 'hashReadNote': _COMMON, 'abDiff': _READOUT, 'score': _READOUT,
                     'floors': _READOUT, 'controls': _READOUT, 'geometry': _READOUT, 'adjudicate': _COMMON, 'adjudicateNoGeometry': _COMMON,
                     'watchlistCheck': _COMMON | {'run'}, 'cellsDump': _COMMON | {'run'},
                     'scoreOfRecord': _COMMON | {'run'}, 'scoreReadout': _COMMON | {'run'}, 'geometryClosing': _COMMON | {'run'}}
STDOUT_CLOSED = 'stdout is closed: the report would be lost (nothing written; run with stdout open)'
# The decision files and their shape. A wrong shape is a refusal (exit 2) BEFORE the engine runs: the engine's own
# asserts would otherwise read it as a plan verdict (exit 1), or skip it (a list-shaped restate was applied to nothing at
# exit 0). 'rows' = a JSON list of objects carrying these string keys (more keys are allowed: a row's commit, …);
# restate = an object cell -> object of RESTATE_KEYS; holds = an object of objects.
ROW_KEYS = {'reverted': ('lane', 'unit', 'run', 'rule'), 'contingency': ('lane', 'unit', 'run', 'why'),
            'looks': ('lane', 'cell', 'run', 'open', 'probe', 'picture', 'why')}
DIRECTIONS = ('up-or-stay', 'undirected', 'down-preregistered')     # plan_engine.pred's three
RESTATE_KEYS = {'to': str, 'floor': (int, float, type(None)), 'floorNA': str, 'confidence': str, 'gating': bool,
                'kind': str, 'direction': str, 'directionWhy': str, 'why': str}
REQUIRED = {'runOfRecord': str, 'base': str, 'sharedRoot': str, 'interpreter': str, 'planDir': str, 'gateDir': str,
            'laneTreePrefix': str, 'modules': dict}
OPTIONAL = {'about': str, 'passThreshold': float, 'sectionOrder': list, 'tools': dict}
MODULES = ('lanes', 'expectations', 'decisions')


def parse_args(argv):
    opts, i = {}, 0
    while i < len(argv):
        a = argv[i]
        if a not in VALUE_FLAGS:
            raise UsageError(f'unknown argument: {a}' if a.startswith('-') else f'unexpected positional argument: {a}')
        if a in opts:
            raise UsageError(f'{a} given twice')
        v = argv[i + 1] if i + 1 < len(argv) else None
        if v is None or v == '' or v.startswith('--'):
            raise UsageError(f'{a} given without a value')
        opts[a] = v
        i += 2
    return opts


def resolve_plan(opts):
    """gate_common.plan_path, except that the file itself may be absent (a wave's first generation): its directory
    must exist. Exactly one of --exp / --wave, as for every plan reader."""
    try:
        return gate_common.plan_path(exp=opts.get('--exp'), wave=opts.get('--wave'))
    except UsageError as e:
        prefix = 'plan not found: '
        if not str(e).startswith(prefix):
            raise
        f = str(e)[len(prefix):]
        if not os.path.isdir(os.path.dirname(f)):
            raise UsageError(f'plan directory not found: {os.path.dirname(f)}')
        return f


def staging_name(out, name):
    return os.path.join(out, f'.{name}.plan-build-tmp')


def check_out(out):
    """--out must be writable BEFORE the engine runs: an existing dir (or a creatable one), and each target an
    existing writable regular file or a new name in a writable dir. The staging names must be free: the run never
    deletes, renames or truncates a file it did not create (an input could sit there)."""
    if os.path.exists(out) and not os.path.isdir(out):
        raise UsageError(f'--out is not a directory: {out}')
    probe = out
    while not os.path.exists(probe):
        probe = os.path.dirname(os.path.abspath(probe))
    if not os.path.isdir(probe) or not os.access(probe, os.W_OK | os.X_OK):
        raise UsageError(f'--out cannot be written: {out}')
    for n in ('expectations.json', 'watchlist.txt'):
        f = os.path.join(out, n)
        if os.path.lexists(f) and (not os.path.isfile(f) or not os.access(f, os.W_OK)):
            raise UsageError(f'--out target is not a writable regular file: {f}')
        if os.path.lexists(staging_name(out, n)):
            raise UsageError(f'--out staging name is taken: {staging_name(out, n)} (remove it; this run only removes what it created)')


def safe_chars(value, extra):
    return value != '' and all(ch.isalnum() or ch in extra for ch in value)


def safe_id(value):
    """A run id or a path segment: plain characters, starting with a letter or digit (never '-x', '.' or '..')."""
    return safe_chars(value, '._-') and value[0].isalnum()


def check_decision(kind, path):
    """Refuse (exit 2) a decision file whose SHAPE the engine cannot judge; the engine judges the content (exit 1)."""
    try:
        with open(path, encoding='utf-8') as fh:
            data = json.load(fh)
    except (OSError, ValueError) as e:
        raise UsageError(f'cannot read the decision file {path}: {e}')
    if kind in ROW_KEYS:
        if not isinstance(data, list):
            raise UsageError(f'{path}: {kind}.json must be a JSON list of rows, not {type(data).__name__}')
        for row in data:
            if not isinstance(row, dict) or not all(isinstance(row.get(k), str) and row[k] for k in ROW_KEYS[kind]):
                raise UsageError(f'{path}: every {kind}.json row is an object with the string keys {list(ROW_KEYS[kind])}: {row!r}')
        return
    if not isinstance(data, dict) or not all(isinstance(v, dict) for v in data.values()):
        raise UsageError(f'{path}: {kind}.json must be a JSON object of objects')
    for cell, row in (data.items() if kind == 'restate' else ()):
        bad = sorted(k for k, v in row.items() if k not in RESTATE_KEYS or isinstance(v, bool) != (RESTATE_KEYS[k] is bool)
                     or not isinstance(v, RESTATE_KEYS[k]))
        if bad or row.get('direction', DIRECTIONS[0]) not in DIRECTIONS:
            raise UsageError(f'{path}: restate row {cell!r} has an unknown key or a wrong type / value in {bad or ["direction"]} '
                             f'(keys: {sorted(RESTATE_KEYS)}; direction one of {list(DIRECTIONS)})')


def scan(tpl):
    """A tools template as pieces: ('text', s) and ('ph', name). ONE scanner for the validator (load_data) and the
    renderer (plan_engine.TOOL through cfg['render']), so what is checked is what is filled. A '{' opens a placeholder
    only when it does not follow a '$' and identifier characters and a '}' follow it; any other '{' (a bash group
    '{ cmd; }', a parameter expansion '${var}' or '${n:-0}') is literal text. See unclosed() for '{name ' + blank."""
    out, i, lit = [], 0, 0
    while True:
        j = tpl.find('{', i)
        if j < 0:
            break
        k = tpl.find('}', j + 1)
        name = tpl[j + 1:k] if k > j + 1 else ''
        if name and (j == 0 or tpl[j - 1] != '$') and all(ch.isalnum() or ch == '_' for ch in name):
            out += [('text', tpl[lit:j]), ('ph', name)]
            lit = i = k + 1
        else:
            i = j + 1
    return out + [('text', tpl[lit:])]


def render(tpl, values):
    """Fill each placeholder once (a value is never re-scanned). A placeholder the call does not fill is refused
    (exit 2), never left in the plan as literal text."""
    missing = sorted({s for kind, s in scan(tpl) if kind == 'ph' and s not in values})
    if missing:
        raise UsageError(f'a tools template names {missing}, which this call does not fill: {tpl}')
    return ''.join(s if kind == 'text' else str(values[s]) for kind, s in scan(tpl))


def unclosed(tpl):
    """A '{name' that runs into a blank or the end: a placeholder typo that would render literally. So an awk body
    needs a blank after its brace ('{ print $1 }'): '{print $1}' is refused as unclosed, as is a malformed '${name '."""
    for j, ch in enumerate(tpl):
        m = j + 1
        while ch == '{' and m < len(tpl) and (tpl[m].isalnum() or tpl[m] == '_'):
            m += 1
        if m > j + 1 and (m == len(tpl) or tpl[m].isspace()):
            return tpl[j:m]
    return None


def load_data(path):
    try:
        with open(path, encoding='utf-8') as fh:
            data = json.load(fh)
    except (OSError, ValueError) as e:
        raise UsageError(f'cannot read the per-wave data {path}: {e}')
    if not isinstance(data, dict):
        raise UsageError(f'{path}: the per-wave data must be a JSON object')
    unknown = sorted(set(data) - set(REQUIRED) - set(OPTIONAL))
    if unknown:
        raise UsageError(f'{path}: unknown key(s) {unknown}')
    for k, t in list(REQUIRED.items()) + list(OPTIONAL.items()):
        if k not in data:
            if k in REQUIRED:
                raise UsageError(f'{path}: missing key {k}')
            continue
        ok = isinstance(data[k], (int, float)) and not isinstance(data[k], bool) if t is float else isinstance(data[k], t)
        if not ok or (t is str and data[k] == ''):
            raise UsageError(f'{path}: {k} must be a non-empty JSON {t.__name__}')
    # NaN fails both comparisons, so it is refused here too.
    if 'passThreshold' in data and not 0 < data['passThreshold'] <= 1:
        raise UsageError(f"{path}: passThreshold must be a number in (0, 1], got {data['passThreshold']}")
    # The run ids are echoed into records, file names (cells-<run>.json) and shell commands: an id, never a path.
    # It starts with a letter or digit: '--no-plan' would render as a flag, '..' as a directory.
    for k in ('runOfRecord', 'base'):
        if not safe_id(data[k]):
            raise UsageError(f'{path}: {k} must be a run id of letters, digits and ._-, starting with a letter or digit '
                             '(not a path: --runs-root says where runs live)')
    # planDir / gateDir are pasted into every rendered reader command ('<planDir>/expectations.json'): a relative path
    # whose every segment is a plain name — no leading or trailing '/', no '//', no '.' / '..' / '-x' segment.
    for k in ('planDir', 'gateDir'):
        if not all(safe_id(seg) for seg in data[k].split('/')):
            raise UsageError(f'{path}: {k} must be a relative path of plain segments (letters, digits and ._-, each starting '
                             'with a letter or digit; it is embedded in shell commands)')
    # Strings that end up inside the executable beforeEveryDeviceRun guard: plain characters only.
    if not data['sharedRoot'].startswith('/') or not safe_chars(data['sharedRoot'], '._/-'):
        raise UsageError(f'{path}: sharedRoot must be an absolute path of letters, digits and ._/- (it is embedded in a shell string)')
    if not safe_chars(data['laneTreePrefix'], '._-'):
        raise UsageError(f'{path}: laneTreePrefix must be letters, digits and ._- (it is embedded in a shell string)')
    if set(data['modules']) != set(MODULES) or not all(isinstance(v, str) and v for v in data['modules'].values()):
        raise UsageError(f'{path}: modules must name exactly {list(MODULES)}, each a file')
    if 'sectionOrder' in data and not (data['sectionOrder'] and all(isinstance(s, str) and s for s in data['sectionOrder'])):
        raise UsageError(f'{path}: sectionOrder must be a non-empty list of section names')
    tools = dict(DEFAULT_TOOLS)
    for name, tpl in (data.get('tools') or {}).items():
        if name not in DEFAULT_TOOLS:
            raise UsageError(f'{path}: unknown tool {name!r} (known: {sorted(DEFAULT_TOOLS)})')
        if not isinstance(tpl, str) or not tpl:
            raise UsageError(f'{path}: tool {name} must be a non-empty string')
        tools[name] = tpl
    for name, tpl in tools.items():
        for kind, token in scan(tpl):
            if kind == 'ph' and token not in TOOL_PLACEHOLDERS[name]:
                raise UsageError(f'{path}: tool {name} names an unknown placeholder {{{token}}} '
                                 f'(this tool fills {sorted(TOOL_PLACEHOLDERS[name])})')
        if unclosed(tpl):
            raise UsageError(f'{path}: tool {name} has an unclosed placeholder {unclosed(tpl)!r}')
    data['tools'] = tools
    return data


# ── the hand-off contract (round 4, cross-review forward-use F1) ─────────────────────────────────────────────────────
# The keys the tools DOWNSTREAM of this one read from the plan without a default. A plan written from data that lacked
# one used to pass here and die later — plan-prose on a bare KeyError, land-units --check on "the plan's lane dir
# undefined", adjudicate on `expected.lost` — found one key per run by reading wave 55's data module. Now the plan about
# to be written is checked against this table first, and every offender is listed in ONE refusal (exit 2, nothing
# written). Rows `path type readers`, separated by `;`. Path grammar = plan/plan-prose.py PLAN_KEYS: `.` a key, `*` every
# key of an object, `[]` every element of a list; a parent comes before its children, and the children of an absent
# parent are not visited (an optional parent may be absent: pictureCorrectTally, contingencyUnits, the calibrations).
# null counts as absent except for `any`. Types: plan-prose's JSON types, plus `cmd` (a non-empty string: a command a
# reader runs or prints) and `dir` (a relative path of plain segments, as planDir: land-units compares it with
# <laneDirPrefix><slug>). Readers: P plan/plan-prose.py — every REQUIRED row of fixtures/plan-prose/plan-keys.json
# (plan.test.mjs compares the two tables both ways, so a drift on either side fails) — L land-units.sh --check,
# R readout.mjs, A adjudicate.mjs, G geometry/gate.py, B probe-readout.mjs, C control-check.mjs.
HANDOFF_READERS = {'P': 'plan-prose', 'L': 'land-units --check', 'R': 'readout', 'A': 'adjudicate', 'G': 'geometry gate',
                   'B': 'probe-readout', 'C': 'control-check'}
HANDOFF_KEYS = [tuple(row.split()) for row in '''
    readAgainst str P; base str P,B,A,G; interpreter str P,G; openingGate dict P; openingGate.alsoRun list P;
    lanes dict B,C,G,A,L; lanes.*.predictions list P; lanes.*.predictions[].cell str P;
    lanes.*.predictions[].from str P; lanes.*.predictions[].to str P; lanes.*.predictions[].kind str P;
    lanes.*.predictions[].confidence str P; lanes.*.predictions[].gating bool P; lanes.*.geometryProbes list P;
    lanes.*.geometryProbes[].cmd str P; lanes.*.geometryProbes[].expect dict P;
    lanes.*.geometryProbes[].keyCells dict P; lanes.*.captureCarriers dict P; lanes.*.captureCarriers.web list P;
    lanes.*.captureCarriers.ios list P; lanes.*.captureCarriers.android list P; lanes.*.wireCarriers list P;
    lanes.*.mustNotMove list P; lanes.*.revertUnits dict P; lanes.*.revertUnits.*.revertOrder list P;
    lanes.*.revertUnits.*.commit any P; lanes.*.revertUnits.*.captures dict P;
    lanes.*.revertUnits.*.captures.web list P; lanes.*.revertUnits.*.captures.ios list P;
    lanes.*.revertUnits.*.captures.android list P; lanes.*.stage1Sections list P; lanes.*.probeSections list P;
    lanes.*.dir dir L,P; lanes.*.contingencyUnits.*.commit any P; stage1Probe dict P; stage1Probe.runId any P;
    stage1Probe.sections list P; stage1Probe.unitCoverage dict P; stage1Probe.unitCoverage.*.stage1 any P;
    stage1Probe.unitCoverage.*.stage2Only list P; stage1Probe.readOut dict P; probeRun dict P; probeRun.runId any P;
    probeRun.sections list P; probeRun.readOut dict P; probeRun.notProbed dict|list P;
    probeRun.keysFirstReadAtTheGate list P; beforeEveryDeviceRun str P; stayDegenerateEvenIfPass list P;
    pictureCorrectTally.full[].cell str P; pictureCorrectTally.full[].keys list P;
    pictureCorrectTally.part[].cell str P; pictureCorrectTally.part[].keys list P;
    pictureCorrectTally.paintOrderOnly[].cell str P; pictureCorrectTally.paintOrderOnly[].keys list P;
    ringFenced dict P; ringFenced.test str P; unionCaptureCarriers dict P; unionMayMoveCaptures dict P;
    unionCaptureCarriers.web list P; unionCaptureCarriers.ios list P; unionCaptureCarriers.android list P;
    unionMayMoveCaptures.web list P; unionMayMoveCaptures.ios list P; unionMayMoveCaptures.android list P;
    unionWireCarriers list P; mustNotMoveComplement dict P; mustNotMoveComplement.count any P; geometryGate dict P;
    geometryGate.closingCmd cmd R,P; adjudicate str P; controlCalibrations[].pair any P;
    controlCalibrations[].expect any P; controlCalibrations[].record any P; adjudicateCalibrations[].input any P;
    adjudicateCalibrations[].expect any P; adjudicateCalibrations[].record any P; abArms list P; abArms[].arm any P;
    abArms[].lane any P; abArms[].when any P; abArms[].platforms list P; abArms[].expect any P; planDecisions list P;
    planDecisions[].id str P; planDecisions[].conflict any P; planDecisions[].resolution any P;
    scoreOfRecord cmd R,A,P; scoreReadout cmd R,P; expected dict A; expected.lost list A;
    expected.unmeasuredNow list A; expected.newlyMeasured list A
'''.split(';')]
# A row required only while another key is absent: `path -> the key that waives it` (plan-prose's `unless`, the same
# column in fixtures/plan-prose/plan-keys.json; plan.test.mjs compares the two). A plan with no geometry key carries
# geometryGate.notApplicable (a non-empty sentence) and no closingCmd: nobody can run a gate that has nothing to judge.
HANDOFF_UNLESS = {'geometryGate.closingCmd': 'geometryGate.notApplicable'}
HANDOFF_TYPES = {'str': (str,), 'cmd': (str,), 'dir': (str,), 'list': (list,), 'dict': (dict,), 'bool': (bool,),
                 'str|dict': (str, dict), 'dict|list': (dict, list), 'any': None}


def handoff_slots(doc, path):
    """Every (shown path, parent object, key) the path names in doc (plan-prose's _expand): `*` walks an object's values,
    `[]` a list's elements; a container of another type is not walked (its own row reports it)."""
    toks = path.replace('[]', '.[]').split('.')
    nodes = [(doc, '')]
    for t in toks[:-1]:
        nxt = []
        for node, shown in nodes:
            if t == '*' and isinstance(node, dict):
                nxt += [(v, f'{shown}.{k}' if shown else k) for k, v in node.items()]
            elif t == '[]' and isinstance(node, list):
                nxt += [(v, f'{shown}[{i}]') for i, v in enumerate(node)]
            elif t not in ('*', '[]') and isinstance(node, dict) and t in node:
                nxt.append((node[t], f'{shown}.{t}' if shown else t))
        nodes = nxt
    return [(f'{shown}.{toks[-1]}' if shown else toks[-1], node, toks[-1]) for node, shown in nodes if isinstance(node, dict)]


def waived(doc, path):
    """True when the dotted top-down path names a non-empty string in doc (the `unless` key of a conditional row)."""
    node = doc
    for t in path.split('.'):
        if not isinstance(node, dict) or t not in node:
            return False
        node = node[t]
    return isinstance(node, str) and node.strip() != ''


def check_handoff(doc):
    """Refuses (exit 2) a plan a downstream reader cannot use: every missing key and every value of the wrong type, ONE
    line, each with the readers that need it. Runs on the bytes about to be written (parsed back), so what is checked
    is what the readers get."""
    missing, wrong = [], []
    for path, typ, readers in HANDOFF_KEYS:
        who = '/'.join(HANDOFF_READERS[r] for r in readers.split(','))
        if path in HANDOFF_UNLESS and waived(doc, HANDOFF_UNLESS[path]):
            continue
        for shown, parent, key in handoff_slots(doc, path):
            value = parent.get(key)
            if key not in parent or (value is None and typ != 'any'):
                missing.append(f'{shown} [{who}]')
            elif HANDOFF_TYPES[typ] and not isinstance(value, HANDOFF_TYPES[typ]):
                wrong.append(f'{shown} [{who}] (want {typ}, got {type(value).__name__})')
            elif typ == 'cmd' and not value.strip():
                wrong.append(f'{shown} [{who}] (want cmd, got an empty string)')
            elif typ == 'dir' and not all(safe_id(seg) for seg in value.split('/')):
                wrong.append(f'{shown} [{who}] (want dir: a relative path of plain segments, got {value!r})')
    if missing or wrong:
        raise UsageError('the plan lacks what the downstream tools read (nothing written): ' + '; '.join(
            ([f"{len(missing)} key(s) missing: {', '.join(missing)}"] if missing else []) +
            ([f"{len(wrong)} key(s) of the wrong type: {', '.join(wrong)}"] if wrong else [])) +
            ' — the per-wave data modules must supply them (tools/titan/fixtures/plan/README.md, "hand-off keys")')


def default_section_order(repo_root):
    """gate-driver.sh DEFAULT_SECTIONS, the capture order of every gate (read, never executed)."""
    f = os.path.join(repo_root, 'tools', 'titan', 'gate-driver.sh')
    with open(f, encoding='utf-8') as fh:
        for line in fh:
            if line.startswith('DEFAULT_SECTIONS="'):
                return f, line.split('"')[1].split()
    raise UsageError(f'no DEFAULT_SECTIONS line in {f}: give plan.json sectionOrder')


def check_inputs_not_outputs(out, inputs):
    """An input that IS an output name (also through another letter case, a hard link or a symlink) would be
    overwritten by the plan: refuse. The installed plan is not in `inputs`: --out = the plan dir regenerates in place."""
    for n in ('expectations.json', 'watchlist.txt'):
        f = os.path.join(out, n)
        for i in inputs:
            if os.path.exists(f) and os.path.samefile(i, f):
                raise UsageError(f'an input is also an output of this run: {i} is {f}')


def build_cfg(argv):
    opts = parse_args(argv)
    plan = resolve_plan(opts)
    if '--out' not in opts:
        raise UsageError('--out <dir> is required (nothing is written beside the script)')
    check_out(opts['--out'])
    plan_dir = os.path.dirname(os.path.abspath(plan))
    data_file = opts.get('--data') or os.path.join(plan_dir, 'plan.json')
    if not os.path.isfile(data_file):
        raise UsageError(f'no per-wave data: {data_file} does not exist (give --data <plan.json>)')
    data = load_data(data_file)
    # A plan.json copied from another wave renders that wave's paths: its planDir must name the directory --exp names.
    if os.path.basename(data['planDir']) != os.path.basename(plan_dir):
        raise UsageError(f"{data_file}: planDir {data['planDir']} does not name the plan directory {plan_dir}")
    data_dir = os.path.dirname(os.path.abspath(data_file))
    modules = {k: os.path.join(data_dir, v) for k, v in data['modules'].items()}
    for k, f in modules.items():
        if not os.path.isfile(f):
            raise UsageError(f'{data_file}: modules.{k} not found: {f}')
    run_dir = gate_common.require_run(data['runOfRecord'], runs_root=opts.get('--runs-root'))
    code_paths_file = opts.get('--code-paths') or os.path.join(gate_common.TITAN_DIR, 'code-paths.txt')
    code_paths = gate_common.read_code_paths(code_paths_file)
    if not code_paths:
        raise UsageError(f'code-paths file has no pathspec: {code_paths_file}')
    if any("'" in p for p in code_paths):
        raise UsageError(f"a pathspec in {code_paths_file} holds a single quote (it is embedded in a shell string)")
    decisions = {}
    for k in ('reverted', 'restate', 'contingency', 'looks', 'holds'):
        f = opts.get(f'--{k}') or os.path.join(plan_dir, 'probe-decisions', f'{k}.json')
        if not os.path.isfile(f):
            raise UsageError(f'decision file not found: {f}')
        check_decision(k, f)
        decisions[k] = f
    check_inputs_not_outputs(opts['--out'], [data_file, code_paths_file, *modules.values(), *decisions.values()])
    order_file = None
    order = data.get('sectionOrder')
    if order is None:
        order_file, order = default_section_order(gate_common.REPO_ROOT)
    # Only the decision overrides change content; location flags (--out, --data, --runs-root, …) never do, and the
    # data / code-paths files are recorded by sha256 in generatedWith.inputs.
    argv_record = []
    for i, a in enumerate(argv):
        if a in DECISION_FLAGS:
            argv_record += [a, argv[i + 1]]
    return opts['--out'], {
        'planDirAbs': plan_dir, 'installedPlan': os.path.abspath(plan), 'repoRoot': str(gate_common.REPO_ROOT),
        'runDir': run_dir, 'dataFile': data_file, 'modules': modules, 'decisionFiles': decisions,
        'codePathsFile': code_paths_file, 'codePaths': code_paths, 'argvRecord': argv_record,
        'sectionOrder': order, 'sectionOrderFile': order_file,
        'scriptShown': os.path.relpath(os.path.realpath(__file__), gate_common.REPO_ROOT),
        'runOfRecord': data['runOfRecord'], 'base': data['base'], 'sharedRoot': data['sharedRoot'],
        'interpreter': data['interpreter'], 'planDir': data['planDir'], 'gateDir': data['gateDir'],
        'laneTreePrefix': data['laneTreePrefix'], 'passThreshold': float(data.get('passThreshold', 0.95)),
        'tools': data['tools'], 'render': render,
    }


def emit(text):
    """The one way to stdout: write + flush inside main, so a closed stdout (None: fd 1 was closed at start) or a
    reader that closed the pipe surfaces where the catch-all sees it."""
    if sys.stdout is None:
        raise UsageError(STDOUT_CLOSED)
    sys.stdout.write(text)
    sys.stdout.flush()


def main(argv):
    if argv in (['-h'], ['--help']):
        emit(USAGE + '\n')
        return 0
    if not __debug__:
        raise UsageError('the plan checks are asserts, which python -O / PYTHONOPTIMIZE compiles out: run without them')
    out, cfg = build_cfg(argv)
    if sys.stdout is None:                  # refuse BEFORE the engine runs: nothing is written for a lost report
        raise UsageError(STDOUT_CLOSED)
    ns = runpy.run_path(os.path.join(HERE, 'plan_engine.py'), init_globals={'__plan_cfg__': cfg})
    check_handoff(json.loads(ns['RESULT']['expectations.json']))     # the readers' keys, on the bytes to be written
    # Every check passed: write both files (each to a temporary name first, renamed only when both are on disk, so
    # a failed write never leaves one new file beside one old one), then print the report. A staging name is created
    # exclusively ('x'): a file that appeared there since check_out is never truncated, renamed or removed.
    os.makedirs(out, exist_ok=True)
    created = []
    try:
        for name, text in ns['RESULT'].items():
            tmp = staging_name(out, name)
            with open(tmp, 'x', encoding='utf-8') as fh:
                created.append((tmp, os.path.join(out, name)))
                fh.write(text)
        for tmp, final in created:
            os.replace(tmp, final)
    finally:
        for tmp, _ in created:              # only what this run created and did not rename
            if os.path.lexists(tmp):
                os.remove(tmp)
    emit(''.join(line + '\n' for line in ns['REPORT']))
    return 0


def first_line(e):
    return str(e).split('\n')[0]


def complain(text, stack=False):
    """The verdict line on stderr. It never raises: a closed stderr (None), a closed pipe or a failing flush loses the
    line, never the exit code. (print(file=None) would write to STDOUT: hence the explicit None test.)"""
    try:
        if sys.stderr is not None:
            sys.stderr.write(text + '\n')
            if stack:
                import traceback
                traceback.print_exc(file=sys.stderr)
            sys.stderr.flush()
    except BaseException:  # noqa: BLE001
        pass


def settle():
    """After the verdict: a stream whose flush fails (a closed pipe) would fail again at interpreter shutdown (exit
    120 + an 'Exception ignored' message): point its file descriptor at /dev/null. A None stream needs nothing."""
    for stream in (sys.stdout, sys.stderr):
        try:
            if stream is not None:
                stream.flush()
        except BaseException:  # noqa: BLE001
            try:
                os.dup2(os.open(os.devnull, os.O_WRONLY), stream.fileno())
            except BaseException:  # noqa: BLE001
                pass


def cli(argv):
    """The ONE catch-all: every outcome becomes one exit code and at most one line (plus the stack under TITAN_DEBUG)."""
    for stream in (sys.stdout, sys.stderr):
        try:
            stream.reconfigure(encoding='utf-8')
        except (AttributeError, ValueError):    # None (closed) or not a TextIOWrapper
            pass
    try:
        return main(argv)
    except UsageError as e:
        complain(f'{USAGE}\n  REFUSED — {e}')
        return 2
    except AssertionError as e:
        complain(f'PLAN REFUSED — a plan check failed: {first_line(e)} (exit 1; nothing written)')
        return 1
    except BaseException as e:  # noqa: BLE001 — the exit-code rule: anything that stops the tool is exit 2, one line
        # BaseException, not Exception: a SystemExit or KeyboardInterrupt raised inside a data module stops the tool too.
        complain(f'REFUSED — could not finish: {type(e).__name__}: {first_line(e)} (exit 2; TITAN_DEBUG=1 prints the stack)',
                 stack=bool(os.environ.get('TITAN_DEBUG')))
        return 2


if __name__ == '__main__':
    try:
        code = cli(sys.argv[1:])
    except BaseException:  # noqa: BLE001 — complain() never raises; this only guards the exit code itself
        code = 2
    settle()
    sys.exit(code)
