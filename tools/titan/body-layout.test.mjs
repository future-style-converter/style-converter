// tools/titan/body-layout.test.mjs — a body that lays its content out holds it (wave 64).
// SEEN FAILING without body-layout.mjs: everything that expects a `t__body_cell` or a `t__html_box`.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { wrapBodyRuns } from './body-runs.mjs';
import { needsItsOwnBox, sharesALine } from './body-layout.mjs';

const read = (css, inside = '<nav>menu</nav><main>text</main>') => buildComponents(`<body>${inside}</body>`, parseCss(css), 't').components;
const cell = (css, inside) => read(css, inside).t__body_cell;

test('a flex or grid body holds the blocks of the page', () => {
  for (const display of ['flex', 'grid', 'inline-flex', 'inline-grid', 'inline-block']) {
    const c = read(`body { display: ${display}; gap: 8px; background: #eee }`);
    assert.deepEqual(Object.keys(c), ['t__body', 't__body_cell'], display);
    assert.deepEqual(Object.keys(c.t__body_cell.children), ['t__0', 't__1']);
    assert.equal(c.t__body_cell.properties.display, display);
    assert.equal(c.t__body_cell._role, undefined);
    // The colour of the page is painted by the canvas, once.
    assert.equal(c.t__body.properties.background, '#eee');
    assert.equal(c.t__body_cell.properties.background, undefined);
  }
});

test('a limited width or an automatic margin: the box is narrower than the page', () => {
  assert.equal(cell('body { max-width: 60ch; margin: 0 auto }').properties['max-width'], '60ch');
  assert.equal(cell('body { width: 80%; margin: auto }').properties.width, '80%');
  assert.equal(cell('body { width: 300px; margin-left: auto }').properties['margin-left'], 'auto');
  assert.ok(cell('body { margin: 5% }'));
  assert.ok(cell('body { padding: 0 calc(50% - 20px) }'));
});

test('what the canvases know stays one empty body-root beside the content', () => {
  for (const css of ['body { margin: 10px; padding: 1rem }', 'body { width: 300px }', 'body { margin: 0 auto }', 'body { max-width: none; min-width: 0 }',
    'html, body { width: 100%; margin: 0 }', 'body { max-width: 100% }', 'body { width: 300px; margin: 0 auto 0 0 }', 'body { display: block; min-height: 100vh }',
    'body { display: flow-root }', 'body { position: static; opacity: 1; transform: none; columns: auto }']) {
    assert.deepEqual(Object.keys(read(css)), ['t__body', 't__0', 't__1'], css);
  }
  // A box without a box holds nothing.
  assert.equal(cell('body { display: contents; max-width: 300px }'), undefined);
});

test('per cent heights of <html> and <body> count from the screen', () => {
  const height = (css, name = 'height') => cell(css)?.properties[name];
  assert.equal(height('html, body { height: 100% }'), '100vh');
  assert.equal(height('html { height: 100% } body { height: 50% }'), '50vh');
  assert.equal(height('html { height: 100% } body { min-height: 100%; display: flex }', 'min-height'), '100vh');
  assert.equal(height('body { height: 100vh }'), '100vh');
  // No canvas knows what this one counts from; a border does not help it.
  assert.equal(height('html { height: 100% } body { min-height: 100% }', 'min-height'), '100vh');
  assert.equal(height('html { height: 100% } body { min-height: 100%; border: 1px solid }', 'min-height'), '100vh');
  // <html> is as high as its content, and a height counted from that is automatic (CSS 2.1 §10.5).
  for (const word of ['fit-content', 'max-content', 'inherit']) {
    const body = cell(`html { height: ${word} } body { height: 100%; display: flex }`).properties;
    assert.deepEqual([body.height, body['min-height']], [undefined, '568px'], word);
  }
  assert.equal(height('body { height: 100%; display: flex }'), undefined);
  assert.equal(read('html, body { height: 100% }').t__body.properties.height, undefined);
});

test('an <html> that arranges the page is a box around the body', () => {
  const c = read('html { max-width: 70ch; margin: auto; padding: 3em 1em; width: 90%; background: #fafafa; color: #333 } body { margin: 0 }');
  assert.deepEqual(Object.keys(c), ['t__body', 't__html_box']);
  assert.equal(c.t__html_box.properties['max-width'], '70ch');
  assert.equal(c.t__html_box.properties.background, undefined);
  assert.equal(c.t__body.properties.background, '#fafafa');
  assert.equal(c.t__body.properties.padding, undefined);
  assert.deepEqual(Object.keys(c.t__html_box.children.t__body_cell.children), ['t__0', 't__1']);
});

test('words and bold words in a flex body are items side by side', () => {
  const inside = 'Bare <b>bold</b> more';
  const kids = Object.values(cell('body { display: flex }', inside).children);
  assert.deepEqual(kids.map((c) => c._text), ['Bare', 'bold', 'more']);
  // In a block body they are one text.
  assert.equal(Object.values(cell('body { max-width: 300px }', inside).children).length, 1);
});

