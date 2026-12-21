#!/usr/bin/env python3
# tools/titan/plan/plan-prose.py — keeps a wave's PLAN.md numbers equal to its GENERATED files (wave-54 lesson 11: "a commit
# that regenerates expectations.json restates every prose number it changes in the same commit, or the prose cites the
# generated file instead of carrying numbers").
#
# Why it exists: every number PLAN.md takes from a generated file sits inside a marked block
#     <!-- gen:NAME (plan-prose.py; do not edit by hand) --> … <!-- /gen:NAME -->
# that this tool renders from expectations.json / plan-build.out.txt / the cells snapshot / landing-manifest.json, so a
# regeneration is followed by --fill (the restatement, in the same commit) and --check turns red until it is. Wave 55 kept
# its copy beside its plan and found every input from its own location, so the next wave would have had to fork it. This
# shared copy takes the plan by --exp / --wave and reads every per-wave value from a small prose data file (--prose, or an
# optional plan key `planProse`): see fixtures/plan-prose/README.md for the keys.
#
# Provenance: tools/titan/results/wave55-plan/plan-prose.py, git blob 999b19fed2eeb3239dcc0edb2e5bb0cf6e0d32ad. The renderers
# and the seven checks are that file's, line for line; what changed is where the inputs and the per-wave literals come from:
# the run-of-record name (citation regex, header, check messages), the cells file name, the "open run" column label, the
# default A/B "against" run, the readerChanges heading and the wave-55 landing rules (C10, NB-ios < U3-ios, C7) are data.
#
# What --check asserts (exit 1 on any violation, every violation printed):
#   1. every gen block equals its fresh rendering, and every renderer's block is present exactly once;
#   2. §9 has a table row "| <id> |" for every planDecisions id;
#   3. every hand-written cell citation "<runOfRecord> <sec>/<test> <web|ios|android> <P|f> <ssim>" outside the gen blocks
#      equals the cells snapshot (the scorer's own loadRun);
#   4. the ```landing-order``` block lists every revert unit exactly once, in an order that honours each lane's revertOrder,
#      each lane's landingOrder, and the per-wave landingRules of the prose data file;
#   5. every lane has its "### L<n> · <name>" heading;
#   6. every landing-manifest.json unit is a revert (or contingency) unit of expectations.json with the SAME revertOrder;
#   7. no REGENERABLE count is hand-typed outside the gen blocks (the STRAY list below).
# Pure JSON / text: no image is decoded, no run directory is read, nothing is built or executed. --fill rewrites PLAN.md
# (or writes --out, never over one of its inputs); --check and --render write nothing. Exit 0 holds / written, 1 violations,
# 2 usage, missing or malformed input (bad JSON, an unknown prose key, a landing rule that names no lane or unit, required
# plan / manifest / cells keys missing or mistyped — all of them in ONE refusal, see PLAN_KEYS; optional keys render neutrally).
import hashlib, json, os, re, sys
from pathlib import Path

sys.dont_write_bytecode = True      # --check writes nothing: no __pycache__ beside gate_common.py, even without -B
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))       # tools/titan, for the shared run / plan resolution
try:
    import gate_common  # noqa: E402
except ImportError as e:            # a copy run without tools/titan/gate_common.py one folder up (the old fork habit): exit 2
    print(f'REFUSED — could not finish: {type(e).__name__}: {e} (plan-prose.py needs tools/titan/gate_common.py) (exit 2)',
          file=sys.stderr)
    sys.exit(2)

USAGE = ('usage: plan-prose.py (--fill [--out FILE] | --check | --render NAME) (--exp FILE | --wave NN) '
         '[--prose FILE] [--cells FILE] [--report FILE] [--landing FILE] [PLAN.md]')
VALUE_FLAGS = ('--exp', '--wave', '--prose', '--cells', '--report', '--landing', '--render', '--out')
BARE_FLAGS = ('--fill', '--check')
# The prose data keys (README grammar) and the JSON type each must have. An unknown key is refused: a misspelled
# `landingRule` would otherwise switch the wave's landing rules off unseen, where wave 55's rules were code and a typo
# raised. A wrong type is refused too: a string probeNoteKeys is iterated by character and a null label renders "None",
# and --check would then HOLD on the wrong render (verify round, N3).
_STR = (lambda v: isinstance(v, str), 'a JSON string')
PROSE_TYPES = {'about': _STR, 'runOfRecord': _STR, 'cellsFile': _STR, 'openRunLabel': _STR, 'armAgainst': _STR,
               'readerChangesLabel': _STR,
               'probeNoteKeys': (lambda v: isinstance(v, list) and all(isinstance(x, str) for x in v), 'a JSON list of strings'),
               'landingRules': (lambda v: isinstance(v, list), 'a JSON list of {before, after, why}')}
RULE_KEYS = ('before', 'after', 'why')
RULE_SIDE = re.compile(r'(L[0-9]+):(\*|[^\s:*]+)')                # "L<n>:<unit>" or "L<n>:*", matched whole (fullmatch)
LANE_ID = re.compile(r'(L[0-9]+)-(.+)', re.S)                      # "L<n>-<name>": the short id every block and check keys on
PLATS = ('web', 'ios', 'android')
# 7. a regenerable count typed by hand outside the gen blocks — it drifts on the next regeneration unseen (wave-55 round 1, S7).
STRAY = [r'\b\d+ revert units\b', r'\b\d+ of the \d+\b', r'\ball \d+ (?:gating )?keys\b', r'\bproves that all \d+\b', r'\b\d+ registered patches\b',
         r'\b\d+ list entries\b', r'^\s*- L\d: \d+ —', r'\[(?:M|X|F|S|W|C|I|K|PO)\] ×\d+', r'\bthe \d+ gating (?:keys|rows|flip rows|predictions)\b',
         r'\bthe \d+ controls\b', r'\b\d+ in full\b', r'\b\d+ withdrawn\b', r'\bmay-move (?:android )?\d+\b', r'\b\d+ may-move (?:stems|captures)\b']

# ── the keys the renderers and checks read (round 4, forward-use F1 / F2) ─────────────────────────────────────────────
# Wave 55's renderers indexed every key directly, so a plan written by plan/plan-build.py (which emits the engine's keys,
# not wave 55's hand-written prose) died on ONE KeyError per run. Every read is declared here instead: a REQUIRED key
# (one plan-build emits and a check or a structure relies on) missing or of the wrong JSON type is refused ONCE, every
# offender listed (exit 2); an OPTIONAL key (prose only) that is absent or null renders neutrally — NR, [] or {} — and
# never changes a plan that carries it (wave 55 carries all of them: its goldens are untouched). Path grammar: `.` a
# key, `*` every key of an object, `[]` every element of a list; a parent is listed before its children, and children
# of a parent that is missing or of the wrong type are not visited (the parent is the one reported).
# fixtures/plan-prose/plan-keys.json is this table as JSON (plan_keys_doc(), pinned by a test) for plan-build to read.
NR = 'not recorded'
_TYPES = {'str': (str,), 'list': (list,), 'dict': (dict,), 'bool': (bool,), 'number': (int, float),
          'str|dict': (str, dict), 'dict|list': (dict, list), 'any': None}
_DEFAULT = {'str': NR, 'list': [], 'dict': {}, 'str|dict': NR, 'dict|list': {}, 'any': NR}


def _k(spec, blocks, default=None, unless=None):
    """One table row from 'R key type' / 'O key type' (R required, O optional) and the blocks that read it. `unless`: a
    required row that another key waives — required only while that key (a dotted path from the top) is absent or not a
    non-empty string (the closing step's no-geometry plan: geometryGate.notApplicable waives the closing command)."""
    req, key, typ = spec.split()
    return {'key': key, 'required': req == 'R', 'type': typ, 'blocks': blocks.split(), **({'default': default} if default is not None else {}),
            **({'unless': unless} if unless is not None else {})}


