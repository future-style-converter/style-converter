"""lanekit.main — the one top-level catch-all of a lane script, and its argument reader.

Why: exit 1 is a lane script's own verdict (a probe's self-check failed). An
error nobody planned for — a run that is not there, a document of a shape the
census did not foresee — must be exit 2 with ONE line on stderr, never a
traceback that ends in exit 1. The unplanned-error line is geomlib.cli.run's
(the geometry lane's, shared, not re-implemented here); refusals raise
gate_common.UsageError, which it reports in the same one-line form.

run() adds what geomlib.cli.run does not survive: a stdout that fails. Its
handler flushes stdout before it prints its line, so a broken stdout raised
again there, outside every except — a traceback, exit 1 or 120. run() owns
stdout for the whole script instead, with ONE rule for every way it can fail:
  - a reader that closed the pipe AFTER the read-out was complete, or no stdout
    at all (fd 1 closed: Python sets sys.stdout to None and drops each print, as
    node writes to /dev/null) -> the script's own code, quietly (as lanekit.mjs
    guardStdout does);
  - a reader that closed the pipe MID read-out -> the verdict was never
    reached: one line, exit 2;
  - any other stdout failure (EBADF, a full disk, a closed file object) -> the
    read-out was lost: one line, exit 2;
  - an error raised while stdout was failing -> one line naming the error main
    raised (not the flush's echo of it), exit 2.
Stdlib only.
"""
import os
import sys

_TITAN = os.path.dirname(os.path.dirname(os.path.realpath(__file__)))
for _p in (_TITAN, os.path.join(_TITAN, 'geometry')):
    if _p not in sys.path:
        sys.path.insert(0, _p)
from geomlib.cli import run as _catch_all, unfinished_line as _unfinished_line  # noqa: E402
from gate_common import UsageError  # noqa: E402

PIPE_CLOSED = ('REFUSED — could not finish: the reader closed stdout before the read-out ended '
               '(exit 2; the verdict was not reached)')


def _discard_stdout():
    """Point fd 1 at /dev/null, so the interpreter's exit-time flush of what is still buffered cannot raise again."""
    try:
        fd = os.open(os.devnull, os.O_WRONLY)
        os.dup2(fd, sys.stdout.fileno())
        os.close(fd)
    except (AttributeError, OSError, ValueError):
        pass                                  # no stdout, a closed one, or a test double: nothing flushes at exit


def _say(line):
    """The one line on stderr; if stderr is gone too there is nobody left to tell (never a traceback)."""
    try:
        print(line, file=sys.stderr)
    except Exception:  # noqa: BLE001
        pass


def _flush():
    """Flush what main printed. None when it reached the reader, when the reader already left (a closed pipe: the
    read-out was complete) or when there is no stdout (None: every print was dropped, as node does for a closed fd 1);
    else the exception that lost the read-out."""
    if sys.stdout is None:
        return None
    try:
        sys.stdout.flush()
    except BrokenPipeError:
        _discard_stdout()
        return None
    except Exception as e:  # noqa: BLE001  (EBADF, ENOSPC, a closed file: the read-out was lost)
        _discard_stdout()
        return e
    return None


def _lost(e):
    return 'REFUSED — could not finish: writing stdout failed: %s: %s (exit 2; the read-out was lost)' % (
        e.__class__.__name__, str(e).split('\n')[0])


def run(main, *args):
    """main(*args)'s return value through the one catch-all (geomlib.cli.run): an unplanned Exception is exit 2 with
    one line; SystemExit passes through. A failing stdout follows the rule in the module docstring."""
    def body():
        try:
            rc = main(*args)
        except SystemExit:
            lost = _flush()                   # a planned exit keeps its code; its output may still be buffered
            if lost is None:
                raise
            _say(_lost(lost))
            return 2
        except BrokenPipeError:
            _discard_stdout()                 # mid read-out: the verdict was never reached
            _say(PIPE_CLOSED)
            return 2
        lost = _flush()
        if lost is not None:
            _say(_lost(lost))
            return 2
        return rc
    try:
        return _catch_all(body)
    except Exception as e:  # noqa: BLE001  (geomlib's handler failed itself: its flush met the broken stdout)
        _discard_stdout()
        _say(_unfinished_line(e.__context__ if e.__context__ is not None else e))
        return 2


def parse(argv, value_flags, n_positional, usage):
    """argv (without the program name) -> (positionals, {flag: value}). Every flag must be one of
    value_flags, given once, with a non-empty value that is not another flag; exactly n_positional
    positionals. Anything else raises UsageError with ONE line: the reason, then the usage in brackets."""
    pos, flags = [], {}
    i = 0
    while i < len(argv):
        a = argv[i]
        if a.startswith('--'):
            if a not in value_flags:
                raise UsageError('unknown flag %s (%s)' % (a, usage))
            if a in flags:
                raise UsageError('%s given twice (%s)' % (a, usage))
            v = argv[i + 1] if i + 1 < len(argv) else None
            if v is None or v == '' or v.startswith('--'):
                raise UsageError('%s given without a value (%s)' % (a, usage))
            flags[a] = v
            i += 2
            continue
        pos.append(a)
        i += 1
    if len(pos) != n_positional:
        raise UsageError('want %d positional argument(s), got %d (%s)' % (n_positional, len(pos), usage))
    return pos, flags