test('words and a button in an inline-block or table body are one line', () => {
  for (const display of ['inline-block', 'table', 'list-item']) {
    const components = read(`body { display: ${display}; margin: auto }`, 'Cookies help. <button>Accept</button>');
    assert.equal(wrapBodyRuns({ components }), 1, display);
    const [line] = Object.values(components.t__body_cell.children);
    assert.equal(line._runs[0].text.trim(), 'Cookies help.');
  }
  // An element that comes behind a line break stands on its own line and does not keep the two apart.
  const components = read('body { display: inline-block }', 'Cookies help. <button>Accept</button><br><br><small>Read<br>more</small>');
  assert.equal(wrapBodyRuns({ components }), 1);
  assert.deepEqual(Object.values(components.t__body_cell.children).map((c) => c._tag), [undefined, 'small']);
});

test('generated text stands in the element it is generated by', () => {
  const pseudo = (c) => Object.fromEntries(Object.entries(c?._pseudo ?? {}).map(([k, v]) => [k, v.properties.content]));
  const c = read('body { display: flex } body::before { content: "a" } html::before { content: "b" }');
  assert.deepEqual(pseudo(c.t__html_box), { before: '"b"' });
  assert.deepEqual(pseudo(c.t__html_box.children.t__body_cell), { before: '"a"' });
  assert.equal(c.t__body._pseudo, undefined);
  // It needs the box, whatever else the body says: after the last block, and under the floats it clears.
  assert.deepEqual(pseudo(cell('body::after { content: "the end" }')), { after: '"the end"' });
  assert.deepEqual(pseudo(cell('body { border: 1px solid } body::after { content: ""; clear: both }')), { after: '""' });
  // Nothing is generated without `content`.
  for (const css of ['*::before { box-sizing: border-box } body { margin: 4px }', 'body::before { content: none } body { margin: 4px }']) assert.equal(cell(css), undefined, css);
});

test('a table body holds its cells', () => {
  const c = cell('body { display: table; width: 100%; margin: 0 }', '<div style="display:table-cell">a</div><div style="display:table-cell">b</div>');
  assert.equal(c.properties.width, '100%');
  assert.deepEqual(Object.keys(c.children), ['t__0', 't__1']);
});

test('the height of the screen, which the reference gives a body, is not for a table: its cells would stretch', () => {
  // CSS2/css21-errata/s-11-1-1b-006.html, shortened.
  const box = (css) => {
    const { components } = buildComponents('<body><div class=td></div></body>', parseCss(css), 'p');
    return Object.entries(components).find(([id]) => id.endsWith('__body_cell'))[1].properties;
  };
  const cell = ' .td { display: table-cell; width: 20px; height: 20px }';
  assert.equal(box(`body { display: table }${cell}`)['min-height'], undefined);
  assert.equal(box(`body { display: flex }${cell}`)['min-height'], '568px');
});

test('a margin of the body does not move the picture behind the page', () => {
  assert.ok(cell('body { margin: 25px; background: linear-gradient(red, blue) }'));
  assert.equal(read('body { margin: 25px; background: linear-gradient(red, blue) }').t__body.properties.margin, undefined);
  // It is as high as <html>.
  assert.equal(read('html { height: 100% } body { margin: 0; background: linear-gradient(red, blue) }').t__html_box.properties.height, '100vh');
  assert.equal(read('html { min-height: 100%; background: linear-gradient(red, blue) }').t__html_box.properties['min-height'], '100vh');
  // Written on <html>, it holds the margin of the body as well.
  assert.ok(cell('html { background: linear-gradient(red, blue) } body { margin: 20px }'));
  for (const css of ['body { margin: 25px; background: red }', 'body { margin: 0; background: linear-gradient(red, blue) }']) assert.equal(cell(css), undefined, css);
});

test('a line that does not stand at its start: boxes and links in the page need the box', () => {
  const link = '<p>text</p><a href="#">one</a>';
  assert.ok(cell('body { text-align: center }', link));
  assert.ok(cell('body { text-align: right }', '<div style="display:inline-block">one</div>'));
  for (const css of ['body { text-align: left }', 'body { text-align: justify }']) assert.equal(cell(css, link), undefined, css);
  assert.equal(cell('body { text-align: center }'), undefined);
  // A body that is a piece of a line itself goes where <html> puts the line.
  assert.ok(read('html { text-align: center } body { display: inline-block }').t__html_box);
});

test('inherited values reach the box', () => {
  const c = read('html { color: #123456; font-size: 20px } body { max-width: 300px }');
  assert.equal(c.t__body_cell.properties.color, '#123456');
  assert.equal(c.t__body_cell.properties['font-size'], '20px');
  // In a box for <html> only that one has them: 120% on both would be 144%.
  const both = read('html { font-size: 120%; max-width: 600px; margin: 0 auto } body { margin: 0 }').t__html_box;
  assert.equal(both.properties['font-size'], '120%');
  assert.equal(both.children.t__body_cell.properties['font-size'], undefined);
});

