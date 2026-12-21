// static/js/smbox-shell.js: links that leave the app go to POST /desktop/open-link, and the click's
// default is prevented so the WebView never starts loading the external page itself.
import { after, before, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';

import { window as globalWindow } from './dom.js';

const require = createRequire(import.meta.url);
const SHELL_SCRIPT = require.resolve('../../resources/static/js/smbox-shell.js');

after(() => globalWindow.happyDOM.close());

describe('external links', () => {
    let opened;

    before(() => {
        // The script adds one document listener, so it is loaded once for the whole file.
        globalThis.fetch = (path, init) => {
            opened.push({ path, url: JSON.parse(init.body).url });
            return Promise.resolve({ ok: true });
        };
        require(SHELL_SCRIPT);
    });

    beforeEach(() => {
        // A click that is not prevented makes happy-dom follow the link: undo it, so one failure
        // does not spill into the next test.
        globalWindow.happyDOM.setURL('http://127.0.0.1/');
        opened = [];
        document.body.innerHTML = `
            <article><a id="view" href="https://example.com/view">in a post</a></article>
            <div class="ProseMirror" contenteditable="true"><p><a id="editor" href="https://example.com/editor">in the editor</a></p></div>
            <a id="local" href="/posts">local</a>`;
    });

    function click(id, init = {}) {
        const event = new window.MouseEvent('click', { bubbles: true, cancelable: true, button: 0, ...init });
        document.getElementById(id).dispatchEvent(event);
        return event;
    }

    test('a link in a post opens externally and the window does not follow it', () => {
        assert.equal(click('view').defaultPrevented, true);
        assert.deepEqual(opened, [{ path: '/desktop/open-link', url: 'https://example.com/view' }]);
    });

    test('a plain click on a link in the editor opens externally and the window does not follow it', () => {
        assert.equal(click('editor').defaultPrevented, true,
            'the WebView would start loading the page itself, so the site is asked twice');
        assert.deepEqual(opened, [{ path: '/desktop/open-link', url: 'https://example.com/editor' }]);
    });

    test('Ctrl+click on a link in the editor opens externally once', () => {
        assert.equal(click('editor', { ctrlKey: true }).defaultPrevented, true);
        assert.deepEqual(opened, [{ path: '/desktop/open-link', url: 'https://example.com/editor' }]);
    });

    test('a link to the app itself is followed as usual', () => {
        assert.equal(click('local').defaultPrevented, false);
        assert.deepEqual(opened, []);
    });
});
