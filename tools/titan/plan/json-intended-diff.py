#!/usr/bin/env python3
# tools/titan/plan/json-intended-diff.py — the STRUCTURAL diff of two expectations.json files: every JSON path whose value
# differs, was added or removed, so a regeneration can be shown to have changed only what it meant to.
#
# Why it exists: wave 55 wrote this walk three times (regen.expectations-diff.py with an INTENDED allowlist typed into the
# script, fix-r4.expectations-diff.py plain, fix-r6.expectations-diff.py with an appends-only verdict), each a copy with a
# new header line and a new allowlist. Here the walk is one, and what varied is a flag:
#   (no mode)              plain listing (fix-r4's format)                                  exit 0
#   --appends-only         plain listing + "appends only: YES|NO — …" (fix-r6's format)     exit 1 when a change is not an append
#   --intended FILE.json   tagged listing + the intended-set verdict (regen's format)       exit 1 on a stray or a missing path
# The intended file is {"paths": {"<json path>": "<why>", …}} — wave 55's allowlist is fixtures/plan-prose/wave55.regen.intended.json.
# --record names the record in the first line (wave 55 printed its own file name there) and --to the regeneration's label.
#
# Provenance: tools/titan/results/wave55-plan/regen.expectations-diff.py (git blob 03137f7fe663c3c7263cc75a800cc9d3f5868171),
# fix-r4.expectations-diff.py (2c7efb0ea1b5ae35067eaa54139471389ff371ef), fix-r6.expectations-diff.py
# (23703dacdc69128ab70b55cfeab5b12c4b46545e). The walk and every printed line are theirs, byte for byte. (fix-r4/r6 dropped
# regen's `x + y and` guard on the id-keyed branch; with both lists empty either branch prints nothing, so one walk serves.)
# Reads the four files given; writes stdout only. Exit 2 on usage, an unreadable input or input that is not a JSON object.
import hashlib, json, os, sys

USAGE = ('usage: json-intended-diff.py <before.json> <after.json> <before label> <generator file> '
         '[--record NAME] [--to TEXT] [--intended FILE.json | --appends-only]')
VALUE_FLAGS = ('--record', '--to', '--intended')


class UsageError(Exception):
    """Exit 2: a usage error or a missing input (CONTRACT §2 exit codes). Stdlib only, so no gate_common import is needed."""


def parse_args(argv):
    """argv → (opts, positionals); a value flag without its value or an unknown flag is a usage error."""
    opts, pos, i = {}, [], 0
    while i < len(argv):
        a = argv[i]
        if a in VALUE_FLAGS:
            if i + 1 >= len(argv) or argv[i + 1].startswith('--'):
                raise UsageError(f'{a} given without a value')
            opts[a] = argv[i + 1]; i += 2; continue
        if a == '--appends-only':
            opts[a] = True
        elif a.startswith('--'):
            raise UsageError(f'unknown flag {a}')
        else:
            pos.append(a)
        i += 1
    if len(pos) != 4:
        raise UsageError(f'want 4 positionals (before, after, label, generator), got {len(pos)}')
    if '--intended' in opts and '--appends-only' in opts:
        raise UsageError('--intended and --appends-only are two verdicts: give one')
    return opts, pos


def walk(x, y, path, out):
    """Append (op, path, before, after) for every difference: dicts by sorted key, lists of {id} dicts by id (planDecisions),
    same-length lists element by element, anything else compared whole."""
    if isinstance(x, dict) and isinstance(y, dict):
        for k in sorted(set(x) | set(y), key=str):
            p = f'{path}/{k}'
            if k not in y:
                out.append(('-', p, x[k], None))
            elif k not in x:
                out.append(('+', p, None, y[k]))
            else:
                walk(x[k], y[k], p, out)
    elif isinstance(x, list) and isinstance(y, list) and x + y and all(isinstance(e, dict) and 'id' in e for e in x + y):
        xi, yi = {e['id']: e for e in x}, {e['id']: e for e in y}
        # Read through a dict, a repeated id would hide a change to all but its last entry: refuse it (round 3, M9).
        if len(xi) != len(x) or len(yi) != len(y):
            raise UsageError(f'{path or "/"}: a list keyed by id repeats an id, so a change could be hidden')
        for k in [e['id'] for e in x] + [e['id'] for e in y if e['id'] not in xi]:
            p = f'{path}[id={k}]'
            if k not in yi:
                out.append(('-', p, xi[k], None))
            elif k not in xi:
                out.append(('+', p, None, yi[k]))
            else:
                walk(xi[k], yi[k], p, out)
    elif isinstance(x, list) and isinstance(y, list) and len(x) == len(y):
        for i, (u, v) in enumerate(zip(x, y)):
            walk(u, v, f'{path}[{i}]', out)
    elif x != y:
        out.append(('~', path, x, y))


