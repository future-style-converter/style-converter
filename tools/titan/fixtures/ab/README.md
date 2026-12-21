# fixtures/ab — inputs and pinned outputs for ab-diff.mjs and ab-arms.sh

| file | kind | what |
|---|---|---|
| `goldens.json` | synthetic (data) | `runs` (the two local gate runs the local differentials read: wave55-open, wave55-final), `commits` (none), the frozen per-wave copies with their git blob shas, the arguments of the refusal golden and of the two local differentials, and the waves the ab-arms self-test uses (97 = a wave that does not exist; 55 = the frozen runner's layout in the differential). |
| `frozen.open-to-final.txt` | verbatim output | stdout of the FROZEN `tools/titan/results/wave52-gate/ab-diff.mjs` (blob 13121a32…), run as a copy from a scratch mirror on 2026-12-18 with `wave55-open wave55-final --threshold 0.002` (campaign-tree runs). sha256 9890109399b928e8…. Keeps the oracle after those runs are pruned. |
| `frozen.final-to-open.ios-android.txt` | verbatim output | the same copy, `wave55-final wave55-open --threshold 0.0005 --platforms ios,android`. sha256 28ea03ce35051e61…. |
| `wave55.code-paths.txt` | verbatim (7 lines) | wave 55's code pathspec (`wave55-gate/ab-arms55.sh:98`), i.e. the first seven pathspecs of `tools/titan/code-paths.txt`; what a wave-55 replay of ab-arms.sh passes as `--code-paths`. Read by the ab-arms self-test (`ab-arms.test.mjs` passes it as `AB_CODE_PATHS`, from `goldens.json` `abArms.codePaths`): every section's `--code-paths`, and the `diff` section checks it equals the frozen runner's embedded `CODE_PATHS` (check D-1), so a drift turns a test red. |

The ab-arms self-test needs no committed fixture: every repository, stub and arms file is built at test time under
`os.tmpdir()` (`ab-arms.selftest.sh`), so no path here is named `out`, `build` or `*.log`.
