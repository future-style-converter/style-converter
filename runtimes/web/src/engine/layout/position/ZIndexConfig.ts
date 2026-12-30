// ZIndexConfig.ts — CSS `z-index`.
// IR shape (see /tmp/layout_ir/z-index): { value:N, original:'auto' | {type:'integer',value:N} },
// or { original:{type:'expression',expr} } for `max(1, 2)`: the text goes to the browser.
// CSS accepts `auto` or an integer — both land in the same applier.
export interface ZIndexConfig { value?: number | string; }

export const Z_INDEX_PROPERTY_TYPE = 'ZIndex' as const;
