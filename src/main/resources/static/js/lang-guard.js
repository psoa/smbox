// Unsaved-changes guard for everything that leaves the page. "Unsaved" means window.smboxDirty()
// (title and content, editor-page.js) or another field of the form changed (createFieldTracker).
// - The EN/PT switcher (data-lang-switch): nothing happens for the language already active
//   (<html lang>). With unsaved changes #lang-switch-dialog asks first.
// - Any other link inside the app, and the search box: with unsaved changes #leave-dialog asks first.
// - Cancel, Publish/Update/Save, external links and links in the editor never ask.
// Without unsaved changes, links and the search work as usual.
(function () {
    'use strict';

    // Watches the fields smboxDirty() does not: date, categories, and a category's name and
    // description. Compares live values with those at load (not defaultValue: a date input with an
    // invalid stored date reads as empty and would look changed).
    function createFieldTracker(doc) {
        const fields = [];
        let submitted = false;

        function value(control) {
            return control.type === 'checkbox' ? control.checked : control.value;
        }

        for (const form of doc.querySelectorAll('form[data-guard-form]')) {
            for (const control of form.querySelectorAll('input[name], select[name], textarea[name]')) {
                if (control.type !== 'hidden' && control.name !== 'subject' && control.name !== 'content') {
                    fields.push({ control, initial: value(control) });
                }
            }
        }

        // On the document, so it runs after editor-page.js, which may block an empty post.
        doc.addEventListener('submit', (event) => {
            if (!event.defaultPrevented && event.target.hasAttribute('data-guard-form')) {
                submitted = true;
            }
        });

        return {
            changed: () => !submitted && fields.some(({ control, initial }) => value(control) !== initial),
        };
    }

    function isDirty(win, tracker) {
        // A broken check must not trap the user on the page.
        try {
            if (typeof win.smboxDirty === 'function' && win.smboxDirty() === true) {
                return true;
            }
        } catch (error) {
            // Counts as clean; the other fields are still checked.
        }
        try {
            return tracker ? tracker.changed() : false;
        } catch (error) {
            return false;
        }
    }

    function attachLangGuard(doc, { win, dialogs, navigate, tracker, dialogId = 'lang-switch-dialog' }) {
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
            if (!isDirty(win, tracker)) {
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

    // Links with their own question, links that are meant to discard, and links that do not leave.
    function neverAsks(link, win) {
        if (link.hasAttribute('data-lang-switch') || link.hasAttribute('data-confirm-dialog')
            || link.dataset.action === 'cancel' || link.closest('.ProseMirror')) {
            return true;
        }
        const here = win.location;
        const target = new win.URL(link.href, here.href);
        const samePage = target.pathname === here.pathname && target.search === here.search;
        return target.origin !== here.origin || (samePage && link.getAttribute('href').includes('#'));
    }

    function attachLeaveGuard(doc, { win, dialogs, navigate, tracker, dialogId = 'leave-dialog' }) {
        // Stops the event and asks.
        function ask(event, discard) {
            const dialog = isDirty(win, tracker) ? dialogs.get(dialogId) : null;
            if (!dialog) {
                return;
            }
            event.preventDefault();
            dialog.open().then((confirmed) => {
                if (confirmed) {
                    discard();
                }
            });
        }

        doc.addEventListener('click', (event) => {
            const link = event.target instanceof win.Element ? event.target.closest('a[href]') : null;
            if (!link || event.defaultPrevented || event.button !== 0 || neverAsks(link, win)) {
                return;
            }
            ask(event, () => navigate(link.href));
        });

        doc.addEventListener('submit', (event) => {
            const form = event.target;
            if (event.defaultPrevented || !form.hasAttribute('data-search-form')) {
                return;
            }
            // form.submit() does not fire "submit" again, so it does not ask twice.
            ask(event, () => form.submit());
        });
    }

    const api = { attachLangGuard, attachLeaveGuard, createFieldTracker, isDirty };
    if (typeof module !== 'undefined' && module.exports) {
        module.exports = api;
        return;
    }
    const options = {
        win: window,
        dialogs: { get: (id) => (window.SmboxDialog ? window.SmboxDialog.get(id) : null) },
        navigate: (href) => window.location.assign(href),
        tracker: createFieldTracker(document),
    };
    attachLangGuard(document, options);
    attachLeaveGuard(document, options);
})();