def cut(v):
    """A value as one line: strings verbatim, everything else as JSON (non-ASCII kept)."""
    return json.dumps(v, ensure_ascii=False) if not isinstance(v, str) else v


def entry_tagged(op, p, x, y, intended):
    """regen's per-path lines: the INTENDED tag, a string list's set difference, a string's changed span."""
    lines = [f'{op} {p}    [{"INTENDED: " + intended[p] if p in intended else "NOT INTENDED"}]']
    if op == '~' and isinstance(x, list) and isinstance(y, list) and all(isinstance(e, str) for e in x + y):
        lines.append(f'  list of {len(x)} → {len(y)}: added {sorted(set(y) - set(x))} · removed {sorted(set(x) - set(y))} · order: sorted both times {x == sorted(x) and y == sorted(y)}')
    elif op == '~' and isinstance(x, str) and isinstance(y, str):
        n = 0
        while n < min(len(x), len(y)) and x[n] == y[n]:
            n += 1
        m = 0
        while m < min(len(x), len(y)) - n and x[-1 - m] == y[-1 - m]:
            m += 1
        lines += [f'  common prefix {n} chars, common suffix {m} chars', f'  before (span): {x[n:len(x) - m]!r}', f'  after  (span): {y[n:len(y) - m]}']
    elif op == '+':
        lines.append(f'  after:  {cut(y)}')
    else:
        lines += [f'  before: {cut(x)}', f'  after:  {cut(y)}']
    return lines


def entry_plain(op, p, x, y):
    """fix-r4 / fix-r6's per-path lines: the common prefix shown once (these were appended sentences), then the rest."""
    lines = [f'{op} {p}']
    if x is not None and op == '~':
        xs, ys = cut(x), cut(y); n = 0
        while n < min(len(xs), len(ys)) and xs[n] == ys[n]:
            n += 1
        lines += [f'  common prefix: {n} chars (…{xs[max(0, n - 60):n]})', f'  before (rest): {xs[n:]!r}', f'  after  (rest): {ys[n:]}']
    elif op == '+':
        lines.append(f'  after:  {cut(y)}')
    else:                                       # '-', or a '~' whose old value is JSON null (wave 55 printed only "before")
        lines.append(f'  before: {cut(x)}')
    return lines


def render(A, B, shas, label, opts, intended):
    """The whole record as a list of lines, plus the exit code."""
    out = []
    walk(A, B, '', out)
    record, to = opts.get('--record', 'expectations-diff.txt'), opts.get('--to', 'the regeneration')
    a_sha, b_sha, g_sha = shas
    lines = [f'# {record} — the structural diff of expectations.json, {label} → {to} (plan-build.py, never hand-edited)',
             f'# before sha256 {a_sha} · after sha256 {b_sha} (plan-build.py {g_sha[:16]}…)',
             f'# {len(out)} difference(s); every other value identical (the JSON is the indent-1 rendering both times)', '']
    for op, p, x, y in out:
        lines += entry_tagged(op, p, x, y, intended) if intended is not None else entry_plain(op, p, x, y)
        lines.append('')
    lines.append(f'# top-level keys: before {len(A)} · after {len(B)}; planDecisions ids: before {len(A.get("planDecisions", []))} · after {len(B.get("planDecisions", []))}')
    rc = 0
    if intended is not None:
        changed = {p for _, p, _, _ in out}
        stray, missing = sorted(changed - set(intended)), sorted(set(intended) - changed)
        lines.append(f'# intended paths {len(intended)} · changed paths {len(changed)} · NOT intended {len(stray)} {stray} · intended but unchanged {len(missing)} {missing}')
        lines.append(f'# the structural diff is exactly the intended set: {"YES" if not stray and not missing else "NO"}')
        rc = 1 if stray or missing else 0
    elif opts.get('--appends-only'):
        # an APPEND is a '~' whose old string is a prefix of the new one, or a '+'; a '-' or any other '~' is not
        nonappend = [p for op, p, x, y in out if op == '-' or (op == '~' and not (isinstance(x, str) and isinstance(y, str) and y.startswith(x)))]
        lines.append(f'# appends only: {"YES" if not nonappend else "NO — " + ", ".join(nonappend)}')
        rc = 1 if nonappend else 0
    return lines, rc


