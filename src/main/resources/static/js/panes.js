// Panes of the three-pane layout: the list keeps its scroll position across page loads, and the
// first scroll key goes to the main pane without a click. Loaded in <head> without defer, because
// post-list.html calls SmboxPanes.holdList() before the rows and restoreList() right after them.
(function () {
    'use strict';

    const STORAGE_KEY = 'smbox.list';

    // One stored entry, {key, top}: the position counts only for the filter it was saved with, so
    // a list always starts at the top after a filter change, also when going back to an old filter.
    function createListScroll(doc, { getStorage }) {
        const win = doc.defaultView;
        let visible = false;

        function list() {
            return doc.querySelector('[data-list-scroll]');
        }

        // Without storage (or with a broken entry) the list starts at the top.
        function read(key) {
            try {
                const entry = JSON.parse(getStorage().getItem(STORAGE_KEY));
                return entry && entry.key === key && Number.isFinite(entry.top) ? entry.top : 0;
            } catch (error) {
                return 0;
            }
        }

        function write(key, top) {
            try {
                getStorage().setItem(STORAGE_KEY, JSON.stringify({ key, top }));
            } catch (error) {
                // The position is a convenience; the page works without it.
            }
        }

        // Only as far as needed. scrollIntoView could also move the page.
        function showCurrentRow(element) {
            const row = element.querySelector('[data-post-row][aria-current]');
            if (!row) {
                return;
            }
            const pane = element.getBoundingClientRect();
            const box = row.getBoundingClientRect();
            if (box.top < pane.top) {
                element.scrollTop += box.top - pane.top;
            } else if (box.bottom > pane.bottom) {
                element.scrollTop += Math.min(box.bottom - pane.bottom, box.top - pane.top);
            }
        }

        // The WebView paints a long list while it is still being parsed, so restoring only after the
        // rows would show the top of the list for a moment. Room for the stored position is made
        // before the first row, and restore() takes it away again.
        function hold() {
            const element = list();
            if (element === null || element.clientHeight === 0) {
                return;
            }
            const top = read(element.dataset.scrollKey);
            if (top > 0) {
                element.firstElementChild.style.minHeight = `${top + element.clientHeight}px`;
                element.scrollTop = top;
            }
        }

        function restore() {
            const element = list();
            visible = element !== null && element.clientHeight > 0;
            if (!visible) {
                return;
            }
            const key = element.dataset.scrollKey;
            const top = read(key);
            element.firstElementChild.style.minHeight = '';
            element.scrollTop = top;
            showCurrentRow(element);
            write(key, element.scrollTop);
        }

        // Scroll events do not bubble, so listen while capturing. A hidden list never saves.
        doc.addEventListener('scroll', (event) => {
            const element = list();
            if (element !== null && event.target === element && element.clientHeight > 0) {
                write(element.dataset.scrollKey, element.scrollTop);
            }
        }, true);

        // The list appears beside an open post when the window gets wide enough.
        win.addEventListener('resize', () => {
            const element = list();
            const nowVisible = element !== null && element.clientHeight > 0;
            if (nowVisible && !visible) {
                restore();
            }
            visible = nowVisible;
        });

        return { hold, restore };
    }

    // Space, Page Up/Down, End, Home, Up and Down. The WebView only sets keyCode.
    function isScrollKey(keyCode) {
        return (keyCode >= 32 && keyCode <= 36) || keyCode === 38 || keyCode === 40;
    }

    // Nothing is focused when a page opens, so Tab still reaches "Skip to content" first. The first
    // scroll key focuses the main pane, and the browser then scrolls it. After a click the keys
    // scroll whatever was clicked, as usual.
    function attachMainPaneKeys(doc) {
        let clicked = false;

        function focusMainPane() {
            const pane = doc.querySelector('[data-main-pane]');
            if (pane) {
                pane.focus({ preventScroll: true });
            }
        }

        doc.addEventListener('mousedown', () => {
            clicked = true;
        }, true);

        doc.addEventListener('keydown', (event) => {
            const focused = doc.activeElement;
            if (clicked || event.ctrlKey || event.altKey || event.metaKey || !isScrollKey(event.keyCode)
                || (focused && focused !== doc.body)) {
                return;
            }
            focusMainPane();
        });

        doc.addEventListener('click', (event) => {
            const link = event.target instanceof doc.defaultView.Element ? event.target.closest('[data-skip-link]') : null;
            if (link) {
                event.preventDefault();
                focusMainPane();
            }
        });
    }

    const api = { createListScroll, attachMainPaneKeys };
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = api;
        return;
    }
    const listScroll = createListScroll(document, { getStorage: () => window.sessionStorage });
    window.SmboxPanes = Object.freeze({ holdList: listScroll.hold, restoreList: listScroll.restore });
    attachMainPaneKeys(document);
})();
