// root-table-body.mjs — wave-58 lane L1 (U3): a document whose <html> is a table
// and whose <body> is its cell.
//
// WHY: the extractor folds <html> and <body> into one synthetic `body-root`. With
// `html { display: table; background: white } body { display: table-cell;
// background: black }` (CSS2/css21-errata/s-11-1-1b-005) one box cannot be both:
// the table's background won, the cell's black square was gone, and the box was
// told it is a cell with no table around it.
//
// The shape next to it already works: s-11-1-1b-006 has `display: table` on
// <body> and the cell as a child, and all three canvases lay a table body out
// (CanvasTableBody.ts, TableBodyForest). So this document gets that shape: the
// body-root stands for <html>, the table, and <body> becomes a component of its
// own right after it, holding the body's children.
//
// WHY NO WIDER: any other pair of displays is one block box inside another, and
// the merged component stands for both. This is the only document of the corpus
// with this pair.

const is = (v, re) => typeof v === 'string' && re.test(v.trim());

/**
 * @param {{scopes?: {html: Record<string,string>, body: Record<string,string>}}} root the propsForBodyRoot result
 * @returns {{table: Record<string,string>, cell: Record<string,string>} | null} the two bags, or null for every other page
 */
export function tableRootWithCellBody(root) {
  const { html, body } = root.scopes ?? {};
  if (!html || !body) return null;
  if (!is(html.display, /^(inline-)?table$/i) || !is(body.display, /^table-cell$/i)) return null;
  // Copies: the caller's root bag stays as the cascade built it.
  return { table: { ...html }, cell: { ...body } };
}