def read(path, what):
    """Bytes of an input, or a usage refusal naming it."""
    try:
        with open(path, 'rb') as fh:
            return fh.read()
    except OSError:
        raise UsageError(f'{what} not readable: {path}')


def parse(raw, path, what):
    """A JSON object, or a usage refusal: malformed input is exit 2, never a traceback with exit 1 (1 means "verdict NO")."""
    try:
        val = json.loads(raw.decode('utf-8'))
    except ValueError as e:                                  # JSONDecodeError and UnicodeDecodeError are both ValueErrors
        raise UsageError(f'{what} is not valid UTF-8 JSON: {path} ({e})')
    if not isinstance(val, dict):
        raise UsageError(f'{what} must be a JSON object: {path}')
    return val


def main(argv):
    opts, (a_p, b_p, label, gen) = parse_args(argv)
    raw = [read(a_p, 'before'), read(b_p, 'after'), read(gen, 'generator')]
    A, B = parse(raw[0], a_p, 'before'), parse(raw[1], b_p, 'after')
    for what, x in (('before', A), ('after', B)):            # the footer counts planDecisions ids
        if not isinstance(x.get('planDecisions', []), list):
            raise UsageError(f'{what}: planDecisions must be a JSON list')
    intended = None
    if '--intended' in opts:
        spec = parse(read(opts['--intended'], 'intended file'), opts['--intended'], 'intended file')
        if not isinstance(spec.get('paths'), dict):
            raise UsageError(f"{opts['--intended']}: want {{\"paths\": {{<json path>: <why>}}}}")
        intended = spec['paths']
    lines, rc = render(A, B, [hashlib.sha256(r).hexdigest() for r in raw], label, opts, intended)
    sys.stdout.write('\n'.join(lines) + '\n')
    return rc


if __name__ == '__main__':
    try:
        # UTF-8 whatever the runner's locale: the records carry '→', '·', '…' and the refusal line '—'. A stream the caller
        # closed (>&-) is None: skip it, so the verdict's exit code still stands (round 3, M6).
        for stream in (sys.stdout, sys.stderr):
            if stream is not None:
                stream.reconfigure(encoding='utf-8')
        sys.exit(main(sys.argv[1:]))
    except UsageError as e:
        print(f'{USAGE}\n  REFUSED — {e}', file=sys.stderr)
        sys.exit(2)
    except Exception as e:      # noqa: BLE001 — ONE catch-all, by design (the toolkit's exit-code rule)
        # anything else that stops the walk (an unhashable id, a JSON nested past the recursion limit, …): exit 2 with
        # what broke, never a traceback + exit 1, which is the code of the verdict NO. One line, in gate-common.mjs
        # runMain()'s wording (round 3, M10); TITAN_DEBUG=1 adds the stack.
        print(f"REFUSED — could not finish: {type(e).__name__}: {str(e).splitlines()[0] if str(e) else ''} "
              f"(exit 2; TITAN_DEBUG=1 prints the stack)", file=sys.stderr)
        if os.environ.get('TITAN_DEBUG'):
            import traceback
            traceback.print_exc()
        sys.exit(2)
