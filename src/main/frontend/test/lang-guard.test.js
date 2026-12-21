// Language-switch guard and in-page dialog (design step 10): static/js/lang-guard.js,
// static/js/dialog.js and the window.smboxDirty() check registered by static/js/editor-page.js.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { Window } from 'happy-dom';

import { window as globalWindow } from './dom.js';
import * as SmboxEditor from '../src/editor/index.js';

const require = createRequire(import.meta.url);
const STATIC = '../../resources/static/js/';
const { createDialog, attachConfirmLinks, registry } = require(`${STATIC}dialog.js`);
const { attachLangGuard } = require(`${STATIC}lang-guard.js`);

const windows = [];
after(async () => {
    await Promise.all(windows.map((w) => w.happyDOM.close()));
    await globalWindow.happyDOM.close();
});

const DIALOG = (id) => `
    <div class="smbox-dialog" id="${id}" data-dialog hidden>
        <div class="dialog-backdrop" data-dialog-cancel></div>
        <div class="dialog-panel" role="dialog" aria-modal="true" tabindex="-1">
            <h2>Switch language?</h2><p>Unsaved changes will be lost.</p>
            <button type="button" class="dialog-cancel" data-dialog-cancel>Stay</button>
            <button type="button" class="dialog-confirm" data-dialog-confirm>Switch anyway</button>
        </div>
    </div>`;

/** A fresh page with the switcher and the dialog; returns helpers and the navigation log. */
function page({ lang = 'en', dirty, enHref = '/posts?lang=en', ptHref = '/posts?lang=pt', deleteHref = '/delete/5' } = {}) {
    const win = new Window({ url: 'http://127.0.0.1/add' });
    windows.push(win);
    const doc = win.document;
    doc.documentElement.setAttribute('lang', lang);
    doc.body.innerHTML = `
        <a id="en" href="${enHref}" data-lang-switch="en">EN</a>
        <a id="pt" href="${ptHref}" data-lang-switch="pt">PT</a>
        <a id="delete" href="${deleteHref}" data-confirm-dialog="delete-dialog">Delete</a>
        ${DIALOG('lang-switch-dialog')}${DIALOG('delete-dialog')}`;
    if (dirty !== undefined) {
        win.smboxDirty = typeof dirty === 'function' ? dirty : () => dirty;
    }
    const navigations = [];
    const dialogs = registry(doc);
    const navigate = (href) => navigations.push(href);
    attachLangGuard(doc, { win, dialogs, navigate });
    attachConfirmLinks(doc, { dialogs, navigate });

    function click(target) {
        const event = new win.MouseEvent('click', { bubbles: true, cancelable: true, button: 0 });
        (typeof target === 'string' ? doc.querySelector(target) : target).dispatchEvent(event);
        return event;
    }
    function key(name, options = {}) {
        const event = new win.KeyboardEvent('keydown', { key: name, bubbles: true, cancelable: true, ...options });
        doc.activeElement.dispatchEvent(event);
        return event;
    }
    const dialog = doc.getElementById('lang-switch-dialog');
    return { win, doc, click, key, dialog, navigations, settle: () => new Promise((r) => setTimeout(r, 0)) };
}

describe('lang-guard: switcher clicks', () => {
    test('a clean page (or one without smboxDirty) navigates as usual', () => {
        for (const dirty of [undefined, false]) {
            const p = page({ dirty });
            const event = p.click('#pt');
            assert.equal(event.defaultPrevented, false, 'default navigation is kept');
            assert.equal(p.dialog.hidden, true);
        }
    });

    test('the language already active does nothing', () => {
        const p = page({ lang: 'en', dirty: true });
        const event = p.click('#en');
        assert.equal(event.defaultPrevented, true);
        assert.equal(p.dialog.hidden, true, 'no dialog even when dirty');
        assert.deepEqual(p.navigations, []);
    });

    test('a dirty page shows the dialog instead of navigating', () => {
        const p = page({ dirty: true });
        const event = p.click('#pt');
        assert.equal(event.defaultPrevented, true);
        assert.equal(p.dialog.hidden, false);
        assert.deepEqual(p.navigations, []);
    });

    test('Stay closes the dialog and stays', async () => {
        const p = page({ dirty: true });
        p.click('#pt');
        p.click(p.dialog.querySelector('.dialog-cancel'));
        await p.settle();
        assert.equal(p.dialog.hidden, true);
        assert.deepEqual(p.navigations, []);
    });

    test('Switch anyway follows the link', async () => {
        const p = page({ dirty: true });
        p.click('#pt');
        p.click(p.dialog.querySelector('.dialog-confirm'));
        await p.settle();
        assert.equal(p.dialog.hidden, true);
        assert.deepEqual(p.navigations, ['http://127.0.0.1/posts?lang=pt']);
    });

    // The switcher keeps the current page and the list filter (feature keep-list-filter).
    const FILTERED_PT = '/edit/7?search=R%26D%20100%25%20%231&category=3&lang=pt';

    test('Switch anyway follows a filtered href exactly', async () => {
        const p = page({ dirty: true, ptHref: FILTERED_PT });
        p.click('#pt');
        assert.equal(p.dialog.hidden, false);
        p.click(p.dialog.querySelector('.dialog-confirm'));
        await p.settle();
        assert.deepEqual(p.navigations, [`http://127.0.0.1${FILTERED_PT}`]);
    });

    test('a clean page follows a filtered href without the dialog', () => {
        const p = page({ dirty: false, ptHref: FILTERED_PT });
        const event = p.click('#pt');
        assert.equal(event.defaultPrevented, false, 'default navigation is kept');
        assert.equal(p.dialog.hidden, true);
        assert.equal(p.doc.getElementById('pt').href, `http://127.0.0.1${FILTERED_PT}`);
    });

    test('Escape means Stay, and so does a click on the backdrop', async () => {
        const p = page({ dirty: true });
        p.click('#pt');
        assert.equal(p.key('Escape').defaultPrevented, true);
        await p.settle();
        assert.equal(p.dialog.hidden, true);
        p.click('#pt');
        p.click(p.dialog.querySelector('.dialog-backdrop'));
        await p.settle();
        assert.equal(p.dialog.hidden, true);
        assert.deepEqual(p.navigations, []);
    });

    test('a throwing smboxDirty does not trap the user', () => {
        const p = page({ dirty: () => { throw new Error('broken'); } });
        assert.equal(p.click('#pt').defaultPrevented, false);
    });
});