_LANE_FACTS, _PRED = 'L<n>-facts', 'movement union L<n>-predictions'
PLAN_KEYS = [
    _k('R readAgainst str', 'header'), _k('R base str', 'header'), _k('R interpreter str', 'header'),
    _k('R openingGate dict', 'header opening'), _k('O openingGate.recorded str', 'header'), _k('O openingGate.cmd str', 'opening'),
    _k('O openingGate.expect str', 'opening'), _k('R openingGate.alsoRun list', 'opening'), _k('O openingGate.onDivergence str', 'opening'),
    _k('R lanes.*.predictions list', _PRED + ' tally-by-lane'), _k('R lanes.*.predictions[].cell str', _PRED),
    _k('R lanes.*.predictions[].from str', _PRED), _k('R lanes.*.predictions[].to str', _PRED),
    _k('R lanes.*.predictions[].kind str', _PRED), _k('R lanes.*.predictions[].confidence str', _PRED),
    _k('R lanes.*.predictions[].gating bool', 'union L<n>-predictions'),
    _k('R lanes.*.geometryProbes list', 'tally tally-by-lane stage1-required L<n>-geometry'),
    _k('R lanes.*.geometryProbes[].cmd str', 'tally-by-lane L<n>-geometry'), _k('R lanes.*.geometryProbes[].expect dict', 'tally-by-lane L<n>-geometry'),
    _k('R lanes.*.geometryProbes[].keyCells dict', 'stage1-required'),
    _k('R lanes.*.captureCarriers dict', 'union ' + _LANE_FACTS)] + \
    [_k(f'R lanes.*.captureCarriers.{p} list', 'union ' + _LANE_FACTS) for p in PLATS] + [
    _k('R lanes.*.wireCarriers list', 'union ' + _LANE_FACTS), _k('R lanes.*.mustNotMove list', 'union ' + _LANE_FACTS),
    _k('R lanes.*.revertUnits dict', 'union landing-order ' + _LANE_FACTS + ' --check:4,6'),
    _k('R lanes.*.revertUnits.*.revertOrder list', _LANE_FACTS + ' --check:4,6'), _k('R lanes.*.revertUnits.*.commit any', _LANE_FACTS),
    _k('R lanes.*.revertUnits.*.captures dict', _LANE_FACTS)] + \
    [_k(f'R lanes.*.revertUnits.*.captures.{p} list', _LANE_FACTS) for p in PLATS] + [
    _k('R lanes.*.stage1Sections list', 'stage1-required ' + _LANE_FACTS), _k('R lanes.*.probeSections list', _LANE_FACTS),
    _k('O lanes.*.stage1Decision str', 'stage1-required ' + _LANE_FACTS), _k('O lanes.*.dir str', _LANE_FACTS),
    _k('O lanes.*.briefs list', _LANE_FACTS), _k('O lanes.*.ownership dict', _LANE_FACTS), _k('O lanes.*.ownership.owned list', _LANE_FACTS),
    _k('O lanes.*.ownership.seams list', _LANE_FACTS), _k('O lanes.*.ownership.readOnly list', _LANE_FACTS),
    _k('O lanes.*.carrierRule str|dict', _LANE_FACTS), _k('O lanes.*.contingencyUnits dict', 'union ' + _LANE_FACTS),
    _k('R lanes.*.contingencyUnits.*.commit any', _LANE_FACTS),
    _k('O lanes.*.contingencyUnits.*.trigger str', _LANE_FACTS), _k('O lanes.*.contingencyUnits.*.onLand str', _LANE_FACTS),
    _k('R stage1Probe dict', 'stage1-required probes'), _k('R stage1Probe.runId any', 'probes'), _k('R stage1Probe.sections list', 'stage1-required probes'),
    _k('R stage1Probe.unitCoverage dict', 'probes'), _k('R stage1Probe.unitCoverage.*.stage1 any', 'probes'),
    _k('R stage1Probe.unitCoverage.*.stage2Only list', 'probes'), _k('R stage1Probe.readOut dict', 'probes'),
    _k('O stage1Probe.cmd str', 'probes'), _k('O stage1Probe.readWith str', 'probes'), _k('O stage1Probe.decides list', 'probes'),
    _k('R probeRun dict', 'probes'), _k('R probeRun.runId any', 'probes'), _k('R probeRun.sections list', 'probes'),
    _k('R probeRun.readOut dict', 'probes'), _k('R probeRun.notProbed dict|list', 'probes'),
    _k('R probeRun.keysFirstReadAtTheGate list', 'probes'), _k('O probeRun.cmd str', 'probes'),
    _k('R beforeEveryDeviceRun str', 'probes'), _k('R stayDegenerateEvenIfPass list', 'movement degenerate'),
    _k('O degenerateByConstruction list', 'movement degenerate'),
    _k('O expected dict', 'movement'), _k('O expected.lost list', 'movement'), _k('O expected.unmeasuredNow list', 'movement'),
    _k('O expected.newlyMeasured list', 'movement'), _k('O expected.fixtureNet any', 'movement'),
    _k('O pictureCorrectTally dict', 'tally tally-by-lane'), _k('O pictureCorrectTally.rule str', 'tally'),
    _k('O pictureCorrectTally.full list', 'tally tally-by-lane'), _k('O pictureCorrectTally.part list', 'tally'),
    _k('O pictureCorrectTally.paintOrderOnly list', 'tally tally-by-lane'), _k('O pictureCorrectTally.withdrawn list', 'tally tally-by-lane'),
    _k('O pictureCorrectTally.paintOrderOnlyRule str', 'tally', default='')] + \
    [_k(f'R pictureCorrectTally.{p}[].{k} {t}', 'tally tally-by-lane') for p in ('full', 'part', 'paintOrderOnly') for k, t in (('cell', 'str'), ('keys', 'list'))] + [
    _k('O degenerateRetirement any', 'degenerate'), _k('O degenerateRetirementCheck dict', 'degenerate'),
    _k('O degenerateRetirementCheck.script str', 'degenerate'), _k('O degenerateRetirementCheck.lineEndsWith str', 'degenerate'),
    _k('O degenerateRetirementCheck.units dict', 'degenerate'), _k('O degenerateRetirementCheck.keys dict', 'degenerate'),
    _k('R ringFenced dict', 'degenerate'), _k('R ringFenced.test str', 'degenerate'), _k('O ringFenced.rule str', 'degenerate'),
    _k('O recordedWall list', 'degenerate'), _k('R unionCaptureCarriers dict', 'union'), _k('R unionMayMoveCaptures dict', 'union')] + \
    [_k(f'R {u}.{p} list', 'union') for u in ('unionCaptureCarriers', 'unionMayMoveCaptures') for p in PLATS] + [
    _k('R unionWireCarriers list', 'union'), _k('R mustNotMoveComplement dict', 'union'), _k('R mustNotMoveComplement.count any', 'union'),
    _k('O mustNotMoveComplement.rule str', 'union'), _k('O wireRenumbering dict', 'union'), _k('O wireRenumbering.rule str', 'union'),
    _k('O wireRenumbering.expectedShadow any', 'union'), _k('O wireRenumbering.noShadowFrom str', 'union'),
    _k('O scoreOfRecord str', 'record'), _k('R geometryGate dict', 'record'), _k('R geometryGate.closingCmd str', 'record', unless='geometryGate.notApplicable'),
    _k('O geometryGate.notApplicable str', 'record', default=''),
    _k('O geometryGate.what str', 'record'), _k('R adjudicate str', 'record'), _k('O scoreReadout str', 'record'),
    _k('O corpusSnapshotSource str', 'record'), _k('O closingGateFiles dict', 'record'), _k('O readerChanges dict', 'record'),
    _k('O controlCalibrations list', 'record'), _k('O adjudicateCalibrations list', 'record')] + \
    [_k(f'R {c}[].{k} any', 'record') for c, ks in (('controlCalibrations', 'pair expect record'), ('adjudicateCalibrations', 'input expect record'))
     for k in ks.split()] + [
    _k('O revertRule list', 'revert-rule'),
    _k('R abArms list', 'ab-arms'), _k('R abArms[].arm any', 'ab-arms'), _k('R abArms[].lane any', 'ab-arms'), _k('R abArms[].when any', 'ab-arms'),
    _k('R abArms[].platforms list', 'ab-arms'), _k('R abArms[].expect any', 'ab-arms'),
    _k('O abRead dict', 'ab-arms'), _k('O abRead.runId any', 'ab-arms'), _k('O abRead.runner any', 'ab-arms'),
    _k('O abRead.cmd any', 'ab-arms'), _k('O abRead.order any', 'ab-arms'),
    _k('R planDecisions list', 'plan-decisions --check:2'), _k('R planDecisions[].id str', 'plan-decisions --check:2'),
    _k('R planDecisions[].conflict any', 'plan-decisions'), _k('R planDecisions[].resolution any', 'plan-decisions')]
LANDING_KEYS = [
    _k('R units list', 'landing-order --check:6'), _k('R units[].seq number', 'landing-order'), _k('R units[].lane str', 'landing-order --check:6'),
    _k('R units[].unit str', 'landing-order --check:6'), _k('R units[].kind str', 'landing-order --check:6'),
    _k('R units[].revertOrder list', '--check:6'), _k('O units[].seams list', 'landing-order'),
    _k('R units[].seams[].patch str', 'landing-order'), _k('R units[].seams[].seamFile str', 'landing-order'),
    _k('O about str', 'landing-order'), _k('O counts dict', 'landing-order'), _k('O counts.revertUnits any', 'landing-order'),
    _k('O counts.optional list', 'landing-order'), _k('O counts.contingency list', 'landing-order'), _k('O seamFiles dict', 'landing-order'),
    _k('O orderConstraints list', 'landing-order'), _k('R orderConstraints[].before any', 'landing-order'),
    _k('R orderConstraints[].after any', 'landing-order'), _k('R orderConstraints[].why any', 'landing-order'),
    _k('O deliveryContract dict', 'landing-order'), _k('O sharedPaths list', 'landing-order')]
