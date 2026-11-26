// §2.7 alignment fixes (step 9): literal text, raw HTML, unsafe links, tables.
import { after, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, writeFileSync } from 'node:fs';

import { newElement, window } from './dom.js';
import { createEditor } from '../src/editor/index.js';
import { indentToNbsp } from '../src/editor/markdown.js';

after(() => window.happyDOM.close());

// Shared with the Java EditorEscapingCrossParserTest: the Markdown this editor writes for each
// literal text, which the server must read back as exactly that text.
// Regenerate with: UPDATE_FIXTURES=1 npm test
const FIXTURE_FILE = new URL('../../../test/resources/editor-fixtures/escaping.json', import.meta.url);

// Each fixture is one paragraph; its lines are joined by hard breaks.
const LITERALS = [
    ['1. not a list'],
    ['2) not a list either'],
    ['10. still not a list'],
    ['- not a bullet'],
    ['+ not a bullet'],
    ['* not a bullet'],
    ['# not a heading'],
    ['###### six hashes'],
    ['> not a quote'],
    ['  - indented dash'],
    ['    four spaces, not code'],
    ['\ttab at the start'],
    ['a ==not highlighted== word'],
    ['==starts with equals=='],
    ['x = 1 and y == 2'],
    ['pipe | in text'],
    ['| a | b |'],
    ['---'],
    ['***'],
    ['```not a fence'],
    ['~~~not a fence'],
    ['<b>not bold</b> & <i>tags</i>'],
    ['back\\slash and *stars* and _underscores_'],
    ['[not](a link)'],
    ['line one', '- dash after a hard break'],
    ['line one', '1. number after a hard break'],
    ['line one', '# hash after a hard break'],
    ['line one', '> quote after a hard break'],
    ['line one', '='],
    ['line one', '---'],
    ['line one', '+ plus'],
];

function paragraph(lines) {
    const content = [];
    lines.forEach((text, i) => {
        if (i > 0) {
            content.push({ type: 'hardBreak' });
        }
        content.push({ type: 'text', text });
    });
    return { type: 'doc', content: [{ type: 'paragraph', content }] };
}

describe('§2.7.1 literal text survives save, load, save', () => {
    const fixtures = [];

    for (const typed of LITERALS) {
        test(JSON.stringify(typed.join(' / ')), () => {
            // Accepted change: indentation at a line start comes back as U+00A0.
            const shown = typed.map((line) => line.replace(/^[ \t]+/, indentToNbsp));
            const editor = createEditor(newElement());
            editor.commands.setContent(paragraph(typed));
            const saved = editor.getMarkdown();
            editor.commands.setContent(saved, { contentType: 'markdown' });
            assert.deepEqual(editor.getJSON(), paragraph(shown), `reloaded from ${JSON.stringify(saved)}`);
            assert.equal(editor.getMarkdown(), saved);
            fixtures.push({ typed, markdown: saved, lines: shown });
            editor.destroy();
        });
    }

    test('the shared fixture file matches what the editor writes', () => {
        const current = JSON.stringify(fixtures, null, 2) + '\n';
        if (process.env.UPDATE_FIXTURES === '1') {
            writeFileSync(FIXTURE_FILE, current);
        }
        assert.equal(readFileSync(FIXTURE_FILE, 'utf8'), current,
            'escaping.json is stale: run UPDATE_FIXTURES=1 npm test in src/main/frontend');
    });

    test('marks still serialise normally next to escaped text', () => {
        const editor = createEditor(newElement(), { markdown: '- item with **bold** and ==hl==\n\n1. first' });
        const markdown = editor.getMarkdown();
        assert.ok(markdown.includes('- item with **bold** and ==hl=='), markdown);
        assert.ok(markdown.includes('1. first'), markdown);
        editor.destroy();
    });

    test('code keeps its characters unescaped', () => {
        const editor = createEditor(newElement(), { markdown: '`a == b | c`\n\n```\n# x = 1 | 2\n```' });
        const markdown = editor.getMarkdown();
        assert.ok(markdown.includes('`a == b | c`'), markdown);
        assert.ok(markdown.includes('# x = 1 | 2'), markdown);
        editor.destroy();
    });
});

describe('§2.7.4 raw HTML is literal text', () => {
    for (const markdown of ['Raw <b>html</b>', '<div>block</div>', 'a <script>alert(1)</script> b', '<i>x</i> **bold**']) {
        test(JSON.stringify(markdown), () => {
            const editor = createEditor(newElement(), { markdown });
            const json = JSON.stringify(editor.getJSON());
            assert.ok(!json.includes('"italic"'), json);
            assert.ok(editor.getText().includes('<'), editor.getText());
            assert.ok(!editor.getMarkdown().match(/<(b|div|script|i)\b/), editor.getMarkdown());
            editor.destroy();
        });
    }

    test('Markdown between inline tags is still parsed, as on the server', () => {
        const editor = createEditor(newElement(), { markdown: '<i>x</i> **bold**' });
        assert.ok(JSON.stringify(editor.getJSON()).includes('"bold"'));
        editor.destroy();
    });
});

