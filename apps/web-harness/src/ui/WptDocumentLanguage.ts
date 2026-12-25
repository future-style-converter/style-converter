// WptDocumentLanguage.ts — wave-56 L7-U3: a WPT page without a `lang` has no
// language.
//
// index.html says `<html lang="en">` for the gallery. In WPT capture every
// component without `meta.lang` therefore inherited English, although the
// reference page (and the test) declared none. css-text-3 §6.1 makes
// `hyphens: auto` depend on a known language, so css-text/hyphens/
// hyphens-auto-001 hyphenated every word. Components that carry `meta.lang`
// set their own attribute and are unaffected.
//
// The attribute is REMOVED, not emptied. `lang=""` is an explicit "unknown"
// (HTML §3.2.6.2), which Chrome does not treat like a page that says nothing:
// under it a `<q>`'s generated quotes are shaped apart from its text and lose
// their kerning (Inter 16px `<q>abc</q>`: 42.02px, against 41.63px without
// the attribute). The test pages have no attribute, so neither may we.

/** The slice of an element this needs — the document element in the app. */
export interface LangRoot {
  getAttribute(name: string): string | null;
  setAttribute(name: string, value: string): void;
  removeAttribute(name: string): void;
}

/** Take [root]'s language away; returns the undo (effect cleanup). */
export function clearDocumentLanguage(root: LangRoot): () => void {
  // Remember the gallery's own value so leaving WPT mode restores it.
  const before = root.getAttribute('lang');
  root.removeAttribute('lang');
  return () => {
    // No attribute before → nothing to put back.
    if (before !== null) root.setAttribute('lang', before);
  };
}
