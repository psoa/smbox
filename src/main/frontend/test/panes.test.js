// List scroll position and main-pane keys (feature email-layout): static/js/panes.js.
// happy-dom does no layout, so clientHeight and getBoundingClientRect are stubbed.
import { after, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
import { Window } from 'happy-dom';

const require = createRequire(import.meta.url);
const { createListScroll, attachMainPaneKeys } = require('../../resources/static/js/panes.js');

const windows = [];
after(async () => {
    await Promise.all(windows.map((w) => w.happyDOM.close()));
});

const PANE_TOP = 100;
const PANE_HEIGHT = 300;
const ROW_HEIGHT = 50;

function memory() {
    const values = new Map();
    return { getItem: (k) => (values.has(k) ? values.get(k) : null), setItem: (k, v) => values.set(k, v) };
}

/** A page with 40 rows of 50 px in a 300 px list. `storage` is shared between pages of a test. */
function page({ key = '/posts', storage = memory(), current = null, visible = true, getStorage } = {}) {
    const win = new Window({ url: 'http://127.0.0.1/' });
    windows.push(win);
    const doc = win.document;
    doc.body.innerHTML = `
        <a href="#main-pane" data-skip-link>Skip</a><input id="field">
        <div id="list" data-list-scroll data-scroll-key="${key}"><div>${Array.from({ length: 40 }, (_, i) =>
            `<a href="/${i}" data-post-row="${i}"${i === current ? ' aria-current="true"' : ''}>Row ${i}</a>`).join('')}</div></div>
        <div id="main-pane" data-main-pane="true" tabindex="-1"></div>`;
    const list = doc.getElementById('list');
    const state = { visible };
    Object.defineProperty(list, 'clientHeight', { get: () => (state.visible ? PANE_HEIGHT : 0) });
    list.getBoundingClientRect = () => ({ top: PANE_TOP, bottom: PANE_TOP + PANE_HEIGHT });
    list.querySelectorAll('[data-post-row]').forEach((row, i) => {
        row.getBoundingClientRect = () => {
            const top = PANE_TOP + i * ROW_HEIGHT - list.scrollTop;
            return { top, bottom: top + ROW_HEIGHT };
        };
    });
    const scroll = createListScroll(doc, { getStorage: getStorage || (() => storage) });
    return {
        win, doc, list, storage, state, hold: scroll.hold, restore: scroll.restore,
        scrollTo(top) {
            list.scrollTop = top;
            list.dispatchEvent(new win.Event('scroll'));
        },
    };
}

describe('panes: list position', () => {
    test('the same filter restores the position', () => {
        const first = page();
        first.restore();
        first.scrollTo(420);
        const second = page({ storage: first.storage });
        second.restore();
        assert.equal(second.list.scrollTop, 420);
    });

    test('the position is held before the rows arrive, and the extra room is removed after them', () => {
        const first = page();
        first.scrollTo(420);
        const second = page({ storage: first.storage });
        const content = second.list.firstElementChild;
        second.hold();
        assert.equal(content.style.minHeight, `${420 + PANE_HEIGHT}px`);
        assert.equal(second.list.scrollTop, 420);
        second.restore();
        assert.equal(content.style.minHeight, '');
        assert.equal(second.list.scrollTop, 420);
    });

    test('nothing is held at the top, for another filter, or for a hidden list', () => {
        const first = page();
        first.scrollTo(420);
        for (const options of [{}, { storage: first.storage, key: '/posts?category=3' }, { storage: first.storage, visible: false }]) {
            const p = page(options);
            p.hold();
            assert.equal(p.list.firstElementChild.style.minHeight, '');
            assert.equal(p.list.scrollTop, 0);
        }
    });

    test('another filter starts at the top', () => {
        const first = page();
        first.scrollTo(420);
        const second = page({ storage: first.storage, key: '/posts?category=3' });
        second.restore();
        assert.equal(second.list.scrollTop, 0);
    });

    test('going back to an earlier filter starts at the top', () => {
        const first = page();
        first.scrollTo(420);
        page({ storage: first.storage, key: '/posts?category=3' }).restore();
        const third = page({ storage: first.storage });
        third.restore();
        assert.equal(third.list.scrollTop, 0);
    });

    test('a hidden list never saves', () => {
        const first = page();
        first.scrollTo(420);
        const hidden = page({ storage: first.storage, visible: false });
        hidden.restore();
        hidden.scrollTo(0);
        const back = page({ storage: first.storage });
        back.restore();
        assert.equal(back.list.scrollTop, 420);
    });

    test('a list that becomes visible is restored', () => {
        const first = page();
        first.scrollTo(420);
        const p = page({ storage: first.storage, visible: false });
        p.restore();
        assert.equal(p.list.scrollTop, 0);
        p.state.visible = true;
        p.win.dispatchEvent(new p.win.Event('resize'));
        assert.equal(p.list.scrollTop, 420);
        p.scrollTo(600);
        p.win.dispatchEvent(new p.win.Event('resize'));
        assert.equal(p.list.scrollTop, 600, 'a resize of a visible list changes nothing');
    });

    test('a current row below or above is scrolled just into view', () => {
        const below = page({ current: 20 });
        below.restore();
        assert.equal(below.list.scrollTop, 21 * ROW_HEIGHT - PANE_HEIGHT);

        const storage = memory();
        page({ storage }).scrollTo(900);
        const above = page({ storage, current: 4 });
        above.restore();
        assert.equal(above.list.scrollTop, 4 * ROW_HEIGHT);
    });

    test('a visible row does not move the list', () => {
        const storage = memory();
        page({ storage }).scrollTo(420);
        const p = page({ storage, current: 10 });
        p.restore();
        assert.equal(p.list.scrollTop, 420);
    });

    test('broken or missing storage starts at the top and still shows the open row', () => {
        const denied = page({ current: 20, getStorage: () => { throw new Error('denied'); } });
        denied.restore();
        denied.scrollTo(700);
        assert.equal(denied.list.scrollTop, 700);

        const storage = memory();
        storage.setItem('smbox.list', '{broken');
        const p = page({ storage });
        p.restore();
        assert.equal(p.list.scrollTop, 0);
    });

    test('a page without a list does nothing', () => {
        const p = page();
        p.list.remove();
        p.restore();
        p.win.dispatchEvent(new p.win.Event('resize'));
    });
});

describe('panes: keys', () => {
    // As in the WebView: key is empty and only keyCode is set.
    function key(p, keyCode, options = {}) {
        const target = p.doc.activeElement || p.doc.body;
        target.dispatchEvent(new p.win.KeyboardEvent('keydown', { key: '', keyCode, bubbles: true, cancelable: true, ...options }));
    }
    function focusedId(p) {
        return p.doc.activeElement ? p.doc.activeElement.id : '';
    }

    test('the first scroll key focuses the main pane', () => {
        for (const code of [32, 33, 34, 35, 36, 38, 40]) {
            const p = page();
            attachMainPaneKeys(p.doc);
            key(p, code);
            assert.equal(focusedId(p), 'main-pane', `keyCode ${code}`);
        }
    });

    test('other keys, modifiers and a focused field are left alone', () => {
        const p = page();
        attachMainPaneKeys(p.doc);
        for (const code of [9, 13, 37, 39, 65]) {
            key(p, code);
        }
        for (const modifier of ['ctrlKey', 'altKey', 'metaKey']) {
            key(p, 34, { [modifier]: true });
        }
        assert.notEqual(focusedId(p), 'main-pane');
        p.doc.getElementById('field').focus();
        key(p, 34);
        assert.equal(focusedId(p), 'field');
    });

    test('after a click the keys are left alone', () => {
        const p = page();
        attachMainPaneKeys(p.doc);
        p.list.dispatchEvent(new p.win.MouseEvent('mousedown', { bubbles: true }));
        key(p, 34);
        assert.notEqual(focusedId(p), 'main-pane');
    });

    test('the skip link focuses the main pane', () => {
        const p = page();
        attachMainPaneKeys(p.doc);
        const event = new p.win.MouseEvent('click', { bubbles: true, cancelable: true });
        p.doc.querySelector('[data-skip-link]').dispatchEvent(event);
        assert.equal(event.defaultPrevented, true);
        assert.equal(focusedId(p), 'main-pane');
    });
});