describe('§2.7.5 unsafe links are dropped on load', () => {
    for (const href of ['javascript:alert(1)', 'JAVASCRIPT:alert(1)', 'file:///etc/passwd', '/delete/1',
        'data:text/html,x', 'vbscript:x']) {
        test(href, () => {
            const editor = createEditor(newElement(), { markdown: `[text](${href}) and [ok](https://example.com)` });
            const hrefs = [];
            editor.state.doc.descendants((node) => {
                node.marks.filter((mark) => mark.type.name === 'link').forEach((mark) => hrefs.push(mark.attrs.href));
            });
            assert.deepEqual(hrefs, ['https://example.com']);
            assert.equal(editor.getMarkdown(), 'text and [ok](https://example.com)');
            editor.destroy();
        });
    }
});

describe('tables', () => {
    const TABLE = '| H1 | H2 |\n| --- | --- |\n| a | b |\n| c | d |';
    const rowTypes = (editor) => editor.getJSON().content.find((n) => n.type === 'table')
        ?.content.map((row) => row.content.map((cell) => cell.type).join(','));
    const cellText = (editor, row) => editor.getJSON().content.find((n) => n.type === 'table')
        .content[row].content.map((cell) => cell.content[0].content?.[0]?.text ?? '');

    function placeCursor(editor, text) {
        let target = null;
        editor.state.doc.descendants((node, pos) => {
            if (target == null && node.isText && node.text === text) {
                target = pos + 1;
            }
        });
        editor.commands.setTextSelection(target);
    }

    test('§2.7.7 deleting the header row makes the next row the header', () => {
        const editor = createEditor(newElement(), { markdown: TABLE });
        placeCursor(editor, 'H1');
        assert.ok(editor.commands.deleteRow());
        assert.deepEqual(rowTypes(editor), ['tableHeader,tableHeader', 'tableCell,tableCell']);
        assert.deepEqual(cellText(editor, 0), ['a', 'b']);
        assert.match(editor.getMarkdown(), /\| a\s+\| b\s+\|\n\| -+ \| -+ \|\n\| c\s+\| d\s+\|/);
        editor.destroy();
    });

    test('§2.7.7 deleting the last row deletes the table', () => {
        const editor = createEditor(newElement(), { markdown: 'before\n\n| H |\n| --- |\n| a |\n\nafter' });
        placeCursor(editor, 'a');
        assert.ok(editor.commands.deleteRow());
        assert.deepEqual(rowTypes(editor), ['tableHeader']);
        placeCursor(editor, 'H');
        assert.ok(editor.commands.deleteRow());
        assert.equal(rowTypes(editor), undefined, 'table removed');
        assert.ok(editor.getText().includes('before') && editor.getText().includes('after'));
        editor.destroy();
    });

    test('there is no way to end up without a header row', () => {
        const editor = createEditor(newElement(), { markdown: TABLE });
        placeCursor(editor, 'H1');
        editor.commands.toggleHeaderRow();
        assert.deepEqual(rowTypes(editor)[0], 'tableHeader,tableHeader');
        editor.destroy();
    });

    test('§2.7.6 Shift+Enter and Mod+Enter do not insert a hard break in a cell', () => {
        const editor = createEditor(newElement(), { markdown: TABLE });
        placeCursor(editor, 'a');
        editor.commands.keyboardShortcut('Shift-Enter');
        editor.commands.keyboardShortcut('Mod-Enter');
        assert.ok(!JSON.stringify(editor.getJSON()).includes('hardBreak'));
        assert.ok(!editor.getMarkdown().includes('<br'));
        editor.destroy();
    });

    test('§2.7.6 a hard break that reaches a cell another way becomes a space', () => {
        const editor = createEditor(newElement(), { markdown: TABLE });
        placeCursor(editor, 'a');
        editor.commands.setHardBreak();
        editor.commands.insertContent([{ type: 'text', text: 'x' }, { type: 'hardBreak' }, { type: 'text', text: 'y' }]);
        assert.equal(editor.getJSON().content.filter((node) => node.type === 'table').length, 1);
        const json = JSON.stringify(editor.getJSON());
        assert.ok(!json.includes('hardBreak'), json);
        assert.ok(!editor.getMarkdown().includes('<br'), editor.getMarkdown());
        editor.destroy();
    });

    test('hard breaks still work outside tables', () => {
        const editor = createEditor(newElement(), { markdown: 'one' });
        editor.commands.focus('end');
        editor.commands.keyboardShortcut('Shift-Enter');
        editor.commands.insertContent('two');
        assert.ok(JSON.stringify(editor.getJSON()).includes('hardBreak'));
        editor.destroy();
    });
});
