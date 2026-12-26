// DynamicValues.test.ts — wave-6 pins for verbatim var()/calc() pass-through.
//
// Wire shapes come straight from converter output for the tokens fixtures
// (fixtures/fidelity/tokens/*) and the v2 goldens
// (schema/conformance/fixtures/v2/{variables-basic,calc-mixed}.json):
//   Color / BackgroundColor      → { original: 'var(--x[, fb])' }
//   Width / Height               → { type:'expression', expr:'var(--x)' }
//   Padding* / Margin*           → { expr:'var(--x)' }
//   FontSize                     → { original:{ type:'expression', expr } }
//   border-radius via shorthand  → Generic { propertyName, rawValue }
import { describe, it, expect } from 'vitest';
import { extractColor, toCssColor } from '../../src/engine/core/types/ColorValue';
import { extractLength, toCssLength, isWholeVarExpression } from '../../src/engine/core/types/LengthValue';
import { extractTextColor } from '../../src/engine/color/ColorExtractor';
import { applyTextColor } from '../../src/engine/color/ColorApplier';
import { extractBackgroundColor } from '../../src/engine/color/BackgroundColorExtractor';
import { applyBackgroundColor } from '../../src/engine/color/BackgroundColorApplier';
import { buildStyles, buildVariables } from '../../src/core/renderer/StyleBuilder';

const p = (type: string, data: unknown) => ({ type, data });

describe('isWholeVarExpression', () => {
  it('accepts simple and nested whole-value var()', () => {
    expect(isWholeVarExpression('var(--size)')).toBe(true);
    expect(isWholeVarExpression('var(--a, var(--b, 4px))')).toBe(true);
    expect(isWholeVarExpression('var(--nope, #e67e22)')).toBe(true);
  });
  it('rejects partial expressions and non-var strings', () => {
    expect(isWholeVarExpression('var(--u) * 10')).toBe(false); // closes early
    expect(isWholeVarExpression('calc(var(--u) * 10)')).toBe(false);
    expect(isWholeVarExpression('10px')).toBe(false);
    expect(isWholeVarExpression('var(--broken')).toBe(false);  // unbalanced
  });
});

describe('ColorValue — var() references survive (classifyDynamic-null drop fixed)', () => {
  it('classifies {original: "var(--x)"} as dynamic var with verbatim raw', () => {
    const v = extractColor({ original: 'var(--tile-a)' });
    expect(v).toEqual({ kind: 'dynamic', dynamicKind: 'var', raw: 'var(--tile-a)' });
  });
  it('preserves custom-property name case exactly (css-variables-1 §2)', () => {
    const v = extractColor({ original: 'var(--Brand-Fg)' });
    expect(v.kind).toBe('dynamic');
    expect(toCssColor(v)).toBe('var(--Brand-Fg)'); // NOT lowercased
  });
  it('preserves fallbacks verbatim including nested var()', () => {
    expect(toCssColor(extractColor({ original: 'var(--nope, #e67e22)' })))
      .toBe('var(--nope, #e67e22)');
    expect(toCssColor(extractColor({ original: 'var(--top, var(--mid, #ffffff))' })))
      .toBe('var(--top, var(--mid, #ffffff))');
  });
  it('accepts a defensive bare var() string payload', () => {
    expect(extractColor('var(--x)').kind).toBe('dynamic');
  });
  it('still treats non-var strings without srgb as unknown', () => {
    expect(extractColor({ original: 'salmon' }).kind).toBe('unknown');
  });
});

describe('Color / BackgroundColor extract→apply — var() emitted verbatim', () => {
  it('color: var(--ink) flows through to the color declaration', () => {
    const cfg = extractTextColor([p('Color', { original: 'var(--ink)' })]);
    expect(applyTextColor(cfg)).toEqual({ color: 'var(--ink)' });
  });
  it('background-color: var(--nope, #e67e22) keeps its fallback', () => {
    const cfg = extractBackgroundColor([p('BackgroundColor', { original: 'var(--nope, #e67e22)' })]);
    expect(applyBackgroundColor(cfg)).toEqual({ backgroundColor: 'var(--nope, #e67e22)' });
  });
});

