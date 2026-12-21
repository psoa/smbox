// The editor's link field: static/js/editor-page.js on a real editor in the shared happy-dom window.
// The JavaFX WebView leaves event.key empty; only keyCode is set.
import { after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';

import { window as globalWindow } from './dom.js';
import * as SmboxEditor from '../src/editor/index.js';

const require = createRequire(import.meta.url);
const PAGE_SCRIPT = require.resolve('../../resources/static/js/editor-page.js');

const ENTER = 13;
const ESCAPE = 27;

after(() => globalWindow.happyDOM.close());

describe('link field when only keyCode is set', () => {
    let editor;
    let popover;
    let input;
    let error;

    /** The add/edit form with "Some text" selected and the link popover open. */
    beforeEach(() => {
        document.body.innerHTML = `
            <form>
                <input type="text" id="subject" value="Title">
                <div data-editor hidden>
                    <div class="editor-toolbar"><button type="button" data-cmd="link"></button>
                        <span data-table-controls hidden></span></div>
                    <div data-link-popover hidden><input type="text" data-link-input><p data-link-error hidden></p></div>
                    <div data-editor-surface></div>
                    <p data-empty-error hidden></p>
                </div>
                <textarea id="content" name="content" required>Some text</textarea>
                <button type="submit">Save</button>
            </form>`;
        window.SmboxEditor = SmboxEditor;
        delete require.cache[PAGE_SCRIPT];
        require(PAGE_SCRIPT);
        editor = document.querySelector('.ProseMirror').editor;
        popover = document.querySelector('[data-link-popover]');
        input = document.querySelector('[data-link-input]');
        error = document.querySelector('[data-link-error]');
        editor.commands.selectAll();
        document.querySelector('[data-cmd=link]').click();
        assert.equal(popover.hidden, false, 'the popover is open');
    });

    function press(keyCode) {
        const event = new window.KeyboardEvent('keydown', { key: '', keyCode, bubbles: true, cancelable: true });
        input.dispatchEvent(event);
        return event;
    }

    // Enter's default action in a text field is to submit the form, so it must be prevented.
    test('Enter applies the link and does not submit the form', () => {
        input.value = 'https://example.com/';
        assert.equal(press(ENTER).defaultPrevented, true, 'Enter would submit the post form');
        assert.equal(editor.getMarkdown().trim(), '[Some text](https://example.com/)');
        assert.equal(popover.hidden, true);
    });

    test('Enter on a link that is not allowed shows the error and does not submit the form', () => {
        input.value = 'javascript:alert(1)';
        assert.equal(press(ENTER).defaultPrevented, true, 'Enter would submit the post form');
        assert.equal(error.hidden, false);
        assert.equal(popover.hidden, false);
        assert.equal(editor.getMarkdown().trim(), 'Some text');
    });

    test('Escape closes the popover and leaves the text alone', () => {
        input.value = 'https://example.com/';
        assert.equal(press(ESCAPE).defaultPrevented, true);
        assert.equal(popover.hidden, true);
        assert.equal(editor.getMarkdown().trim(), 'Some text');
    });
});