CELLS_KEYS = [_k('R totals dict', 'header movement')] + [_k(f'R totals.{p} list', 'header movement') for p in PLATS] + \
    [_k('R cells dict', 'header --check:3')]


def _expand(doc, path):
    """Every (shown path, parent object, key) the path names in doc; containers of another type are skipped (their own row
    reports them)."""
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


def _waived(doc, path):
    """True when the dotted path from the top of doc names a non-empty string (the `unless` key of a conditional row)."""
    node = doc
    for t in path.split('.'):
        if not isinstance(node, dict) or t not in node:
            return False
        node = node[t]
    return isinstance(node, str) and node.strip() != ''


def conform(doc, table, what):
    """Sets every absent / null OPTIONAL key of doc to its neutral value (doc is a fresh parse, changed in place; nothing is
    returned), or raises ONE refusal naming every missing REQUIRED key and every value of the wrong JSON type."""
    missing, wrong = [], []
    for row in table:
        typ = row['type']
        if row.get('unless') and _waived(doc, row['unless']):
            continue                                  # waived: absent stays absent (the renderer says why)
        for shown, parent, key in _expand(doc, row['key']):
            if key not in parent or (parent[key] is None and (not row['required'] or typ != 'any')):     # null = absent (F2)
                if row['required']:
                    missing.append(shown)
                else:
                    parent[key] = json.loads(json.dumps(row.get('default', _DEFAULT[typ])))     # a fresh copy per slot
            elif _TYPES[typ] and not (isinstance(parent[key], _TYPES[typ]) and not (typ == 'number' and isinstance(parent[key], bool))):
                wrong.append(f'{shown} (want {typ}, got {type(parent[key]).__name__})')
    if missing or wrong:
        raise gate_common.UsageError(
            f'{what} cannot be rendered: ' + '; '.join(
                ([f"{len(missing)} required key(s) missing: {', '.join(missing)}"] if missing else []) +
                ([f"{len(wrong)} key(s) of the wrong JSON type: {', '.join(wrong)}"] if wrong else [])) +
            ' (fixtures/plan-prose/plan-keys.json lists every key plan-prose reads)')


def plan_keys_doc():
    """PLAN_KEYS / LANDING_KEYS / CELLS_KEYS as one JSON document: fixtures/plan-prose/plan-keys.json is this, verbatim."""
    return {'about': 'Every key plan/plan-prose.py reads, by input. required: missing or mistyped is refused once, every offender '
                     'listed (exit 2). optional: absent or null renders as default. type: the JSON type (any = rendered as '
                     'text). blocks: the gen blocks (L<n>-* per lane) and --check rules that read it. unless: a required key waived '
                     'while that key is a non-empty string (a plan with no geometry key has no closing command). GENERATED from '
                     'plan-prose.py PLAN_KEYS (a test pins the bytes); never hand-edited.',
            'neutralString': NR, 'plan': PLAN_KEYS, 'landingManifest': LANDING_KEYS, 'cellsSnapshot': CELLS_KEYS}


def parse_args(argv):
    """argv → (opts dict, positionals). A value flag without its value, or an unknown flag, is a usage error (exit 2),
    never silently eaten (CONTRACT §2 Parameters)."""
    opts, pos, i = {}, [], 0
    while i < len(argv):
        a = argv[i]
        if a in VALUE_FLAGS:
            if i + 1 >= len(argv) or argv[i + 1].startswith('--'):
                raise gate_common.UsageError(f'{a} given without a value')
            opts[a] = argv[i + 1]; i += 2; continue
        if a in BARE_FLAGS:
            opts[a] = True
        elif a.startswith('--'):
            raise gate_common.UsageError(f'unknown flag {a}')
        else:
            pos.append(a)
        i += 1
    return opts, pos


def read_bytes(path, what):
    """An input's bytes, or a usage refusal naming it: missing, a directory or unreadable is exit 2, not a traceback."""
    if not os.path.exists(path):
        raise gate_common.UsageError(f'{what} not found: {path}')
    try:
        with open(path, 'rb') as fh:
            return fh.read()
    except OSError as e:
        raise gate_common.UsageError(f'{what} not readable: {path} ({e.strerror})')


def load_json(path, what, want=dict):
    """A JSON input of the wanted root type, or a usage refusal naming it (exit 2, so a caller reading only the exit code
    can tell malformed input from a RED)."""
    raw = read_bytes(path, what)
    try:
        val = json.loads(raw.decode('utf-8'))
    except ValueError as e:                                  # JSONDecodeError and UnicodeDecodeError are both ValueErrors
        raise gate_common.UsageError(f'{what} is not valid UTF-8 JSON: {path} ({e})')
    if not isinstance(val, want):
        raise gate_common.UsageError(f'{what} must be a JSON {want.__name__}: {path}')
    return val, hashlib.sha256(raw).hexdigest()


def read_text(path, what):
    """A UTF-8 text input, or a usage refusal naming it."""
    try:
        return read_bytes(path, what).decode('utf-8')
    except UnicodeDecodeError as e:
        raise gate_common.UsageError(f'{what} is not UTF-8: {path} ({e})')


def esc(s):
    """A string inside a markdown table cell: GFM needs every '|' escaped (also inside code spans) and no newline."""
    return str(s).replace('|', '\\|').replace('\n', ' ')


def code(s):
    """Inline code for a verbatim string; a backtick inside it widens the fence."""
    s = str(s)
    return f'`` {s} ``' if '`' in s else f'`{s}`'


