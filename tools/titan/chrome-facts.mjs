// tools/titan/chrome-facts.mjs — what only the browser can say about a style sheet: is this media query or @supports
// condition true, and is this declaration valid? (wave 60)
//
// WHY. The page reader evaluates both itself, from closed tables. What stands outside them it dropped: a block behind
// `(width >= 300px)` or `(prefers-reduced-motion: no-preference)` was lost, and `width: 100px; width: -5px` went out
// with the invalid value. The references are Chrome's pictures, so Chrome decides.
//
// Reading a page is synchronous. A question without an answer is noted, extractFixture asks the notes and reads the
// page once more. Without a browser (unit tests, the static path) nothing is asked, and the tables decide as before.
// The answers do not depend on the page: the viewport and the preferences are always those of the reference.

const known = { media: new Map(), supports: new Map(), valid: new Map() };
const open = { media: new Set(), supports: new Set(), valid: new Set() };

/** The answer, or null when it is not known yet; then the question is noted. */
function answer(kind, question) {
  if (known[kind].has(question)) return known[kind].get(question);
  open[kind].add(question);
  return null;
}

export const mediaIsTrue = (list) => answer('media', list) === true;
export const supportsIsTrue = (condition) => answer('supports', condition) === true;
/** False only when Chrome refuses the declaration. What still holds an attr() or a var() cannot be judged alone, and a
 *  colour in a profile of the page (`color(--foo …)`) is a gap of Chrome, not a mistake. */
export const isRefused = (name, value) => !/\b(?:var|attr|env)\(|\bcolor\(\s*--/i.test(value) && answer('valid', JSON.stringify([name, value])) === false;

export const hasOpenQuestions = () => Object.values(open).some((s) => s.size > 0);
export function forgetQuestions() { for (const s of Object.values(open)) s.clear(); }

/** In the page: the answers in the order of the questions. */
const inPageAnswers = ({ media, supports, valid }) => ({
  media: media.map((q) => matchMedia(q).matches),
  supports: supports.map((q) => CSS.supports(q)),
  // `!important` and the like cannot stand here any more; a property Chrome does not know is refused too.
  valid: valid.map((q) => CSS.supports(...JSON.parse(q))),
});

/** Put the open questions to `page`, which stands at the reference's viewport. */
export async function askChrome(page) {
  const asked = Object.fromEntries(Object.entries(open).map(([kind, set]) => [kind, [...set]]));
  const answers = await page.evaluate(inPageAnswers, asked);
  for (const kind of Object.keys(asked)) asked[kind].forEach((q, i) => known[kind].set(q, answers[kind][i]));
  forgetQuestions();
}

/** Only for tests: give an answer without a browser. */
export const learn = (kind, question, value) => known[kind].set(question, value);
