// tools/titan/declaration-case.mjs — `COLOR: RED` is `color: red` (wave 60).
//
// WHY. Old pages write their declarations in capitals: <a style='COLOR:#c0c;Text-Decoration:None'>. Property names,
// keywords, units and functions have no case (CSS 2.2 §4.1.3), but the reader compared
// them letter by letter and nothing of such a declaration counted. Names the author made up do have one, and so has text:
// both stay as they are written.

/** Properties whose value may hold a name of the author's: only the units in it are written small. */
const NAMED = new RegExp(`^(?:font|font-(?:family|feature|variation|language|palette).*|animation.*|transition.*|grid.*|counter.*|content|quotes`
  + `|list-style.*|view-.*|scroll-timeline.*|timeline.*|container.*|anchor.*|position-(?:anchor|try).*|will-change|string-set|hyphenate-character`
  + `|page|flow-.*|voice-family|text-emphasis.*|all|syntax|inherits|initial-value|src)$`);

/** Words with capitals in them, colours (css-color-4 §6.2, §6.3) and functions: the reader and the runtimes know them by
 *  this spelling. */
const SPELLED = new Map([...['translate', 'rotate', 'scale', 'skew'].flatMap((name) => ['X', 'Y', 'Z'].map((axis) => name + axis)),
  'AccentColor', 'AccentColorText', 'ActiveText', 'ButtonBorder', 'ButtonFace', 'ButtonText', 'Canvas', 'CanvasText', 'Field',
  'FieldText', 'GrayText', 'Highlight', 'HighlightText', 'LinkText', 'Mark', 'MarkText', 'SelectedItem', 'SelectedItemText', 'VisitedText',
  'currentColor'].map((word) => [word.toLowerCase(), word]));

/** A string, an address, a custom name, a number with its unit, or a word. */
const PART = /"(?:[^"\\]|\\[\s\S])*"|'(?:[^'\\]|\\[\s\S])*'|(?<![-\w])url\([^)"']*\)|--[-\w]+|(?<![-\w#\\.])[+-]?(?:\d+\.?\d*|\.\d+)[a-z%]+|(?<![\w\\#-])-?[a-z][-\w]*/gi;

/** `[name, value]` as the rest of the reader compares them. */
export function inLowerCase(name, value) {
  if (!/[A-Z]/.test(name + value) || name.startsWith('--')) return [name, value];
  const prop = name.toLowerCase();
  const named = NAMED.test(prop);
  return [prop, String(value).replace(PART, (part) => {
    if (/^(?:["']|url\(|--)/i.test(part) || (named && !/^[+-]?[\d.]/.test(part))) return part;
    const small = part.toLowerCase();
    // `translateX`, `optimizeLegibility`: a small word with a capital inside is spelled as the specifications do.
    return part === small || /^[a-z]+[A-Z]/.test(part) ? part : SPELLED.get(small) ?? small;
  })];
}