class Prose:
    """The inputs of one plan, plus every renderer. The renderer bodies are wave 55's, with EXP / CELLS / … as attributes."""

    def __init__(self, exp, exp_sha, cells, report, landing, landing_sha, data):
        self.EXP, self.EXP_SHA, self.CELLS, self.REPORT = exp, exp_sha, cells, report
        self.LANDING, self.LANDING_SHA, self.D = landing, landing_sha, data
        self.LANES = exp['lanes']
        self.SHORT = {lid.split('-', 1)[0]: lid for lid in self.LANES}          # 'L1' → 'L1-hyphen-ios-linebox'
        self.RUN = data['runOfRecord']
        self.RENDERERS = {'header': self.r_header, 'plan-build-report': self.r_report, 'movement': self.r_movement,
                          'tally': self.r_tally, 'tally-by-lane': self.r_tally_by_lane, 'stage1-required': self.r_stage1_required,
                          'degenerate': self.r_degenerate, 'union': self.r_union, 'record': self.r_record, 'probes': self.r_probes,
                          'revert-rule': self.r_revert, 'ab-arms': self.r_arms, 'opening': self.r_opening,
                          'plan-decisions': self.r_decisions, 'landing-order': self.r_landing}
        for lid in self.LANES:                       # per-lane blocks, in lane order (the order --fill's "missing" list prints)
            s = lid.split('-', 1)[0]
            self.RENDERERS[f'{s}-facts'] = (lambda x: lambda: self.r_facts(x))(lid)
            self.RENDERERS[f'{s}-predictions'] = (lambda x: lambda: self.r_predictions(x))(lid)
            self.RENDERERS[f'{s}-geometry'] = (lambda x: lambda: self.r_geometry(x))(lid)

    # ── global blocks ──────────────────────────────────────────────────────────────────────────────────────────────────
    def r_header(self):
        CELLS, EXP = self.CELLS, self.EXP
        t = CELLS['totals']
        tot = ' · '.join(f"{p} {t[p][0]}/{t[p][1]}" for p in PLATS)
        return '\n'.join([
            f"- Run of record **`{CELLS['run']}`**: {tot}, {len(CELLS['cells'])} scored cells (`{self.D['cellsFile']}` `totals`, "
            "written by `snapshot-cells.mjs` with the scorer's own `loadRun`).",
            f"- `expectations.json` sha256 `{self.EXP_SHA}`: readAgainst `{EXP['readAgainst']}`, base `{EXP['base']}`, "
            f"interpreter {code(EXP['interpreter'])}.",
            f"- Opening gate (`expectations.json` `openingGate.recorded`): {EXP['openingGate']['recorded']}",
        ])

    def r_report(self):
        """plan-build.out.txt verbatim: the generator's own count of everything PLAN.md would otherwise retype."""
        return '```text\n' + self.REPORT.rstrip('\n') + '\n```'

    def flip_tiers(self):
        """The generator's tiering, verbatim (f→P rows only; DEGENERATE ones included — the scorer counts them)."""
        flips = {p: {'HIGH/MED-HIGH': [], 'MED/MED-LOW': [], 'LOW': []} for p in PLATS}
        for l in self.LANES.values():
            for p in l['predictions']:
                if p['kind'] == 'non-corpus' or not p['from'].startswith('f') or not p['to'].startswith('P'):
                    continue
                plat = p['cell'].rsplit(' ', 1)[1]; c = p['confidence']
                tier = 'HIGH/MED-HIGH' if c.startswith(('HIGH', 'MED-HIGH')) else ('MED/MED-LOW' if c.startswith('MED') else 'LOW')
                flips[plat][tier].append(p['cell'].rsplit(' ', 1)[0].replace('.html', ''))
        return flips

    def r_movement(self):
        EXP = self.EXP
        t = self.CELLS['totals']; f = self.flip_tiers()
        dbc = set(EXP['degenerateByConstruction'])
        stay = {' '.join(e.split(' ')[:2]) for e in EXP['stayDegenerateEvenIfPass']}      # "<sec>/<test>.html <platform>"
        lines = [f"| platform | {self.D['openRunLabel']} | HIGH / MED-HIGH flips | line | MED / MED-LOW flips | ceiling (the scorer's count) | "
                 'flips on `stayDegenerateEvenIfPass` (never claimed) | flips in `degenerateByConstruction` (a gain only when retired) | LOW (never counted) |',
                 '|---|---|---|---|---|---|---|---|---|']
        for p in PLATS:
            hi, med, low = f[p]['HIGH/MED-HIGH'], f[p]['MED/MED-LOW'], f[p]['LOW']
            never = [c for c in hi + med if f'{c}.html {p}' in stay]
            dbcl = [c for c in hi + med if c + '.html' in dbc]
            lines.append(f"| {p} | {t[p][0]}/{t[p][1]} | +{len(hi)} {esc(', '.join(hi)) or '—'} | **{t[p][0] + len(hi)}** | "
                         f"+{len(med)} {esc(', '.join(med)) or '—'} | **{t[p][0] + len(hi) + len(med)}** | {len(never)} {esc(', '.join(never)) or ''} | "
                         f"{len(dbcl)} {esc(', '.join(dbcl)) or ''} | {len(low)} |")
        lines.append('')
        lines.append('Lost: ' + (', '.join(EXP['expected']['lost']) or '∅') + ' · unmeasured-now: ' +
                     (', '.join(EXP['expected']['unmeasuredNow']) or '∅') + ' · newly measured: ' +
                     (', '.join(EXP['expected']['newlyMeasured']) or '∅') + f" (`expectations.json` `expected`). Fixture net: {EXP['expected']['fixtureNet']}.")
        return '\n'.join(lines)

    def r_tally(self):
        pc = self.EXP['pictureCorrectTally']; po = pc.get('paintOrderOnly', [])
        out = [f"Rule (`expectations.json` `pictureCorrectTally.rule`): {pc['rule']}", '',
               f"**{len(pc['full'])} in full · {len(pc['part'])} in part · {len(po)} paint order only (never counted) · {len(pc['withdrawn'])} withdrawn by probe decisions.**", '',
               '| # | cell | its key(s) (every one must print OK on the closing run) |', '|---|---|---|']
        for i, e in enumerate(pc['full'], 1):
            out.append(f"| {i} | {code(e['cell'])} | {esc('; '.join(e['keys']))} |")
        for e in pc['part']:
            out.append(f"| part | {code(e['cell'])} | {esc('; '.join(e['keys']))} |")
        for e in po:
            out.append(f"| paint order only | {code(e['cell'])} | {esc('; '.join(e['keys']))} |")
        for e in pc['withdrawn']:
            out.append(f"| withdrawn | {code(e.get('cell', e))} | {esc(json.dumps(e, ensure_ascii=False))} |")
        if po:
            out += ['', f"`paintOrderOnlyRule`: {pc.get('paintOrderOnlyRule', '')}"]
        return '\n'.join(out)

    def lane_of_key(self, k):
        """The lane whose geometryProbes registers this '<script> <key>' tally key."""
        for lid, l in self.LANES.items():
            for pr in l['geometryProbes']:
                sc = next((os.path.basename(t) for t in pr['cmd'].split() if t.endswith('.py')), None)   # no .py token: no script, no key
                if sc is not None and k.startswith(sc + ' ') and k[len(sc) + 1:] in pr['expect']:
                    return lid
        return '?'

    def r_tally_by_lane(self):
        """§1 "By lane": the tally entries grouped by the lane of their FIRST key."""
        pc = self.EXP['pictureCorrectTally']
        out = ['| lane | in full | paint order only (never counted) | withdrawn by probe decisions | cells (in full) |', '|---|---|---|---|---|']
        for lid in self.LANES:
            f = [e for e in pc['full'] if self.lane_of_key(e['keys'][0]) == lid]
            po = [e for e in pc.get('paintOrderOnly', []) if self.lane_of_key(e['keys'][0]) == lid]
            wd = [e for e in pc['withdrawn'] if e.get('keys') and self.lane_of_key(e['keys'][0]) == lid]
            if f or po or wd:
                out.append(f"| {lid} | {len(f)} | {len(po)} | {len(wd)} | {esc(', '.join(code(e['cell']) for e in f)) or '—'} |")
        return '\n'.join(out)

    def r_stage1_required(self):
        """§7: per lane, the keys stage 1 reads (by class) and the keys first read at stage 2, and the stage1Decision verbatim."""
        s1 = set(self.EXP['stage1Probe']['sections'])
        out = ['| lane | stage-1 sections | gating keys read at stage 1 | report keys read at stage 1 | keys first read at stage 2 |', '|---|---|---|---|---|']
        dec = []
        for lid, l in self.LANES.items():
            g1, r1, s2 = [], [], []
            for pr in l['geometryProbes']:
                for k, c in pr['keyCells'].items():
                    sec = c.split('/')[0]
                    if sec not in s1:
                        s2.append(k)
                    elif k in pr.get('gating', {}):
                        g1.append(k)
                    elif k in pr.get('report', []):
                        r1.append(k)
            out.append(f"| {lid} | {', '.join(l.get('stage1Sections') or []) or '— (no device window)'} | {len(g1)}: {esc(', '.join(code(k) for k in g1)) or '—'} | "
                       f"{len(r1)}: {esc(', '.join(code(k) for k in r1)) or '—'} | {len(s2)}{(': ' + esc(', '.join(code(k) for k in s2[:8])) + (' …' if len(s2) > 8 else '')) if s2 else ''} |")
            dec.append(f"- **{lid}** `stage1Decision`: {l['stage1Decision']}")
        return '\n'.join(out + [''] + dec)

    def r_degenerate(self):
        EXP = self.EXP
        out = [f"**`stayDegenerateEvenIfPass` ({len(EXP['stayDegenerateEvenIfPass'])})** — a P on these cells is never written as a fix:"]
        out += [f"- {e}" for e in EXP['stayDegenerateEvenIfPass']]
        out += ['', f"**`degenerateByConstruction` ({len(EXP['degenerateByConstruction'])})**: " + ', '.join(code(c) for c in EXP['degenerateByConstruction']) + '.',
                f"- `degenerateRetirement`: {EXP['degenerateRetirement']}",
                f"- `degenerateRetirementCheck`: script {code(EXP['degenerateRetirementCheck']['script'])}, line ends with "
                f"{code(EXP['degenerateRetirementCheck']['lineEndsWith'])}, units " +
                '; '.join(f"{p} {', '.join(u) or '—'}" for p, u in EXP['degenerateRetirementCheck']['units'].items()) + ', keys ' +
                '; '.join(f"{code(c)} → {code(k)}" for c, k in EXP['degenerateRetirementCheck']['keys'].items()) + '.',
                '', f"**`ringFenced`**: {code(EXP['ringFenced']['test'])} — {EXP['ringFenced']['rule']}",
                '', '**`recordedWall`**: ' + ', '.join(code(c) for c in EXP['recordedWall']) + ' (watched, never a target).']
        return '\n'.join(out)

    def r_union(self):
        EXP = self.EXP
        out = ['| lane | captures web / ios / android | wire | may-move (android) | named must-not-move | predictions | gating rows | revert units |',
               '|---|---|---|---|---|---|---|---|']
        for lid, l in self.LANES.items():
            cc = l['captureCarriers']
            mm = len(l.get('mayMove', {}).get('android', [])) if isinstance(l.get('mayMove'), dict) else 0
            out.append(f"| {lid} | {len(cc['web'])} / {len(cc['ios'])} / {len(cc['android'])} | {len(l['wireCarriers'])} | {mm} | "
                       f"{len(l['mustNotMove'])} | {len(l['predictions'])} | {sum(1 for p in l['predictions'] if p['gating'])} | "
                       f"{len(l['revertUnits'])}{' (+ ' + str(len(l['contingencyUnits'])) + ' contingency)' if l.get('contingencyUnits') else ''} |")
        u = EXP['unionCaptureCarriers']; mm = EXP['unionMayMoveCaptures']
        out += ['', f"Union (`expectations.json`): capture carriers web {len(u['web'])} · iOS {len(u['ios'])} · Android {len(u['android'])}; "
                f"wire carriers {len(EXP['unionWireCarriers'])}; may-move captures web {len(mm['web'])} · iOS {len(mm['ios'])} · Android {len(mm['android'])}; "
                f"`mustNotMoveComplement` {EXP['mustNotMoveComplement']['count']} cells — {EXP['mustNotMoveComplement']['rule']}",
                f"- `wireRenumbering.rule`: {EXP['wireRenumbering']['rule']}",
                f"- `wireRenumbering.expectedShadow`: {json.dumps(EXP['wireRenumbering']['expectedShadow'])} — {EXP['wireRenumbering']['noShadowFrom']}"]
        return '\n'.join(out)

    # ── per-lane blocks ────────────────────────────────────────────────────────────────────────────────────────────────
    def r_facts(self, lid):
        l = self.LANES[lid]; o = l['ownership']; cc = l['captureCarriers']
        out = [f"- **Lane dir** {('`' + l['dir'] + '/`') if l['dir'] != NR else NR} (note `_note.md`); brief(s): " + ', '.join(code(b) for b in l['briefs']) + '.',
               '- **Owned:**'] + [f"  - {code(p)}" for p in o['owned']]
        out += ['- **Seams** (patches, never direct edits; §3):' + (' none.' if not o['seams'] else '')] + [f"  - {s}" for s in o['seams']]
        out += ['- **Read-only:** ' + '; '.join(code(p) for p in o['readOnly']) + '.']
        rule = l['carrierRule']
        if isinstance(rule, dict):
            out += ['- **Carrier rule** (`carrierRule`):'] + [f"  - {k}: {v}" for k, v in rule.items()]
        else:
            out += [f"- **Carrier rule** (`carrierRule`): {rule}"]
        out += [f"- **Capture carriers** web {len(cc['web'])} · iOS {len(cc['ios'])} · Android {len(cc['android'])}; wire {len(l['wireCarriers'])}; "
                f"named must-not-move {len(l['mustNotMove'])} (`watchlist.txt` block {lid.split('-', 1)[0]}).",
                '- **Revert units** (`revertUnits`; one commit each):']
        for u, v in l['revertUnits'].items():
            caps = ' / '.join(str(len(v['captures'][p])) for p in PLATS)
            extra = ''.join(f" {k}: {v[k]}" for k in v if k not in ('commit', 'captures', 'wire', 'revertOrder'))
            out.append(f"  - **{u}** — revertOrder {code(' → '.join(v['revertOrder']))}; captures web / ios / android {caps}; "
                       f"commit: {v['commit']}.{extra}")
        for u, v in l.get('contingencyUnits', {}).items():
            out.append(f"  - **{u}** (CONTINGENCY, not a unit until it lands) — trigger: {v['trigger']}; commit: {v['commit']}; on land: {v['onLand']}")
        for k in ('pair', 'neverShip', 'dryRuns', 'mayMoveRule', 'landingOrder'):
            if k in l:
                out.append(f"- **`{k}`**: " + (code(' → '.join(l[k])) if isinstance(l[k], list) else l[k]))
        if 'sharedStems' in l:
            out.append(f"- **`sharedStems`** ({len(l['sharedStems'])}, C2): " + '; '.join(f"{code(k)} ({v})" for k, v in l['sharedStems'].items()))
        if 'degenerateRetirement' in l:
            out.append('- **`degenerateRetirement`**: ' + '; '.join(f"{code(k)} ← {', '.join(code(x) for x in v)}" if isinstance(v, list) else f"{k}: {v}"
                                                             for k, v in l['degenerateRetirement'].items()))
        out += [f"- **Stage 1** (`stage1Sections` {', '.join(l['stage1Sections']) or 'none'}; stage 2 adds `probeSections` "
                f"{', '.join(s for s in l['probeSections'] if s not in l['stage1Sections']) or 'nothing'}). `stage1Decision`: {l['stage1Decision']}"]
        return '\n'.join(out)

    def r_predictions(self, lid):
        out = ['| cell | from → to | tier | floor · gating | direction | units | geometry |', '|---|---|---|---|---|---|---|']
        for p in self.LANES[lid]['predictions']:
            if p.get('floor') is not None:
                fl = f"**{p['floor']}**"
            elif p.get('floorNA'):
                fl = 'floorNA'
            else:
                fl = '—'
            fl += ' · gating' if p['gating'] else ' · not gating'
            extra = ''
            if p.get('fallbackIfReverted'):
                extra = ' — fallbackIfReverted: ' + '; '.join(f"{k}: {v}" for k, v in p['fallbackIfReverted'].items())
            if p.get('predictedDelta') is not None:
                extra += f" — predictedDelta {p['predictedDelta']}"
            if p['kind'] == 'non-corpus':      # an instrument / unscored-capture row: its "cell" is the sentence that says what is read
                out.append(f"| {esc(p['cell'])} | — (not a scored cell) | — | {fl} | — | {esc(', '.join(p.get('units') or []))} | — |")
                continue
            frm = f"{p['from']} → {p['to']}"
            out.append(f"| {code(p['cell'])} | {esc(frm + extra)} | {esc(p['confidence'])} | {fl} | {esc(p.get('direction') or '—')} | "
                       f"{esc(', '.join(p.get('units') or []))} | {esc(p.get('geometry') or '—')} |")
        return '\n'.join(out)

    def r_geometry(self, lid):
        out = []
        for g in self.LANES[lid]['geometryProbes']:
            exp = g.get('expect') or {}; gat = g.get('gating') or {}; rep = g.get('report') or []
            ctl = [k for k in exp if k not in gat and k not in rep]
            out.append(f"- {code(g['cmd'])} — {len(exp)} keys: gating {len(gat)} · report {len(rep)} · control {len(ctl)}"
                       + (f" · dropped {len(g['dropped'])}" if g.get('dropped') else ''))
            for k, u in gat.items():
                out.append(f"  - GATING {code(k)} → {code(exp[k])} reverts **{u}**" + (f" (contains {code(g['contains'][k])})" if g.get('contains', {}).get(k) else ''))
            if rep:
                out.append('  - report: ' + ', '.join(code(k) for k in rep))
            if ctl:
                out.append('  - control: ' + ', '.join(code(k) for k in ctl))
            for k, why in (g.get('dropped') or {}).items():
                out.append(f"  - DROPPED {code(k)}: {why}")
            for k in ('reasonToUnit',):
                if k in g:
                    out.append('  - `reasonToUnit`: ' + '; '.join(f"{code(a)} → {b}" for a, b in g[k].items()))
            for k in self.D['probeNoteKeys']:      # wave 55: onWave54Final, teeth (free-text keys a probe may carry)
                if k in g:
                    out.append(f"  - `{k}`: {g[k]}")
        return '\n'.join(out)

    # ── §6 / §7 / §8 / §9 blocks ───────────────────────────────────────────────────────────────────────────────────────
    def r_record(self):
        EXP = self.EXP
        gg = EXP['geometryGate']
        # A plan with no geometry key (plan-build writes geometryGate.notApplicable and no closingCmd): one neutral line.
        # conform() let closingCmd be absent only when notApplicable is a non-empty sentence, so the else branch has one.
        closing = ([f"- `geometryGate.closingCmd`: {code(gg['closingCmd'])}"] if gg.get('closingCmd') is not None else
                   [f"- `geometryGate.closingCmd`: none — the geometry gate does not apply to this wave ({gg['notApplicable']}; "
                    'the read-outs record R6 as not applicable)'])
        out = [f"- `scoreOfRecord`: {code(EXP['scoreOfRecord'])}"] + closing + [
               f"- `adjudicate`: {code(EXP['adjudicate'])}",
               f"- `scoreReadout`: {code(EXP['scoreReadout'])}",
               f"- `corpusSnapshotSource`: {EXP['corpusSnapshotSource']}",
               f"- `geometryGate.what`: {EXP['geometryGate']['what']}", '',
               '| file (`closingGateFiles`) | written by · read by · never read by |', '|---|---|']
        out += [f"| {code(k)} | {esc(v)} |" for k, v in EXP['closingGateFiles'].items()]
        out += ['', f"**`readerChanges`** ({self.D['readerChangesLabel']}):"] + [f"- `{k}`: {v}" for k, v in EXP['readerChanges'].items()]
        out += ['', '**`controlCalibrations`**:'] + [f"- {c['pair']} → **{c['expect']}** ({c['record']})" for c in EXP['controlCalibrations']]
        out += ['', '**`adjudicateCalibrations`**:'] + [f"- {c['input']} → **{c['expect']}** ({c['record']})" for c in EXP['adjudicateCalibrations']]
        return '\n'.join(out)

    def r_probes(self):
        EXP = self.EXP
        s1, s2 = EXP['stage1Probe'], EXP['probeRun']
        out = [f"**Stage 1 `{s1['runId']}`** ({len(s1['sections'])} sections): {code(s1['cmd'])}",
               f"- `hashRead` (while the devices are up): {code(s1['hashRead'])}" if s1.get('hashRead') else '- `hashRead`: —',
               f"- `readWith`: {s1['readWith']}",
               f"- `decides` ({len(s1['decides'])} units): " + ', '.join(s1['decides']) + '.',
               '- `unitCoverage` (stage-1 carrier captures / carriers first measured at stage 2): ' +
               '; '.join(f"{u} {v['stage1']}" + (f" (stage 2 only: {', '.join(x.replace('wpt__', '') for x in v['stage2Only'])})" if v['stage2Only'] else '')
                         for u, v in s1['unitCoverage'].items()) + '.',
               '- `readOut` (base first everywhere):'] + [f"  - `{k}`: {code(v) if k not in ('order', 'records') else v}" for k, v in s1['readOut'].items()]
        for rid, rp in (s1.get('reprobes') or {}).items():
            out += [f"- **re-probe `{rid}`** (D13): {code(rp['cmd'])} — sections: {rp['sections']}", f"  - `hashRead`: {code(rp['hashRead'])}"] + \
                   [f"  - `{k}`: {code(v) if k not in ('order', 'records') else v}" for k, v in rp['readOut'].items() if k != 'order']
        out += ['', f"**Stage 2 `{s2['runId']}`** ({len(s2['sections'])} sections): {code(s2['cmd'])}",
                f"- `hashRead` (while the devices are up): {code(s2['hashRead'])}" if s2.get('hashRead') else '- `hashRead`: —',
                '- `readOut`:'] + [f"  - `{k}`: {code(v) if k not in ('order', 'records') else v}" for k, v in s2['readOut'].items()]
        np_ = s2['notProbed']                     # plan-build writes a list of sections, wave 55 an object section → why
        out += ['- `notProbed`:'] + ([f"  - {k}: {v}" for k, v in np_.items()] if isinstance(np_, dict) else [f"  - {x}" for x in np_])
        out += ['- `keysFirstReadAtTheGate`: ' + ', '.join(code(k) for k in s2['keysFirstReadAtTheGate']) + '.']
        out += ['', f"**`beforeEveryDeviceRun`**: {code(EXP['beforeEveryDeviceRun'])}"]
        if EXP.get('beforeEveryDeviceRunNote'):      # the prose is its own field, so the string stays executable
            out += ['', f"- `beforeEveryDeviceRunNote`: {EXP['beforeEveryDeviceRunNote']}"]
        return '\n'.join(out)

    def r_revert(self):
        return '\n'.join(f"- **{r.split(' ', 1)[0]}** {r.split(' ', 1)[1]}" if ' ' in str(r) else f"- **{r}**" for r in self.EXP['revertRule'])

    def r_arms(self):
        EXP = self.EXP
        out = ['| arm | lane | units | against | when | sections | platforms | drops (child first) | expect |', '|---|---|---|---|---|---|---|---|---|']
        for a in EXP['abArms']:
            # An arm without `against` shows the prose data's armAgainst (wave 55: its final run), else an em dash — never a
            # baked-in run id.
            against = code(a['against']) if 'against' in a else (code(self.D['armAgainst']) if self.D.get('armAgainst') else '—')
            out.append(f"| {code(a['arm'])} | {a['lane']} | {esc(', '.join(a.get('units', [])))} | {against} | {esc(a['when'])} | "
                       f"{esc(', '.join(a.get('sections', [])))} | {', '.join(a['platforms'])} | {esc(' → '.join(a.get('drops', [])) or '—')} | "
                       f"{esc(a['expect'])}{esc(' — narrowed: ' + a['narrowedBy']) if a.get('narrowedBy') else ''} |")
        for a in EXP.get('abArmsWithdrawn', []):
            out.append(f"| ~~{code(a['arm'])}~~ | {a['lane']} | {esc(', '.join(a.get('units', [])))} | — | WITHDRAWN: {esc(a['withdrawnBy'])} | | | | |")
        r = EXP['abRead']
        out += ['', f"`abRead`: runId {code(r['runId'])}; runner {r['runner']}; cmd {code(r['cmd'])}; order: {r['order']}"]
        if r.get('armsFile'):
            out += ['', f"`abRead.armsFile`: {r['armsFile']}"]
        return '\n'.join(out)

    def r_opening(self):
        o = self.EXP['openingGate']
        return '\n'.join([f"- `openingGate.cmd`: {code(o['cmd'])}", f"- `expect`: {o['expect']}"] +
                         [f"- also: {code(a)}" for a in o['alsoRun']] + [f"- `onDivergence`: {o['onDivergence']}"])

    def r_landing(self):
        """§4's unit commit list, rendered from landing-manifest.json (land-units.sh's own ORDER table, generated). A
        contingency unit is a `--` line until expectations.json makes it a revert unit, then a numbered one."""
        LANDING = self.LANDING
        units = sorted(LANDING['units'], key=lambda u: u['seq'])
        short = {'kt': '.kt', 'swift': '.swift', 'tsx': '.tsx', 'xf': 'extract-fixture'}
        rev = {(lid.split('-', 1)[0], u) for lid, l in self.LANES.items() for u in l['revertUnits']}
        out = [f"`landing-manifest.json` sha256 `{self.LANDING_SHA}` ({LANDING['about'].split(';')[0]}); "
               f"{LANDING['counts']['revertUnits']} revert units, optional {', '.join(LANDING['counts']['optional']) or '—'}, "
               f"contingency {', '.join(LANDING['counts']['contingency']) or '—'}.", '', '```landing-order']
        for u in units:
            seams = ' '.join(f"+ {os.path.basename(s['patch'])} ({next((v for k, v in short.items() if LANDING['seamFiles'].get(k) == s['seamFile']), s['seamFile'])})"
                             for s in u['seams'])
            tag = f"[{u['kind']}]" if u['kind'] != 'unit' else ''
            lead = f"{u['seq']:2d}" if (u['lane'], u['unit']) in rev else '--'
            out.append(f"{lead}  {u['lane']} {u['unit']:<13} {tag:<11} {seams}".rstrip())
        out += ['```', '', f"**`orderConstraints`** ({len(LANDING['orderConstraints'])}, asserted by `land-units.sh` in every mode):"]
        out += [f"- {c['before']} < {c['after']} — {c['why']}" for c in LANDING['orderConstraints']]
        out += ['', '**`deliveryContract`** (what each lane delivers in its lane dir; `land-units.sh --check` refuses the rest):']
        out += [f"- `{k}`: {v if isinstance(v, str) else '; '.join(v)}" for k, v in LANDING['deliveryContract'].items()]
        out += ['', '**`sharedPaths`** (the only paths two lanes may both touch): ' + ', '.join(code(p) for p in LANDING['sharedPaths']) + '.']
        return '\n'.join(out)

    def r_decisions(self):
        out = ['| id | conflict (briefs-audit / generator) | resolution (`expectations.json` `planDecisions`) |', '|---|---|---|']
        out += [f"| {d['id']} | {esc(d['conflict'])} | {esc(d['resolution'])} |" for d in self.EXP['planDecisions']]
        return '\n'.join(out)