describe('dialog: focus', () => {
    test('focus moves to Stay, Tab stays inside, and focus returns on close', async () => {
        const p = page({ dirty: true });
        const trigger = p.doc.getElementById('pt');
        trigger.focus();
        p.click(trigger);
        const stay = p.dialog.querySelector('.dialog-cancel');
        const anyway = p.dialog.querySelector('.dialog-confirm');
        assert.equal(p.doc.activeElement, stay);

        assert.equal(p.key('Tab').defaultPrevented, false, 'Stay -> Switch anyway is a normal tab');
        anyway.focus();
        assert.equal(p.key('Tab').defaultPrevented, true);
        assert.equal(p.doc.activeElement, stay, 'Tab from the last button wraps to the first');
        assert.equal(p.key('Tab', { shiftKey: true }).defaultPrevented, true);
        assert.equal(p.doc.activeElement, anyway, 'Shift+Tab from the first wraps to the last');

        p.key('Escape');
        await p.settle();
        assert.equal(p.doc.activeElement, trigger);
    });

    // The JavaFX WebView leaves event.key and event.code empty; only keyCode is set.
    test('Escape closes the dialog when only keyCode is set', async () => {
        const p = page({ dirty: true });
        p.click('#pt');
        assert.equal(p.key('', { keyCode: 27 }).defaultPrevented, true);
        await p.settle();
        assert.equal(p.dialog.hidden, true);
        assert.deepEqual(p.navigations, []);
    });

    test('Tab stays inside when only keyCode is set', () => {
        const p = page({ dirty: true });
        p.click('#pt');
        const stay = p.dialog.querySelector('.dialog-cancel');
        const anyway = p.dialog.querySelector('.dialog-confirm');
        anyway.focus();
        assert.equal(p.key('', { keyCode: 9 }).defaultPrevented, true);
        assert.equal(p.doc.activeElement, stay, 'Tab from the last button wraps to the first');
        assert.equal(p.key('', { keyCode: 9, shiftKey: true }).defaultPrevented, true);
        assert.equal(p.doc.activeElement, anyway, 'Shift+Tab from the first wraps to the last');
    });

    test('opening twice returns the same pending answer', async () => {
        const p = page();
        const dialog = createDialog(p.dialog);
        const first = dialog.open();
        assert.equal(dialog.open(), first);
        p.click(p.dialog.querySelector('.dialog-confirm'));
        assert.equal(await first, true);
        assert.equal(dialog.isOpen(), false);
    });
});

describe('delete links use the dialog', () => {
    test('Cancel stays, Delete follows the link', async () => {
        const p = page();
        const del = p.doc.getElementById('delete-dialog');
        assert.equal(p.click('#delete').defaultPrevented, true);
        assert.equal(del.hidden, false);
        p.click(del.querySelector('.dialog-cancel'));
        await p.settle();
        assert.deepEqual(p.navigations, []);

        p.click('#delete');
        p.click(del.querySelector('.dialog-confirm'));
        await p.settle();
        assert.deepEqual(p.navigations, ['http://127.0.0.1/delete/5']);
    });

    // A post page opened from a filtered list (feature keep-list-filter).
    const FILTERED_DELETE = '/delete/5?search=R%26D%20100%25%20%231&category=3';

    test('a filtered delete link: Delete follows the exact href', async () => {
        const p = page({ deleteHref: FILTERED_DELETE });
        const del = p.doc.getElementById('delete-dialog');
        p.click('#delete');
        p.click(del.querySelector('.dialog-confirm'));
        await p.settle();
        assert.deepEqual(p.navigations, [`http://127.0.0.1${FILTERED_DELETE}`]);
    });

    test('a filtered delete link: Cancel stays', async () => {
        const p = page({ deleteHref: FILTERED_DELETE });
        const del = p.doc.getElementById('delete-dialog');
        assert.equal(p.click('#delete').defaultPrevented, true);
        p.click(del.querySelector('.dialog-cancel'));
        await p.settle();
        assert.equal(del.hidden, true);
        assert.deepEqual(p.navigations, []);
    });
});