describe('LengthValue — verbatim var(), calc(), em and % emission', () => {
  it('whole-value var() emits BARE (no calc() wrapper)', () => {
    expect(toCssLength(extractLength({ expr: 'var(--size)' }))).toBe('var(--size)');
    expect(toCssLength(extractLength({ type: 'expression', expr: 'var(--size)' }))).toBe('var(--size)');
  });
  it('nested-fallback var() emits verbatim', () => {
    expect(toCssLength(extractLength({ expr: 'var(--a, var(--b, 4px))' })))
      .toBe('var(--a, var(--b, 4px))');
  });
  it('calc() round-trips byte-for-byte', () => {
    expect(toCssLength(extractLength({ type: 'expression', expr: 'calc(100% - 24px)' })))
      .toBe('calc(100% - 24px)');
    expect(toCssLength(extractLength({ expr: 'calc(2em + 4px)' }))).toBe('calc(2em + 4px)');
    // var() INSIDE calc keeps the calc wrapper — it is not whole-value.
    expect(toCssLength(extractLength({ expr: 'calc(var(--u) * 10)' })))
      .toBe('calc(var(--u) * 10)');
    // Nested calc — the outer wrapper is stripped+rebuilt, inner untouched.
    expect(toCssLength(extractLength({ expr: 'calc(calc(100% - 10px) / 2)' })))
      .toBe('calc(calc(100% - 10px) / 2)');
  });
  it('em and % relative lengths emit their unit verbatim', () => {
    expect(toCssLength(extractLength({ type: 'length', original: { v: 2, u: 'EM' } }))).toBe('2em');
    expect(toCssLength(extractLength({ type: 'percentage', value: 50 }))).toBe('50%');
  });
});