BLOCK = re.compile(r'<!-- gen:([\w-]+) \(plan-prose\.py; do not edit by hand\) -->\n(.*?)\n<!-- /gen:\1 -->', re.S)


def start(name):
    return f'<!-- gen:{name} (plan-prose.py; do not edit by hand) -->'


def fill(pr, text, plan_shown):
    """--fill: every gen block re-rendered. Returns (new text, block names seen); a missing, duplicated or unknown block is
    a refusal, exit 2 with wave 55's message (wave 55 exited 1 there, the code of a RED, though nothing was judged or
    written — round 3, M8)."""
    seen = []

    def sub(m):
        name = m.group(1)
        if name not in pr.RENDERERS:
            raise gate_common.UsageError(f'plan-prose: unknown block gen:{name} in {plan_shown}')
        seen.append(name)
        return f"{start(name)}\n{pr.RENDERERS[name]()}\n<!-- /gen:{name} -->"
    new = BLOCK.sub(sub, text)
    missing = [n for n in pr.RENDERERS if n not in seen]
    dup = sorted({n for n in seen if seen.count(n) > 1})
    if missing or dup:
        raise gate_common.UsageError(f'plan-prose: blocks missing {missing}, duplicated {dup}')
    return new, seen


def check_landing_rules(pr):
    """Every landingRules side names a lane of the plan and, unless "*", one of that lane's revert or contingency units
    (a contingency is ordered once it becomes a unit). Run in every mode, so a rule that could never fire is exit 2 before
    anything is rendered or checked — never a silent HOLDS."""
    for rule in pr.D['landingRules']:
        for k in ('before', 'after'):
            lane, unit = RULE_SIDE.fullmatch(rule[k]).groups()          # the grammar was checked by prose_data
            if lane not in pr.SHORT:
                raise gate_common.UsageError(f'landingRules names lane {lane}, which the plan does not have ({rule[k]})')
            l = pr.LANES[pr.SHORT[lane]]
            if unit != '*' and unit not in l['revertUnits'] and unit not in (l.get('contingencyUnits') or {}):
                raise gate_common.UsageError(f'landingRules names unit {unit} of {lane}, which is neither a revert nor a '
                                             f'contingency unit of {pr.SHORT[lane]} ({rule[k]})')