// editor-page.js on a real editor (the bundle's createEditor) in the shared happy-dom window.
describe('editor-page: smboxDirty', () => {
    const PAGE_SCRIPT = require.resolve(`${STATIC}editor-page.js`);

    // Markdown as the server's PlainTextToMarkdown writes it for a legacy post: the editor
    // serialises it differently (hard breaks as two spaces, its own escaping).
    const CONVERTED_LEGACY = 'Ideas\\: \\- buy \\*paint\\*\\\n  \\# not a heading\\\n1\\. Total\n\n\n\n'
        + 'Second paragraph \\<b\\>x\\</b\\> \\=\\=no\\=\\=';

    function editPage({ content = '', subject = 'Title', withEditor = true, fieldError = false } = {}) {
        document.body.innerHTML = `
            <form>
                <input type="date" id="date" value="2026-11-26">
                <input type="text" id="subject">
                <input type="checkbox" name="categoryIds" value="1">
                <div data-editor hidden>
                    <div class="editor-toolbar"><button type="button" data-cmd="bold"></button>
                        <span data-table-controls hidden></span></div>
                    <div data-link-popover hidden><input data-link-input><p data-link-error hidden></p></div>
                    <div data-editor-surface></div>
                    <p data-empty-error hidden></p>
                </div>
                <textarea id="content" name="content" required></textarea>
                ${fieldError ? '<p data-field-error>Please write something</p>' : ''}
            </form>`;
        document.getElementById('subject').value = subject;
        document.getElementById('content').value = content;
        delete window.smboxDirty;
        window.SmboxEditor = withEditor ? SmboxEditor : undefined;
        delete require.cache[PAGE_SCRIPT];
        require(PAGE_SCRIPT);
        return {
            form: document.querySelector('form'),
            subject: document.getElementById('subject'),
            date: document.getElementById('date'),
            category: document.querySelector('[name=categoryIds]'),
            textarea: document.getElementById('content'),
            editor: () => document.querySelector('.ProseMirror')?.editor,
        };
    }

    beforeEach(() => {
        document.body.innerHTML = '';
    });

    test('an untouched converted legacy post is not dirty (baseline taken after loading)', () => {
        const p = editPage({ content: CONVERTED_LEGACY });
        assert.notEqual(p.editor().getMarkdown(), CONVERTED_LEGACY, 'the serializer normalises the loaded text');
        assert.equal(typeof window.smboxDirty, 'function');
        assert.equal(window.smboxDirty(), false);
    });

    test('a changed title is dirty, and changing it back is clean again', () => {
        const p = editPage({ content: 'Some **text**' });
        p.subject.value = 'Other title';
        assert.equal(window.smboxDirty(), true);
        p.subject.value = 'Title';
        assert.equal(window.smboxDirty(), false);
    });

    test('changed content is dirty', () => {
        const p = editPage({ content: 'Some **text**' });
        const editor = p.editor();
        assert.ok(editor, 'editor mounted');
        editor.commands.insertContentAt(editor.state.doc.content.size - 1, ' more');
        assert.equal(window.smboxDirty(), true);
    });

    test('only date or categories changed: not dirty', () => {
        const p = editPage({ content: 'Some text' });
        p.date.value = '2020-01-01';
        p.category.checked = true;
        assert.equal(window.smboxDirty(), false);
    });

    test('Stay keeps the content: nothing is reset by the check', () => {
        const p = editPage({ content: 'Some text' });
        const editor = p.editor();
        editor.commands.insertContentAt(editor.state.doc.content.size - 1, ' typed');
        const before = editor.getMarkdown();
        window.smboxDirty();
        window.smboxDirty();
        assert.equal(editor.getMarkdown(), before);
        assert.ok(before.includes('typed'));
    });

    test('after a successful submit navigation is no longer blocked', () => {
        const p = editPage({ content: 'Some text' });
        p.subject.value = 'Changed';
        p.form.dispatchEvent(new window.Event('submit', { cancelable: true }));
        assert.equal(window.smboxDirty(), false);
    });

    test('a blocked (empty) submit keeps the guard', () => {
        const p = editPage({ content: 'Some text' });
        p.editor().commands.clearContent();
        const submit = new window.Event('submit', { cancelable: true });
        p.form.dispatchEvent(submit);
        assert.equal(submit.defaultPrevented, true);
        assert.equal(window.smboxDirty(), true);
    });

    test('without the editor the textarea is compared instead', () => {
        const p = editPage({ content: 'plain', withEditor: false });
        assert.equal(window.smboxDirty(), false);
        p.textarea.value = 'plain and more';
        assert.equal(window.smboxDirty(), true);
    });

    test('a page re-rendered after a validation error starts dirty', () => {
        editPage({ content: 'typed but not saved', fieldError: true });
        assert.equal(window.smboxDirty(), true);
    });
});