test('a width of <html> that is the screen needs no box', () => {
  for (const width of ['auto', '100%', 'initial']) assert.equal(read(`html { width: ${width} } body { display: flex }`).t__html_box, undefined, width);
  assert.equal(read('html, body { width: 100%; height: 100%; margin: 0 } body { display: flex }').t__html_box, undefined);
});

test('a width of <html> is not lost when <body> is a box', () => {
  const c = read('html { width: 300px; padding: 10px } body { max-width: 200px; margin: 0 auto }');
  assert.equal(c.t__html_box.properties.width, '300px');
  assert.ok(c.t__html_box.children.t__body_cell);
  // And alone it makes no box.
  assert.equal(read('html { width: 300px } body { margin: 0 }').t__html_box, undefined);
});

test('needsItsOwnBox: the far side of the line decides', () => {
  assert.equal(needsItsOwnBox({ width: '100px', 'margin-right': 'auto' }), false);
  assert.equal(needsItsOwnBox({ width: '100px', 'margin-right': 'auto' }, true), true);
  assert.equal(needsItsOwnBox({ margin: '1em' }), true);
  // A bordered body is a box already and reads its own em.
  assert.equal(needsItsOwnBox({ margin: '1em' }, false, true), false);
});

// Loose text has an id of its own; a <div> has no tag name either.
const comp = (tag, properties = {}) => [tag ? 't__0' : 't__text1', { ...(tag && tag !== 'div' ? { _tag: tag } : { _text: 'words' }), properties }];
const inlineBlock = { display: 'inline-block' };

test('two boxes side by side in the page are a line; one alone and blocks are none', () => {
  assert.equal(sharesALine([comp('p'), comp('a', inlineBlock), comp('a', inlineBlock)]), true);
  assert.equal(sharesALine([comp('button'), comp('button')]), true);
  assert.equal(sharesALine([comp('label'), comp('input')]), true);
  assert.equal(sharesALine([comp(null), comp('i', inlineBlock)]), true);
  assert.equal(sharesALine([comp('p'), comp('a', inlineBlock), comp('p')]), false);
  const hidden = comp('input'); hidden[1]._attrs = { type: 'hidden' };
  assert.equal(sharesALine([comp('button'), hidden]), false);
  assert.equal(sharesALine([comp('button', { display: 'block' }), comp('button', { display: 'block' })]), false);
  assert.equal(sharesALine([comp('button'), comp('div')]), false, 'a <div> is a block');
  assert.equal(sharesALine([comp('button', { margin: '10px 0' }), comp('div')]), true, 'the margin of a line does not merge');
  assert.equal(sharesALine([comp('button', { margin: '0 10px' }), comp('div')]), false, 'sideways there is nothing to merge');
  assert.equal(sharesALine([comp('button', { margin: '10px' })]), false, 'nothing else on the page');
  assert.equal(sharesALine([comp(null), comp('b')]), false, 'two texts are one text: body-runs.mjs');
});

test('a box out of the flow is on no line, and ends none', () => {
  assert.equal(sharesALine([comp('button'), comp('button', { position: 'absolute' })]), false);
  assert.equal(sharesALine([comp('button'), comp('div', { position: 'fixed' }), comp('button')]), true);
});

test('floats on both sides share a line; floats on one side stand as before', () => {
  assert.equal(sharesALine([comp('div', { float: 'left' }), comp('div', { float: 'right' })]), true);
  assert.equal(sharesALine([comp('div', { float: 'left' }), comp('div', { float: 'left' })]), false);
});

test('under rtl a block with a width needs the box around it', () => {
  const top = [comp('p'), comp('div', { width: '100px' })];
  assert.equal(sharesALine(top, true), true);
  assert.equal(sharesALine(top, false), false);
  assert.equal(sharesALine([comp('p')], true), false);
});

test('a page with such a line: <body> holds its blocks, whether or not a rule speaks of it', () => {
  const html = '<body><p>Choose</p><a class="b">Yes</a> <a class="b">No</a></body>';
  const css = '.b{display:inline-block;padding:8px}';
  const bare = buildComponents(html, parseCss(css), 't').components;
  assert.deepEqual(Object.keys(bare), ['t__body_cell']);
  assert.deepEqual(Object.keys(bare.t__body_cell.children), ['t__0', 't__1', 't__2']);
  // The scored references give every <body> these three.
  assert.deepEqual(bare.t__body_cell.properties, { display: 'flow-root', 'box-sizing': 'border-box', 'min-height': '568px' });
  const ruled = buildComponents(html, parseCss(`${css} body{margin:10px;background:#eee}`), 't').components;
  assert.deepEqual(Object.keys(ruled), ['t__body', 't__body_cell']);
  assert.equal(ruled.t__body.properties.background, '#eee');
  assert.equal(ruled.t__body_cell.properties.margin, '10px');
  assert.equal(ruled.t__body_cell.properties.background, undefined);
});