def landing_rule_pairs(pr, rule, order):
    """One landingRules entry {before, after, why} → the (a, b) unit pairs it orders. A side is "L<n>:<unit>" or "L<n>:*"
    (every unit of that lane in the landing order, in that order — wave 55's C10 loops). Sides were validated by
    check_landing_rules."""
    def side(spec):
        lane, unit = RULE_SIDE.fullmatch(spec).groups()
        lid = pr.SHORT[lane]
        return [x for x in order if x[0] == lid] if unit == '*' else [(lid, unit)]
    return [(a, b) for a in side(rule['before']) for b in side(rule['after'])]


def check(pr, text, plan_shown):
    """--check: returns (summary line, list of violations). Checks 1-7 as listed in the header, in wave 55's order."""
    EXP, LANES, SHORT, CELLS, LANDING = pr.EXP, pr.LANES, pr.SHORT, pr.CELLS, pr.LANDING
    bad = []
    found = [(m.group(1), m.group(2)) for m in BLOCK.finditer(text)]
    names = [n for n, _ in found]
    for n in pr.RENDERERS:
        if names.count(n) != 1:
            bad.append(f'1. block gen:{n} present {names.count(n)} times (want exactly 1)')
    for n, body in found:
        if n not in pr.RENDERERS:
            bad.append(f'1. unknown block gen:{n}')
        elif body != pr.RENDERERS[n]():
            fresh = pr.RENDERERS[n]().split('\n'); old = body.split('\n')
            first = next((i for i in range(max(len(fresh), len(old))) if (fresh[i:i + 1] or [None]) != (old[i:i + 1] or [None])), None)
            bad.append(f'1. block gen:{n} differs from its rendering (first differing line {first}: '
                       f'PLAN {(old[first] if first is not None and first < len(old) else "<none>")[:120]!r} vs fresh '
                       f'{(fresh[first] if first is not None and first < len(fresh) else "<none>")[:120]!r}) — re-run --fill')

    hand = BLOCK.sub('', text)                          # the hand-written prose: everything outside the gen blocks
    sec9 = hand.split('\n## 9.', 1)[1].split('\n## 10.', 1)[0] if '\n## 9.' in hand else ''
    for d in EXP['planDecisions']:
        if not re.search(r'^\| ' + re.escape(d['id']) + r' \|', sec9, re.M):
            bad.append(f"2. §9 has no hand-written row for planDecisions {d['id']}")

    # 3. citations of the run of record; the run name is data, escaped (never a pattern from input).
    cite = re.compile(re.escape(pr.RUN) + r' ((?:[\w.()-]+/)+[\w.()-]+?) (web|ios|android) ([Pf]) ([0-9]+(?:\.[0-9]+)?)')
    n_cite = 0
    for m in cite.finditer(hand):
        test, plat, verdict, ssim = m.groups()
        key = f'{test}.html {plat}'
        n_cite += 1
        if key not in CELLS['cells']:
            bad.append(f'3. cited cell not scored at {pr.RUN}: {m.group(0)!r}')
        elif CELLS['cells'][key] != f'{verdict} {ssim}':
            bad.append(f"3. cited cell disagrees with {pr.D['cellsFile']}: {m.group(0)!r} vs {CELLS['cells'][key]!r}")

    lo = re.search(r'```landing-order\n(.*?)```', text, re.S)      # rendered from landing-manifest.json (gen:landing-order)
    order = []
    if not lo:
        bad.append('4. no ```landing-order``` block in §4')
    else:
        for line in lo.group(1).splitlines():
            # L[0-9]+, not wave 55's one-digit L\d: a lane L10 must read back what --fill wrote. A short id the plan lacks
            # stays as typed, and the "not a revert unit" line below names it (wave 55 raised a KeyError there).
            m = re.match(r'\s*(\d+)\s+(L[0-9]+) (\S+)', line)
            if m:
                order.append((SHORT.get(m.group(2), m.group(2)), m.group(3)))
    want = [(lid, u) for lid, l in LANES.items() for u in l['revertUnits']]
    for x in want:
        if order.count(x) != 1:
            bad.append(f'4. landing-order lists {x[0]} {x[1]} {order.count(x)} times (want exactly 1)')
    for x in order:
        if x not in want:
            bad.append(f'4. landing-order lists {x[0]} {x[1]}, which is not a revert unit of expectations.json')
    pos = {x: i for i, x in enumerate(order)}

    def before(a, b, why):
        if a in pos and b in pos and not pos[a] < pos[b]:
            bad.append(f'4. {a[0].split("-")[0]} {a[1]} must land before {b[0].split("-")[0]} {b[1]} ({why})')
    for lid, l in LANES.items():
        for u, v in l['revertUnits'].items():
            ro = v['revertOrder']
            for dep in ro[:ro.index(u)] if u in ro else []:
                before((lid, u), (lid, dep), f'revertOrder of {u} is {ro}: {dep} is reverted first, so it lands after')
        lo_ = l.get('landingOrder') or []
        for a, b in zip(lo_, lo_[1:]):
            before((lid, a), (lid, b), f'{lid} landingOrder')
    for rule in pr.D['landingRules']:                # wave 55: C10 (L4 → L3 → L5), NB-ios < U3-ios, C7 (U2o-* < D)
        for a, b in landing_rule_pairs(pr, rule, order):
            before(a, b, rule['why'])

    for lid in LANES:
        s, name = lid.split('-', 1)
        if not re.search(rf'^### {re.escape(s)} · {re.escape(name)}\b', hand, re.M):
            bad.append(f'5. no "### {s} · {name}" heading')

    for pat in STRAY:
        for m in re.finditer(pat, hand, re.M):
            line = hand[hand.rfind('\n', 0, m.start()) + 1:hand.find('\n', m.end())]
            bad.append(f'7. a regenerable count typed by hand outside the gen blocks: {m.group(0)!r} in {line.strip()[:110]!r} — render it, or cite the generated file')

    # 6. land-units.sh's manifest and plan-build's JSON describe the same units with the same revert orders.
    for u in LANDING['units']:
        lid = SHORT.get(u['lane'])
        ru = LANES.get(lid, {}).get('revertUnits', {}).get(u['unit']) if lid else None
        cu = LANES.get(lid, {}).get('contingencyUnits', {}).get(u['unit']) if lid else None
        if ru is None and cu is None:
            bad.append(f"6. landing-manifest unit {u['lane']} {u['unit']} is neither a revert unit nor a contingency unit of expectations.json")
        elif ru is not None and ru['revertOrder'] != u['revertOrder']:
            bad.append(f"6. {u['lane']} {u['unit']}: revertOrder {u['revertOrder']} in landing-manifest.json vs {ru['revertOrder']} in expectations.json")
        elif ru is None and u['kind'] != 'contingency':
            bad.append(f"6. {u['lane']} {u['unit']} is a contingency in expectations.json but kind {u['kind']!r} in landing-manifest.json")

    summary = (f'plan-prose --check {plan_shown} against expectations.json sha256 {pr.EXP_SHA[:16]}…: '
               f'{len(found)} gen blocks · {len(EXP["planDecisions"])} decision ids · {n_cite} {pr.RUN} cell citations · '
               f'{len(order)} landing-order units (want {len(want)})')
    return summary, bad


