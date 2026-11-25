import { after, describe, test } from 'node:test';
import assert from 'node:assert/strict';

import { newElement, window } from './dom.js';
import { createEditor, isAllowedUrl } from '../src/editor/index.js';

after(() => window.happyDOM.close());

// Every format the toolbar will offer (design §2.4).
const SAMPLE = [
    '## Heading two',
    '',
    '### Heading three',
    '',
    'Some **bold**, *italic*, ~~strike~~, `code`, ==highlight== and a [link](https://example.com).',
    '',
    '- bullet one',
    '- bullet two',
    '  - nested',
    '',
    '1. first',
    '2. second',
    '',
    '- [ ] open task',
    '- [x] done task',
    '',
    '| Name | Value |',
    '| --- | --- |',
    '| **bold cell** | ==hl== |',
    '',
    '> a quote',
    '',
    '```js',
    'const x = 1;',
    '```',
].join('\n');

function typesIn(json, found = new Set()) {
    found.add(json.type);
    for (const mark of json.marks ?? []) {
        found.add(mark.type);
    }
    for (const child of json.content ?? []) {
        typesIn(child, found);
    }
    return found;
}

describe('createEditor', () => {
    test('loads and serialises every format', () => {
        const editor = createEditor(newElement(), { markdown: SAMPLE });
        const types = typesIn(editor.getJSON());
        for (const type of ['heading', 'bold', 'italic', 'strike', 'code', 'highlight', 'link', 'bulletList',
            'orderedList', 'taskList', 'taskItem', 'table', 'tableHeader', 'tableCell', 'blockquote', 'codeBlock']) {
            assert.ok(types.has(type), `missing ${type}`);
        }
        const markdown = editor.getMarkdown();
        for (const fragment of ['## Heading two', '### Heading three', '**bold**', '*italic*', '~~strike~~', '`code`',
            '==highlight==', '[link](https://example.com)', '- [ ] open task', '- [x] done task',
            '> a quote', '```js']) {
            assert.ok(markdown.includes(fragment), `missing ${fragment} in:\n${markdown}`);
        }
        // The table serialiser pads cells to the column width.
        assert.match(markdown, /\| Name\s+\| Value\s+\|\n\| -+ \| -+ \|/, markdown);
        editor.destroy();
    });

    test('round-trips stably: save, load, save gives identical Markdown', () => {
        const editor = createEditor(newElement(), { markdown: SAMPLE });
        const first = editor.getMarkdown();
        editor.commands.setContent(first, { contentType: 'markdown' });
        const second = editor.getMarkdown();
        assert.equal(second, first);
        editor.destroy();
    });

    test('headings are limited to levels 2 and 3', () => {
        const editor = createEditor(newElement(), { markdown: '## Two' });
        assert.equal(editor.commands.setHeading({ level: 1 }), false);
        assert.equal(editor.commands.setHeading({ level: 3 }), true);
        editor.destroy();
    });
});

describe('tables', () => {
    function firstRowCellTypes(editor) {
        const table = editor.getJSON().content.find((node) => node.type === 'table');
        return table.content[0].content.map((cell) => cell.type);
    }

    test('an inserted table always has a header row, even if asked not to', () => {
        for (const withHeaderRow of [undefined, false, true]) {
            const editor = createEditor(newElement());
            editor.commands.focus();
            assert.ok(editor.commands.insertTable({ rows: 2, cols: 3, withHeaderRow }));
            assert.deepEqual(firstRowCellTypes(editor), ['tableHeader', 'tableHeader', 'tableHeader']);
            assert.match(editor.getMarkdown(), /\|\s*-+\s*\|/, 'serialised as a GFM table with a header separator');
            editor.destroy();
        }
    });

    test('a loaded Markdown table keeps its header row', () => {
        const editor = createEditor(newElement(), { markdown: '| A | B |\n| --- | --- |\n| 1 | 2 |' });
        assert.deepEqual(firstRowCellTypes(editor), ['tableHeader', 'tableHeader']);
        editor.destroy();
    });
});

describe('links', () => {
    test('the allow-list accepts only http(s) with a host and mailto', () => {
        for (const url of ['https://example.com', 'HTTP://example.com/x', 'mailto:me@example.com', ' https://e.com ']) {
            assert.ok(isAllowedUrl(url), url);
        }
        for (const url of ['javascript:alert(1)', 'JaVaScRiPt:alert(1)', 'file:///etc/passwd', 'data:text/html,x',
            '/delete/1', '//evil.example', 'http:///nohost', 'mailto:', 'ftp://x', '', null]) {
            assert.equal(isAllowedUrl(url), false, String(url));
        }
    });

    test('a javascript: link is refused by the link extension', () => {
        const editor = createEditor(newElement(), { markdown: 'click here' });
        editor.commands.selectAll();
        assert.equal(editor.commands.setLink({ href: 'javascript:alert(1)' }), false);
        assert.equal(editor.isActive('link'), false);
        assert.ok(!editor.getMarkdown().includes('javascript:'));

        assert.ok(editor.commands.setLink({ href: 'https://example.com' }));
        assert.ok(editor.getMarkdown().includes('[click here](https://example.com)'));
        editor.destroy();
    });

    test('a javascript: link in pasted or loaded HTML is dropped', () => {
        const editor = createEditor(newElement());
        editor.commands.setContent('<p><a href="javascript:alert(1)">x</a></p>');
        assert.equal(typesIn(editor.getJSON()).has('link'), false);
        editor.destroy();
    });
});

