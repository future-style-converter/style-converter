# Provenance: geometry_common.paths (tools/titan/results/wave53-plan/geometry_common.py,
# blob 3b0f84da8d199d209df336e2d4205405f3d24c4c) and residual-read.py capture_path
# (tools/titan/results/wave55-plan/residual-read.py, blob 5f37efd912b3ac8cc854c83ca22d4306b61509bd).
"""geomlib.captures — where a run's composed captures and the frozen refs live.

Both frozen copies derived ROOT from their own
location (four directories up); here every root is an argument, so the same
code serves any tree, and a test can point it at a synthetic one.

Stdlib only: the gate calls it on CI, where there is no PIL.
"""
import os

# Composed-capture folders inside a gate section, per platform (section-runner
# layout; the same table as gate-common.mjs CAPTURE_DIRS).
CAPTURE_DIRS = {'web': 'screenshots', 'ios': 'ios-screenshots', 'android': 'android-screenshots'}
# geometry_common's iteration order: the ref first (a probe's self-check row),
# then the three platforms.
LABELS = ('ref', 'web', 'ios', 'android')
# The ref variant every wave-52..55 score was computed against. Not a wave
# literal: it names the ref-capture recipe, and refs_dir() takes another.
DEFAULT_VARIANT = 'white-black-ink-font-lh-imgpad-htmlpins-rootbg-uamargin'


def refs_dir(tree_root, sha, variant=DEFAULT_VARIANT):
    """<tree>/tools/wpt/refs/<sha>/<variant>: the frozen browser refs of one
    WPT revision (gitignored; the tree root comes from resolve_tree_root)."""
    return os.path.join(tree_root, 'tools', 'wpt', 'refs', sha, variant)


def flat_name(test):
    """'a/b-001' -> 'a__b-001' (the section-runner file stem; geometry_common
    passes the test WITHOUT '.html')."""
    return test.replace('/', '__')


def capture_path(run_dir, section, test, platform):
    """The composed capture of `<section>/<test>` (no '.html') on one platform
    of a run dir (the dir that holds sections/)."""
    return os.path.join(run_dir, 'sections', section, CAPTURE_DIRS[platform],
                        'wpt__%s__%s.png' % (section, flat_name(test)))


def ref_path(refs, section, test):
    """The frozen browser ref PNG of `<section>/<test>` (no '.html')."""
    return os.path.join(refs, section, flat_name(test) + '.png')


def paths(run_dir, refs, section, test):
    """[(label, png path)] for the ref and the three platform captures, in
    geometry_common.paths order (ref, web, ios, android)."""
    out = []
    for label in LABELS:
        if label == 'ref':
            out.append((label, ref_path(refs, section, test)))
        else:
            out.append((label, capture_path(run_dir, section, test, label)))
    return out


def split_cell(cell):
    """'<section>/<test>.html <plat>' -> (section, test without '.html', plat).
    The residual read's cell key; '.html' is stripped only when present, as
    residual-read.py capture_path did."""
    page, plat = cell.rsplit(' ', 1)
    sec, test = page.split('/', 1)
    if test.endswith('.html'):
        test = test[:-5]
    return sec, test, plat


def cell_path(run_dir, cell):
    """The composed capture of one residual cell in a run dir."""
    sec, test, plat = split_cell(cell)
    return capture_path(run_dir, sec, test, plat)


def run_id(run_dir, roots):
    """The canonical id of a resolved run dir: the name under which one of `roots` (runs roots) holds that very dir, or
    None when none does. A run may be typed as an id, an absolute or relative path, with a trailing slash, or through a
    symlink alias; the records downstream tools compare (score-gate records ids; adjudicate's GEOMETRY PAIR guard
    compares strings) must name it one way, so the spelling never reaches a record.

    Order: the dir's own (link-target) name first, so an alias anywhere names the run it points at; then the name as
    given, so a runs-root entry that is itself a link to a dir outside every root keeps its id; then any entry of a root
    that is the same dir (os.path.samefile: a letter-case spelling on a case-insensitive volume), real entries first."""
    names = list(dict.fromkeys((os.path.basename(os.path.realpath(run_dir)), os.path.basename(os.path.abspath(run_dir)))))
    roots = [r for r in dict.fromkeys(roots) if r and os.path.isdir(r)]

    def same(c):
        """True when c exists and is run_dir itself (device + inode, links followed)."""
        try:
            return os.path.samefile(c, run_dir)
        except OSError:
            return False

    for name in names:
        for root in roots:
            if name in os.listdir(root) and same(os.path.join(root, name)):   # exact entry, not a case-folded lookup
                return name
    for root in roots:
        # a real entry before a link to it (the letter-case spelling of `x` names `x`, not an alias of it)
        for entry in sorted(os.listdir(root), key=lambda e: (os.path.islink(os.path.join(root, e)), e)):
            if same(os.path.join(root, entry)):
                return entry
    return None