def prose_data(exp, prose_file):
    """The per-wave values, from the plan's optional `planProse` key OR --prose (not both: two sources could disagree
    unseen). Every key has a default derived from the plan itself, never a wave literal; runOfRecord falls back to the
    plan's readAgainst and is refused when neither exists."""
    if 'planProse' in exp and prose_file:
        raise gate_common.UsageError('the plan carries planProse and --prose was given: use one source')
    if 'planProse' in exp and not isinstance(exp['planProse'], dict):
        raise gate_common.UsageError('the plan key planProse must be a JSON object')
    d = dict(exp['planProse']) if 'planProse' in exp else (load_json(prose_file, 'prose data file')[0] if prose_file else {})
    unknown = sorted(k for k in d if k not in PROSE_TYPES)
    if unknown:
        raise gate_common.UsageError(f"unknown prose data key(s) {', '.join(unknown)} (known: {', '.join(PROSE_TYPES)})")
    # runOfRecord falls back to readAgainst only when ABSENT: a given [] / 0 / null is typed (and refused) below, never
    # silently replaced (round 3, M4).
    if 'runOfRecord' not in d and 'readAgainst' in exp:
        d['runOfRecord'] = exp['readAgainst']
    # Types of every given value, and of runOfRecord (it may come from readAgainst); the defaults below are typed by
    # construction.
    for k, (ok, want) in PROSE_TYPES.items():
        if k in d and not ok(d[k]):
            raise gate_common.UsageError(f'prose data {k} must be {want}: {json.dumps(d[k])}')
    run = d.get('runOfRecord')
    if not run:
        raise gate_common.UsageError('no run of record: the plan has no readAgainst and the prose data no runOfRecord')
    d.setdefault('cellsFile', f'cells-{run}.json')
    d.setdefault('openRunLabel', f"{exp.get('base', '—')} (= {run})")
    d.setdefault('readerChangesLabel', 'the gate readers this wave changed')
    d.setdefault('probeNoteKeys', ['on' + ''.join(w[:1].upper() + w[1:] for w in run.split('-')), 'teeth'])
    d.setdefault('landingRules', [])
    for r in d['landingRules']:
        if not isinstance(r, dict) or sorted(r) != sorted(RULE_KEYS) or not all(isinstance(r[k], str) for k in RULE_KEYS):
            raise gate_common.UsageError(f'a landingRules entry needs exactly string before / after / why: {json.dumps(r)}')
        for k in ('before', 'after'):
            if not RULE_SIDE.fullmatch(r[k]):
                raise gate_common.UsageError(f'landingRules {k} {r[k]!r} is not L<n>:<unit> or L<n>:*')
    return d


