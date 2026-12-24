# First run on Linux (PR 177, CI run of 2026-12-21)

The toolkit's first run on ubuntu-latest (node 24.24.0, bash 5, GNU tools, python 3.12.3 without PIL / numpy).
Result of `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs` at `08011659`:
2875 tests, 2776 pass, **4 fail**, 95 skipped. Every other new test passed unchanged.

| # | failing test | cause | fix |
|---|---|---|---|
| 1 | `build-hash.test.mjs` "--out appends…" (the closed-stdout case) | **Tool defect.** `build-hash.sh` started with fd 1 closed (`>&-`) exited 0 on Linux instead of 2. It judged "could stdout be written" by the exit code of `cat "$BLOCK"`; with fd 1 free, a redirection opened earlier in the script can land on fd 1, and which shell leaves it there differs (bash 3.2: `cat` failed; bash 5: `cat` succeeded). | `build-hash.sh` decides once, at its first line, whether fd 1 is open (`( exec 2>&-; exec 8>&1 )`: a forked subshell asks for a copy of fd 1 and opens no file), points fd 1 at /dev/null when it is not, and reports the refusal from that flag. Checked on bash 3.2 for stdout closed / a file / a pipe / /dev/null / read-only, stderr closed, both closed, and a caller-owned fd 8. Mutant "flag ignored at the end" fails test 4 locally. |
| 2 | `ab-arms.test.mjs` self-test `refuse`, check T5b3b | **Test assumption.** T5b3b runs the runner under `LC_ALL=fr_FR.UTF-8`; the runner image has no such locale, so bash printed `setlocale: LC_ALL: cannot change locale` on every assignment and stderr was no longer one line. | The self-test runs T5b3b only where `locale -a` lists the locale and otherwise prints the check as `NOT RUN`, by name. |
| 3 | `plan-prose.test.mjs` "plan-prose usage refusals…" | **Test assumption.** A JSON nested 100000 deep raises `RecursionError` on Homebrew python 3.12.12 but is parsed by Ubuntu's 3.12.3, where the tool then refuses the list by its type guard (exit 2, usage + REFUSED). | The case accepts exactly those two whole-stderr shapes; anything else, a `Traceback` included, still fails. |
| 4 | `plan-prose.test.mjs` "json-intended-diff usage refusals…" | Same as 3. | Same as 3. (The catch-all itself stays pinned portably by the `TypeError` case beside it.) |

Also on that run, CodeQL (`js/shell-command-injection-from-environment`) flagged four test lines that handed absolute
paths to `bash -c` as positional arguments (`adjudicate.test.mjs`, `cells.test.mjs`, `watchlist-check.test.mjs` twice).
The scripts were literals and the paths were never parsed by the shell; they now travel as environment values
(`"$T_NODE" "$T_TOOL" …`), so no path is in the shell's argument list at all.

Open, recorded in FOLLOW-UPS (W19): under a locale that is not installed, `ab-arms.sh` still refuses with exit 2, but
the line it folds into its REFUSED message is bash's `setlocale` warning instead of git's reason.

Lesson for the contract's four environments: they model the checker's inputs (no gate runs, bare python), not its
shell. Nothing on a Mac runs bash 5; a shell-behaviour difference can only be caught by the checker itself.
