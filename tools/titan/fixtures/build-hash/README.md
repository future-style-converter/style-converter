# fixtures/build-hash/

Inputs for `tools/titan/build-hash.test.mjs`.

| file | kind | what |
|---|---|---|
| `wave55.code-paths.txt` | verbatim | wave 55's seven code pathspecs, from `results/wave55-gate/installed-build-hash.sh:42` (same list as `wave55-gate/ab-arms55.sh:98`); passed as `--code-paths` by the wave-55 differential |
| `goldens.json` | synthetic | `runs` / `commits` (both empty: no golden needs a run dir or a commit) and the description of the DIFFERENTIAL oracle |

Everything else the tests need (a throwaway git repo, the apk zip, the .app
bundle, the stubs, the device pool) is built at test time under
`os.tmpdir()`: the real layout has `build/` path segments that `.gitignore`
ignores, so none of it may live here.