// TipTap's encoding of empty paragraphs (design §2.7.3), measured with this exact version.
// The server's MarkdownService must count empty paragraphs the same way; pinned here so a
// TipTap upgrade that changes the encoding is noticed.
describe('empty paragraph encoding (§2.7.3)', () => {
    const p = (text) => (text ? { type: 'paragraph', content: [{ type: 'text', text }] } : { type: 'paragraph' });
    const cell = (type, text) => ({ type, content: [p(text)] });
    const table = { type: 'table', content: [
        { type: 'tableRow', content: [cell('tableHeader', 'A')] },
        { type: 'tableRow', content: [cell('tableCell', '1')] }] };
    const emptyCount = (editor) => editor.getJSON().content.filter((b) => b.type === 'paragraph' && !b.content).length;

    const WRITTEN = [
        ['no empty paragraph', [p('A'), p('B')], 'A\n\nB'],
        ['one empty paragraph', [p('A'), p(), p('B')], 'A\n\n\n\nB'],
        ['two empty paragraphs', [p('A'), p(), p(), p('B')], 'A\n\n\n\n&nbsp;\n\nB'],
        ['three empty paragraphs', [p('A'), p(), p(), p(), p('B')], 'A\n\n\n\n&nbsp;\n\n&nbsp;\n\nB'],
        ['a table then a paragraph (two blank lines, no empty paragraph)', [table, p('B')],
            '\n| A   |\n| --- |\n| 1   |\n\n\nB'],
        ['a table, one empty paragraph, a paragraph', [table, p(), p('B')],
            '\n| A   |\n| --- |\n| 1   |\n\n\n\n\nB'],
    ];
    for (const [name, content, expected] of WRITTEN) {
        test(`writes ${name}`, () => {
            const editor = createEditor(newElement());
            editor.commands.setContent({ type: 'doc', content });
            const markdown = editor.getMarkdown();
            assert.equal(markdown, expected);
            const before = emptyCount(editor);
            editor.commands.setContent(markdown, { contentType: 'markdown' });
            assert.equal(emptyCount(editor), before, 'same number of empty paragraphs after reload');
            editor.destroy();
        });
    }

    // Loading: k blank lines between paragraphs give floor((k - 1) / 2) empty paragraphs.
    const LOADED = [['A\n\nB', 0], ['A\n\n\nB', 0], ['A\n\n\n\nB', 1], ['A\n\n\n\n\nB', 1], ['A\n\n\n\n\n\nB', 2],
        ['A\n\n\n\n&nbsp;\n\nB', 2], ['A\n\n \n\nB', 1]];
    for (const [markdown, expected] of LOADED) {
        test(`loads ${JSON.stringify(markdown)} with ${expected} empty paragraph(s)`, () => {
            const editor = createEditor(newElement(), { markdown });
            assert.equal(emptyCount(editor), expected);
            editor.destroy();
        });
    }
});

// Known gaps from the spike (design §2.7), fixed in step 9. `todo` tests run and report but don't
// fail the suite: literal text must survive save -> load -> save unchanged.
describe('§2.7 known gaps (step 9)', () => {
    const LITERAL_PARAGRAPHS = [
        '1. not a list',
        '2) not a list either',
        '- not a bullet',
        '+ not a bullet',
        '* not a bullet',
        '# not a heading',
        '> not a quote',
        'a ==not highlighted== word',
        'pipe | in text',
    ];

    function paragraphDoc(...paragraphs) {
        return {
            type: 'doc',
            content: paragraphs.map((text) => ({ type: 'paragraph', content: [{ type: 'text', text }] })),
        };
    }

    for (const text of LITERAL_PARAGRAPHS) {
        test(`§2.7.1 literal "${text}" stays a plain paragraph`, { todo: 'step 9: extend text escaping' }, () => {
            const editor = createEditor(newElement());
            editor.commands.setContent(paragraphDoc(text));
            const saved = editor.getMarkdown();
            editor.commands.setContent(saved, { contentType: 'markdown' });
            assert.deepEqual(editor.getJSON(), paragraphDoc(text));
            assert.equal(editor.getMarkdown(), saved);
            editor.destroy();
        });
    }

    test('§2.7.1 literal "- x" after a hard break stays text', { todo: 'step 9: extend text escaping' }, () => {
        const editor = createEditor(newElement());
        editor.commands.setContent({
            type: 'doc',
            content: [{ type: 'paragraph', content: [
                { type: 'text', text: 'line one' }, { type: 'hardBreak' }, { type: 'text', text: '- dash' }] }],
        });
        const saved = editor.getMarkdown();
        editor.commands.setContent(saved, { contentType: 'markdown' });
        assert.equal(editor.getJSON().content.length, 1);
        assert.equal(editor.getJSON().content[0].type, 'paragraph');
        editor.destroy();
    });

    test('§2.7.4 raw HTML in Markdown loads as literal text', { todo: 'step 9: HTML tokens as text' }, () => {
        const editor = createEditor(newElement(), { markdown: 'Raw <b>html</b>' });
        assert.equal(typesIn(editor.getJSON()).has('bold'), false);
        assert.ok(editor.getMarkdown().includes('<b>html</b>') || editor.getMarkdown().includes('\\<b\\>'));
        editor.destroy();
    });

    test('§2.7.5 a javascript: link in loaded Markdown is dropped', { todo: 'step 9: drop unsafe link marks on load' }, () => {
        const editor = createEditor(newElement(), { markdown: '[bad](javascript:alert(1))' });
        assert.ok(!editor.getMarkdown().includes('javascript:'));
        editor.destroy();
    });
});
