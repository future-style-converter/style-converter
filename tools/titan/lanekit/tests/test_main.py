"""lanekit.main: the argument check and the one top-level catch-all. Stdlib only."""
import contextlib
import io
import unittest

from lanekit.main import parse, run
from gate_common import UsageError

U = 'usage: x <run>'


class Parse(unittest.TestCase):
    def test_ok(self):
        self.assertEqual(parse(['r', '--runs-root', 'd'], ('--runs-root',), 1, U), (['r'], {'--runs-root': 'd'}))

    def test_refusals(self):
        for argv, why in ((['r', '--nope', 'v'], 'unknown flag --nope'),
                          (['r', '--runs-root', 'a', '--runs-root', 'b'], 'given twice'),
                          (['r', '--runs-root', ''], 'without a value'),
                          (['r', '--runs-root'], 'without a value'),
                          (['--runs-root', '--x', 'r'], 'without a value'),
                          ([], 'want 1 positional'),
                          (['a', 'b'], 'want 1 positional')):
            with self.assertRaises(UsageError, msg=repr(argv)) as cm:
                parse(argv, ('--runs-root',), 1, U)
            self.assertIn(why, str(cm.exception))
            self.assertNotIn('\n', str(cm.exception), 'one line, so the catch-all prints all of it')


class CatchAll(unittest.TestCase):
    def test_unplanned_error_is_exit_2_one_line(self):
        err = io.StringIO()
        with contextlib.redirect_stderr(err):
            rc = run(lambda: {}['missing'])
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.getvalue().splitlines()), 1)
        self.assertIn('KeyError', err.getvalue())

    def test_return_value_passes(self):
        self.assertEqual(run(lambda a: a, 1), 1)


class _ClosedPipe:
    """A stdout whose reader has left: write raises (mid read-out) or only flush does (the read-out was buffered)."""
    def __init__(self, on_write):
        self.on_write = on_write
        self.flushes = 0

    def write(self, s):
        if self.on_write:
            raise BrokenPipeError(32, 'Broken pipe')
        return len(s)

    def flush(self):
        self.flushes += 1
        raise BrokenPipeError(32, 'Broken pipe')


class ClosedPipe(unittest.TestCase):
    """A reader that closes stdout early (`| head`): never a traceback, never exit 1 (S2 of the skeptic round)."""
    def _run(self, out, main):
        err = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            rc = run(main)
        return rc, err.getvalue()

    def test_closed_mid_readout_is_exit_2_one_line(self):
        def main():
            print('a read-out line')
            return 1
        rc, err = self._run(_ClosedPipe(on_write=True), main)
        self.assertEqual(rc, 2, 'the verdict was never reached')
        self.assertEqual(len(err.splitlines()), 1)
        self.assertIn('closed stdout', err)

    def test_closed_after_readout_keeps_the_code_quietly(self):
        def main():
            print('a read-out line')
            return 1
        rc, err = self._run(_ClosedPipe(on_write=False), main)
        self.assertEqual(rc, 1, 'main had returned: its own code stands')
        self.assertEqual(err, '')

    def test_closed_then_unplanned_error_is_exit_2_one_line(self):
        def main():
            print('a read-out line')
            return {}['missing']
        rc, err = self._run(_ClosedPipe(on_write=False), main)
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.splitlines()), 1, err)

    def test_planned_exit_keeps_its_code(self):
        def main():
            print('a read-out line')
            raise SystemExit(1)
        out = _ClosedPipe(on_write=False)
        with self.assertRaises(SystemExit) as cm:
            self._run(out, main)
        self.assertEqual(cm.exception.code, 1)
        self.assertGreater(out.flushes, 0, 'the buffered read-out is flushed (and a closed pipe absorbed) before the exit')


class _FailingStdout:
    """A stdout that fails other than by a closed pipe: write or flush raises the given OSError (EBADF: fd 1 not
    writable; ENOSPC: a full disk, as /dev/full gives)."""
    def __init__(self, on_write=None, on_flush=None):
        self.on_write, self.on_flush = on_write, on_flush

    def write(self, s):
        if self.on_write:
            raise self.on_write
        return len(s)

    def flush(self):
        if self.on_flush:
            raise self.on_flush


class StdoutFails(unittest.TestCase):
    """Every other way stdout can fail (N1 of the round-2 verification): one line, exit 2 — or, with no stdout at all,
    main's own code — never a traceback, never exit 1."""
    def _run(self, out, main):
        err = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            rc = run(main)
        return rc, err.getvalue()

    def test_no_stdout_keeps_the_code_quietly(self):
        def main():
            print('a read-out line')          # dropped: sys.stdout is None (fd 1 was closed)
            return 1
        self.assertEqual(self._run(None, main), (1, ''))

    def test_no_stdout_then_unplanned_error_names_that_error(self):
        rc, err = self._run(None, lambda: {}['missing'])
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.splitlines()), 1, err)
        self.assertIn('KeyError', err)

    def test_write_error_mid_readout_is_exit_2_one_line(self):
        def main():
            print('a read-out line')
            return 0
        rc, err = self._run(_FailingStdout(on_write=OSError(9, 'Bad file descriptor')), main)
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.splitlines()), 1, err)
        self.assertIn('Bad file descriptor', err)

    def test_flush_error_after_readout_is_exit_2_one_line(self):
        def main():
            print('a read-out line')
            return 0
        rc, err = self._run(_FailingStdout(on_flush=OSError(28, 'No space left on device')), main)
        self.assertEqual(rc, 2, 'the read-out was lost: not the verdict code 0')
        self.assertEqual(len(err.splitlines()), 1, err)
        self.assertIn('writing stdout failed: OSError', err)

    def test_planned_exit_with_a_lost_readout_is_exit_2(self):
        def main():
            print('a read-out line')
            raise SystemExit(0)
        rc, err = self._run(_FailingStdout(on_flush=OSError(28, 'No space left on device')), main)
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.splitlines()), 1, err)

    def test_stderr_gone_too_is_still_exit_2(self):
        err = io.StringIO()
        err.close()                           # nobody left to tell: still exit 2, never a traceback
        with contextlib.redirect_stdout(None), contextlib.redirect_stderr(err):
            rc = run(lambda: {}['missing'])
        self.assertEqual(rc, 2)

    def test_closed_file_is_exit_2_one_line(self):
        out = io.StringIO()
        out.close()
        rc, err = self._run(out, lambda: print('a read-out line'))
        self.assertEqual(rc, 2)
        self.assertEqual(len(err.splitlines()), 1, err)
        self.assertIn('ValueError', err)


if __name__ == '__main__':
    unittest.main()