def check_lanes(exp):
    """Every lane id is "L<n>-<name>" with a distinct short id: SHORT, the per-lane block names, the landing-order lines and
    the "### L<n> · <name>" heading all key on it, and a malformed id would otherwise be a traceback or a silent miss."""
    if not isinstance(exp.get('lanes'), dict):
        raise gate_common.UsageError('the plan has no lanes object')
    seen = {}
    for lid in exp['lanes']:
        m = LANE_ID.fullmatch(lid)
        if not m:
            raise gate_common.UsageError(f'lane id {lid!r} is not L<n>-<name>')
        if m.group(1) in seen:
            raise gate_common.UsageError(f'lanes {seen[m.group(1)]} and {lid} share the short id {m.group(1)}')
        seen[m.group(1)] = lid


def main(argv):
    opts, pos = parse_args(argv)
    modes = [m for m in ('--fill', '--check', '--render') if m in opts]
    if len(modes) != 1:
        raise gate_common.UsageError('give exactly one of --fill, --check, --render NAME')
    if '--out' in opts and '--fill' not in opts:
        raise gate_common.UsageError('--out is a --fill option')
    if len(pos) > 1:
        raise gate_common.UsageError(f'one PLAN.md at most, got {pos}')
    exp_path = gate_common.plan_path(exp=opts.get('--exp'), wave=opts.get('--wave'))
    # Paths are printed as the caller typed them (CONTRACT §2): --wave prints the tree-relative plan dir.
    exp_shown = opts.get('--exp') or os.path.join('tools', 'titan', 'results', f"wave{opts.get('--wave')}-plan", 'expectations.json')
    plan_dir, shown_dir = os.path.dirname(exp_path), os.path.dirname(exp_shown)
    exp, exp_sha = load_json(exp_path, 'plan')
    check_lanes(exp)
    data = prose_data(exp, opts.get('--prose'))
    conform(exp, PLAN_KEYS, 'the plan')            # after prose_data: its own refusals (run of record, types) come first
    beside = lambda flag, name: opts.get(flag) or os.path.join(plan_dir, name)     # inputs default to the plan's own dir
    cells, _ = load_json(beside('--cells', data['cellsFile']), 'cells snapshot')
    # The citations are read against the run of record; a snapshot of another run would judge them against the wrong cells
    # while the header names the run of record (round 3, M5). cells.mjs writes "run" into every snapshot.
    if cells.get('run') != data['runOfRecord']:
        raise gate_common.UsageError(f"the cells snapshot {opts.get('--cells') or os.path.join(shown_dir, data['cellsFile'])} is "
                                     f"of run {json.dumps(cells.get('run'))}, not the run of record {data['runOfRecord']}")
    conform(cells, CELLS_KEYS, 'the cells snapshot')
    landing, landing_sha = load_json(beside('--landing', 'landing-manifest.json'), 'landing manifest')
    conform(landing, LANDING_KEYS, 'the landing manifest')     # land-units.sh writes "deliveryContract": null by default (F2)
    report_path = beside('--report', 'plan-build.out.txt')
    report = read_text(report_path, 'plan-build report')
    pr = Prose(exp, exp_sha, cells, report, landing, landing_sha, data)
    check_landing_rules(pr)

    if '--render' in opts:
        if opts['--render'] not in pr.RENDERERS:
            raise gate_common.UsageError(f"no block named {opts['--render']} (have: {', '.join(pr.RENDERERS)})")
        print(pr.RENDERERS[opts['--render']]())
        return 0
    plan_file = os.path.abspath(pos[0]) if pos else os.path.join(plan_dir, 'PLAN.md')
    plan_shown = pos[0] if pos else os.path.join(shown_dir, 'PLAN.md')
    text = read_text(plan_file, 'PLAN.md')
    if '--fill' in opts:
        target, target_shown = (os.path.abspath(opts['--out']), opts['--out']) if '--out' in opts else (plan_file, plan_shown)
        # --out may name PLAN.md itself (an in-place fill) but never another input: that would overwrite the plan, the
        # cells, the manifest, the report or the prose data with markdown.
        # samefile, not a path-string compare: a hard link, a symlink or another spelling on a case-insensitive volume is
        # the same file (verify round, N1). Every input was read above, so each exists; the target is compared only when
        # it exists (a new file cannot be an input). The message names the target as typed, --out or the positional
        # PLAN.md (N2).
        inputs = [exp_path, beside('--cells', data['cellsFile']), beside('--landing', 'landing-manifest.json'), report_path]
        if opts.get('--prose'):
            inputs.append(opts['--prose'])
        if os.path.exists(target) and any(os.path.samefile(target, f) for f in inputs):
            raise gate_common.UsageError(f"the fill target {target_shown} is one of this run's inputs")
        new, seen = fill(pr, text, plan_shown)
        raw = new.encode('utf-8')       # before open(): a string that cannot be encoded must not leave PLAN.md empty (M7)
        try:
            with open(target, 'wb') as fh:
                fh.write(raw)
        except OSError as e:
            raise gate_common.UsageError(f'cannot write {target_shown} ({e.strerror})')
        print(f'plan-prose --fill: {len(seen)} blocks rendered from expectations.json sha256 {exp_sha[:16]}… into {target_shown}')
        return 0
    summary, bad = check(pr, text, plan_shown)
    print(summary)
    for b in bad:
        print('  RED  ' + b)
    print('plan-prose --check: ' + ('HOLDS' if not bad else f'FAILS — {len(bad)} violation(s)'))
    return 1 if bad else 0


if __name__ == '__main__':
    # UTF-8 out whatever the locale (CI's runner may start under C): the blocks are full of '·', '→' and '—'.
    # stderr too: the refusal line carries '—'.
    try:
        for stream in (sys.stdout, sys.stderr):
            if stream is not None:      # a stream closed by the caller (>&-) is None: the verdict's exit code still stands (M6)
                stream.reconfigure(encoding='utf-8')
        sys.exit(main(sys.argv[1:]))
    except gate_common.UsageError as e:
        print(f'{USAGE}\n  REFUSED — {e}', file=sys.stderr)
        sys.exit(2)
    except Exception as e:      # noqa: BLE001 — ONE catch-all, by design (the toolkit's exit-code rule)
        # Anything else that stops the tool from judging — a plan shaped unlike the renderers expect (a missing key, a
        # list where an object belongs), a JSON nested past the recursion limit, a probe cmd without a .py — is exit 2
        # with what broke, never a traceback with exit 1: 1 means "violations", and a crash must not read as a RED.
        # One line, in gate-common.mjs runMain()'s wording (round 3, M10); TITAN_DEBUG=1 adds the stack.
        print(f"REFUSED — could not finish: {type(e).__name__}: {str(e).splitlines()[0] if str(e) else ''} "
              f"(exit 2; TITAN_DEBUG=1 prints the stack)", file=sys.stderr)
        if os.environ.get('TITAN_DEBUG'):
            import traceback
            traceback.print_exc()
        sys.exit(2)