describe('buildStyles — end-to-end token-fixture shapes', () => {
  it('emits width/padding/background var() declarations verbatim', () => {
    const styles = buildStyles([
      p('Width', { type: 'expression', expr: 'var(--size)' }),
      p('PaddingTop', { expr: 'var(--pad)' }),
      p('BackgroundColor', { original: 'var(--tile-a)' }),
      p('FontSize', { original: { type: 'expression', expr: 'var(--type)' } }),
    ]);
    expect(styles.width).toBe('var(--size)');
    expect(styles.paddingTop).toBe('var(--pad)');
    expect(styles.backgroundColor).toBe('var(--tile-a)');
    expect(styles.fontSize).toBe('var(--type)');
  });
  it('passes dynamic Generic declarations through verbatim (border-radius: var())', () => {
    const styles = buildStyles([
      p('Generic', { propertyName: 'border-top-left-radius', rawValue: 'var(--pad)', _unmapped: true }),
      p('Generic', { propertyName: 'border-bottom-right-radius', rawValue: 'calc(var(--pad) * 2)', _unmapped: true }),
    ]);
    expect(styles.borderTopLeftRadius).toBe('var(--pad)');
    expect(styles.borderBottomRightRadius).toBe('calc(var(--pad) * 2)');
  });
  it('does NOT pass static Generic values through (honest gap, logged)', () => {
    const styles = buildStyles([
      p('Generic', { propertyName: 'border-top-left-radius', rawValue: 'squircle', _unmapped: true }),
    ]);
    expect(styles.borderTopLeftRadius).toBeUndefined();
  });
  // wave 57 L15 U6 — the short list in GenericStaticPassThrough.ts. The three
  // rows are the exact wire of the corpus tests named beside them.
  it('hands safe/unsafe alignment and the two error decoration lines to the browser', () => {
    const one = (propertyName: string, rawValue: string) =>
      buildStyles([p('Generic', { propertyName, rawValue, _unmapped: true })]) as Record<string, unknown>;
    // css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-003
    expect(one('align-self', 'safe end').alignSelf).toBe('safe end');
    expect(one('align-self', 'unsafe center').alignSelf).toBe('unsafe center');
    // css-text-decor/text-decoration-line-{grammar,spelling}-error-color-001
    expect(one('text-decoration-line', 'grammar-error').textDecorationLine).toBe('grammar-error');
    expect(one('text-decoration-line', 'spelling-error').textDecorationLine).toBe('spelling-error');
  });
  it('keeps every other static value of those and other properties out', () => {
    const one = (propertyName: string, rawValue: string) =>
      buildStyles([p('Generic', { propertyName, rawValue, _unmapped: true })]);
    // `display` is never on the list: `inline list-item` would add a browser
    // marker beside the one this runtime draws, `absolute` tests the drop.
    expect(one('display', 'inline list-item')).toEqual({});
    expect(one('display', 'absolute')).toEqual({});
    // A listed property with an unlisted value stays dropped too.
    expect(one('align-self', 'left')).toEqual({});
    expect(one('text-decoration-line', 'blink')).toEqual({});
    // A name that lives on Object.prototype is not a property.
    expect(one('constructor', 'safe end')).toEqual({});
  });
  // wave-39 lane A5 — css-values-5 §11 calc-size(). The `calc(` substring test
  // above cannot see it (the function name continues `calc-size(`), so it fell
  // into the static-drop branch and five depth-48 css-values cells captured an
  // empty page. It is unresolvable in the reader by construction (its operand
  // is an INTRINSIC size) and resolvable by the target (Chromium ships it), so
  // it belongs with var()/calc() and nowhere else.
  it('passes calc-size() through verbatim (css-values-5 §11)', () => {
    const styles = buildStyles([
      p('Generic', { propertyName: 'width', rawValue: 'calc-size(auto, size + 80px)', _unmapped: true }),
      p('Generic', { propertyName: 'min-width', rawValue: 'calc-size(auto, size - 50px)', _unmapped: true }),
      p('Generic', { propertyName: 'max-width', rawValue: 'calc-size(min-content, size * 1000)', _unmapped: true }),
    ]);
    // Verbatim: the value must NOT be re-wrapped — `calc(calc-size(...))` is
    // invalid CSS (calc-size() is not a calc-compatible operand).
    expect(styles.width).toBe('calc-size(auto, size + 80px)');
    expect(styles.minWidth).toBe('calc-size(auto, size - 50px)');
    expect(styles.maxWidth).toBe('calc-size(min-content, size * 1000)');
  });
  it('still drops a static intrinsic keyword — that gap belongs to the reader', () => {
    // `width: fit-content` is typed by the Kotlin parser as of wave-39 A5, so
    // it never reaches this envelope any more; if it ever does again, dropping
    // it here keeps the parser hole visible instead of masking it.
    const styles = buildStyles([
      p('Generic', { propertyName: 'width', rawValue: 'fit-content', _unmapped: true }),
    ]);
    expect(styles.width).toBeUndefined();
  });
});

describe('buildVariables — custom-property definitions → inline-style keys', () => {
  it('emits --name keys verbatim, case-sensitive, empty string legal', () => {
    expect(buildVariables({ '--tile-a': '#e74c3c', '--Brand-Fg': '#ffffff', '--empty': '' }))
      .toEqual({ '--tile-a': '#e74c3c', '--Brand-Fg': '#ffffff', '--empty': '' });
  });
  it('returns {} for undefined (omit-when-empty wire key)', () => {
    expect(buildVariables(undefined)).toEqual({});
  });
  it('drops the reserved bare -- name (css-variables-1 §2)', () => {
    expect(buildVariables({ '--': 'nope', '--ok': '1' })).toEqual({ '--ok': '1' });
  });
});
