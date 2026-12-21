"""tools/titan/gate_common.py — the Python twin of gate-common.mjs.

Why this file exists: three shared Python tools (the geometry gate, the plan
engine, the lane kit) need the same answers as the JavaScript readers to
"which directory is run <id>?", "which tree holds the frozen refs?" and
"which plan file?". Each per-wave Python script used to derive them from its
own location (ROOT = parents[4]), which is why it had to be copied into every
wave folder. The rules below are gate-common.mjs's, line for line; the parity
is pinned by gate-common.test.mjs, which runs both on the same synthetic tree.

Stdlib only (runs on any python3 from 3.9), so that parity test runs on CI.
Import it by putting tools/titan on sys.path:
    sys.path.insert(0, str(Path(__file__).resolve().parents[N]))  # -> tools/titan
    import gate_common
"""
import os
from pathlib import Path

# Absolute anchors, derived once from this file's own location.
TITAN_DIR = Path(__file__).resolve().parent
REPO_ROOT = TITAN_DIR.parent.parent


class UsageError(Exception):
    """A usage error: the CLI prints the message to stderr and exits 2."""

    exit_code = 2


def _is_run_dir(d):
    # A run dir is a directory that has sections/ (score-gate's own test).
    return bool(d) and (Path(d) / "sections").exists()


def runs_roots(runs_root=None, env=None, own_root=None):
    """The roots a run id is looked up under, in order: the explicit one,
    this tree's own, then $TITAN_RUNS_ROOT (a fallback, never an override)."""
    env = os.environ if env is None else env
    own_root = TITAN_DIR / "runs" if own_root is None else own_root
    return [str(r) for r in (runs_root, own_root, env.get("TITAN_RUNS_ROOT")) if r]


def resolve_run(id_or_path, runs_root=None, env=None, own_root=None):
    """A run id or path -> absolute run dir (str), or None."""
    # An empty value would match a root itself; refuse it.
    if not isinstance(id_or_path, str) or id_or_path == "":
        return None
    candidates = [id_or_path] + [os.path.join(r, id_or_path) for r in runs_roots(runs_root, env, own_root)]
    for c in candidates:
        if _is_run_dir(c):
            return os.path.abspath(c)
    return None


def require_run(id_or_path, runs_root=None, env=None, own_root=None):
    """resolve_run that raises UsageError naming every root searched."""
    d = resolve_run(id_or_path, runs_root, env, own_root)
    if d:
        return d
    roots = ", ".join(runs_roots(runs_root, env, own_root))
    raise UsageError('no run dir with sections/ for "%s" (tried it as a path, then under: %s)' % (id_or_path, roots))


def resolve_tree_root(tree_root=None, env=None, own_root=None):
    """The tree that holds non-run inputs (tools/wpt/refs, the cwd for plan
    commands): explicit; else this tree when it has the refs; else
    $TITAN_TREE_ROOT; else this tree."""
    env = os.environ if env is None else env
    own_root = REPO_ROOT if own_root is None else own_root
    if tree_root:
        return os.path.abspath(tree_root)
    if (Path(own_root) / "tools" / "wpt" / "refs").exists():
        return str(own_root)
    if env.get("TITAN_TREE_ROOT"):
        return os.path.abspath(env["TITAN_TREE_ROOT"])
    return str(own_root)


def _is_wave_number(s):
    # Two to four digits, no prefix — as the per-wave folders spell it.
    return isinstance(s, str) and 2 <= len(s) <= 4 and all("0" <= ch <= "9" for ch in s)


def plan_path(exp=None, wave=None, repo_root=None):
    """The plan (expectations.json) a tool reads. Exactly one of exp / wave;
    there is no default plan. The file must exist."""
    repo_root = REPO_ROOT if repo_root is None else repo_root
    if exp and wave:
        raise UsageError("give --exp <expectations.json> OR --wave <NN>, not both")
    if not exp and not wave:
        raise UsageError("no plan named: give --exp <expectations.json> or --wave <NN> (there is no default plan)")
    if exp:
        f = os.path.abspath(exp)
    else:
        if not _is_wave_number(str(wave)):
            raise UsageError('--wave wants a wave number such as 55, got "%s"' % wave)
        f = os.path.join(str(repo_root), "tools", "titan", "results", "wave%s-plan" % wave, "expectations.json")
    if not os.path.exists(f):
        raise UsageError("plan not found: %s" % f)
    return f


def read_code_paths(file=None):
    """The pathspecs that count as code a device run builds from
    (tools/titan/code-paths.txt): one per line, # comments and blanks dropped."""
    f = str(TITAN_DIR / "code-paths.txt") if file is None else file
    if not os.path.exists(f):
        raise UsageError("code-paths file not found: %s" % f)
    with open(f, encoding="utf-8") as fh:
        return [l.strip() for l in fh if l.strip() and not l.strip().startswith("#")]
