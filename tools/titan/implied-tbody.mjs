// tools/titan/implied-tbody.mjs — the <tbody> the parser puts round rows that have none (wave 60).
//
// WHY. `<table><tr>…` has a <tbody> in the browser (HTML §13.2.6.4.9), and rules are matched there: `tbody tr`,
// `tbody tr:nth-child(even)`, `table > tr`. The reader's tree is the source, without it, so the stripes of an ordinary
// table were lost and a header row was counted among the rows of the body. The tree stays as it is: only the chain and
// the position a rule is matched against get the element. A page read as XML has none, so the caller says which it is.

const GROUPS = new Set(['thead', 'tbody', 'tfoot', 'caption', 'colgroup', 'col']);
const cache = new WeakMap();                      // position under a <table> → `{ pos, body }` as the browser has them

/** Where a child of a <table> stands once every run of rows is in a <tbody>: `pos`, and for a row the entry of its
 *  `body`. Null when nothing has to be put in. */
function placed(pos) {
  if (!pos?.siblings || typeof pos.sibIndex !== 'number') return null;
  if (cache.has(pos)) return cache.get(pos);
  const all = pos.siblings;
  const inGroup = all.map((s) => !GROUPS.has(s.tag));
  let result = null;
  if (inGroup.includes(true)) {
    const siblings = [];                          // the table's children as the browser has them
    const at = all.map((s, i) => {
      if (!inGroup[i]) siblings.push(s);
      else if (!inGroup[i - 1]) siblings.push({ tag: 'tbody', attrs: {} });
      return siblings.length - 1;
    });
    const numbers = (list, i) => {
      const same = (part) => part.filter((s) => s.tag === list[i].tag).length;
      return { siblings: list, sibIndex: i, domSibIndex: i, sibCount: list.length, sibTypeIndex: same(list.slice(0, i)), sibTypeCount: same(list) };
    };
    // The rest is read through to `pos`: the walker writes some of it (the text, the children) only later.
    const i = pos.sibIndex;
    if (inGroup[i]) {
      const rows = all.filter((_, k) => inGroup[k] && at[k] === at[i]);
      result = { pos: Object.assign(Object.create(pos), numbers(rows, rows.indexOf(all[i]))),
        body: { tag: 'tbody', attrs: {}, pos: { isRoot: false, isEmpty: false, ...numbers(siblings, at[i]) } } };
    } else result = { pos: Object.assign(Object.create(pos), numbers(siblings, at[i])) };
  }
  cache.set(pos, result);
  return result;
}

/** `{ chain, pos }` of an element as the browser's tree has them. The same objects when every row stands in a group. */
export function withImpliedBodies(tag, pos, chain) {
  if (!chain?.some((a) => a.tag === 'table')) return { chain, pos };
  const out = [];
  let above = null;
  const step = (entry) => {
    const found = above === 'table' ? placed(entry.pos) : null;
    above = entry.tag;
    if (found?.body) out.push(found.body);
    return found ? found.pos : entry.pos;
  };
  for (const a of chain) {
    const at = step(a);
    out.push(at === a.pos ? a : { ...a, pos: at });
  }
  const own = step({ tag, pos });
  return out.length === chain.length && own === pos && out.every((a, i) => a === chain[i]) ? { chain, pos } : { chain: out, pos: own };
}
