// tools/titan/white-space-longhands.mjs — `white-space-collapse` and `text-wrap-mode` as `white-space` (wave 60).
//
// WHY. css-text-4 §3 splits `white-space` into two longhands. The reader folds or keeps the spaces of a text by
// `white-space` alone, and so do the runtimes when they lay the text out: `white-space-collapse: preserve` lost every
// second space already here. Each usual pair has a keyword that says the same (§3.1), so the pair goes out as that.

const KEYWORD = {
  'collapse wrap': 'normal', 'collapse nowrap': 'nowrap',
  'preserve wrap': 'pre-wrap', 'preserve nowrap': 'pre',
  'preserve-breaks wrap': 'pre-line', 'break-spaces wrap': 'break-spaces',
};
const PARTS = Object.fromEntries(Object.entries(KEYWORD).map(([pair, word]) => [word, pair.split(' ')]));

/** `props` with the two longhands, and a `white-space` of two words, put into one keyword; other pairs stay. */
export function joinWhiteSpace(props) {
  const words = String(props['white-space'] ?? '').trim().toLowerCase().split(/\s+/);
  if (props['white-space-collapse'] === undefined && words.length < 2) return props;
  let [collapse, wrap] = PARTS[words[0]] ?? ['collapse', 'wrap'];
  for (const [name, value] of Object.entries(props)) {        // cascade order: the last one said stands
    const v = String(value).trim().toLowerCase();
    if (name === 'white-space' && words.length > 1) {
      for (const w of words) if (/^(?:no)?wrap$/.test(w)) wrap = w; else collapse = w;
    } else if (name === 'white-space') [collapse, wrap] = PARTS[v] ?? [collapse, wrap];
    else if (name === 'white-space-collapse') collapse = v;
    else if (name === 'text-wrap-mode') wrap = v;
  }
  const word = KEYWORD[`${collapse} ${wrap}`];
  if (!word) return props;
  const { 'white-space-collapse': a, 'text-wrap-mode': b, ...rest } = props;
  return { ...rest, 'white-space': word };
}
