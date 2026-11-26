// Language-switch guard (design step 10). The EN/PT switcher links carry data-lang-switch.
// - The language already active (<html lang>): nothing happens.
// - A page with unsaved title/content (window.smboxDirty() returns true): the in-page dialog
//   #lang-switch-dialog asks first; "Stay" keeps everything, "Switch anyway" follows the link.
// - Otherwise the link is followed as usual.
(function () {
    'use strict';

    function isDirty(win) {
        if (typeof win.smboxDirty !== 'function') {
            return false;
        }
        try {
            return win.smboxDirty() === true;
        } catch (error) {
            // A broken check must not trap the user on the page.
            return false;
        }
    }

    function attachLangGuard(doc, { win, dialogs, navigate, dialogId = 'lang-switch-dialog' }) {
        doc.addEventListener('click', (event) => {
            const link = event.target instanceof win.Element ? event.target.closest('a[data-lang-switch]') : null;
            if (!link || event.defaultPrevented || event.button !== 0) {
                return;
            }
            const current = (doc.documentElement.getAttribute('lang') || '').toLowerCase();
            if (link.dataset.langSwitch.toLowerCase() === current) {
                event.preventDefault();
                return;
            }
            if (!isDirty(win)) {
                return;
            }
            const dialog = dialogs.get(dialogId);
            if (!dialog) {
                return;
            }
            event.preventDefault();
            dialog.open().then((switchAnyway) => {
                if (switchAnyway) {
                    navigate(link.href);
                }
            });
        });
    }

    const api = { attachLangGuard, isDirty };
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = api;
        return;
    }
    attachLangGuard(document, {
        win: window,
        dialogs: { get: (id) => (window.SmboxDialog ? window.SmboxDialog.get(id) : null) },
        navigate: (href) => window.location.assign(href),
    });
})();
